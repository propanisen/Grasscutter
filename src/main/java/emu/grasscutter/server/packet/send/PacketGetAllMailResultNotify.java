package emu.grasscutter.server.packet.send;

import com.google.protobuf.CodedOutputStream;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetAllMailResultNotifyOuterClass.GetAllMailResultNotify;
import emu.grasscutter.utils.Utils;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.List;

public final class PacketGetAllMailResultNotify extends BasePacket {
    /**
     * Field numbers that may hold total_page_count and page_index in 7.2.
     *
     * <p>The 7.2 dump left both fields unmatched, so the proto parks them at 20000 and 20001, which
     * the client does not read: it never learns it got page 1 of 1 and keeps showing "receiving
     * mail". In 7.1 the message had exactly six fields; 2, 5, 6 and 12 are the four known ones.
     * Both page fields are 1 here, so 1 goes out on every other number up to 15, which covers the
     * two real ones; the client skips fields it does not know.
     */
    static final int[] PAGE_FIELD_CANDIDATES = {1, 3, 4, 7, 8, 9, 10, 11, 13, 14, 15};

    /**
     * @param player The player to fetch the mail for.
     * @param gifts Is the mail for gifts?
     */
    public PacketGetAllMailResultNotify(Player player, boolean gifts) {
        super(PacketOpcodes.GetAllMailResultNotify);

        var packet =
                GetAllMailResultNotify.newBuilder()
                        .setTransaction(player.getUid() + "-" + Utils.getCurrentSeconds() + "-" + 0)
                        .setIsCollected(gifts)
                        .setPageIndex(1)
                        .setTotalPageCount(1);

        synchronized (player) {
            var inbox = player.getAllMail();
            if (!gifts && !inbox.isEmpty()) {
                packet.addAllMailList(
                        inbox.stream()
                                .filter(mail -> mail.stateValue == 1)
                                .filter(mail -> mail.expireTime > Instant.now().getEpochSecond())
                                .map(mail -> mail.toProto(player))
                                .toList());
            } else {
                // TODO: Implement the gift mailbox.
                packet.addAllMailList(List.of());
            }
        }

        this.setData(withPageFields(packet.build().toByteArray()));
    }

    /** Appends page 1 of 1 under every candidate field number; see PAGE_FIELD_CANDIDATES. */
    static byte[] withPageFields(byte[] message) {
        try {
            var out = new ByteArrayOutputStream(message.length + 2 * PAGE_FIELD_CANDIDATES.length);
            out.write(message);
            var coded = CodedOutputStream.newInstance(out);
            for (int field : PAGE_FIELD_CANDIDATES) coded.writeUInt32(field, 1);
            coded.flush();
            return out.toByteArray();
        } catch (IOException e) {
            return message;
        }
    }
}
