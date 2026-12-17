package emu.grasscutter.game.mail;

import com.google.protobuf.CodedInputStream;
import com.google.protobuf.WireFormat;
import emu.grasscutter.Grasscutter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads the mail id list of ReadMailNotify and GetMailItemReq without relying on its field number.
 *
 * <p>In 7.3 both messages only exist as obfuscated candidates (CmdIds 8844 and 23728, each with a
 * single {@code repeated uint32} field, 10 and 7). Which one is which is not known yet, so the
 * handlers accept the ids from any varint field, packed or not, and log the CmdId they came in on.
 */
public final class MailIdWire {
    private MailIdWire() {}

    public static List<Integer> parse(byte[] payload) throws IOException {
        var ids = new ArrayList<Integer>();
        var in = CodedInputStream.newInstance(payload);
        while (!in.isAtEnd()) {
            int tag = in.readTag();
            switch (WireFormat.getTagWireType(tag)) {
                case WireFormat.WIRETYPE_VARINT -> ids.add(in.readUInt32());
                case WireFormat.WIRETYPE_LENGTH_DELIMITED -> {
                    int limit = in.pushLimit(in.readRawVarint32());
                    while (in.getBytesUntilLimit() > 0) ids.add(in.readUInt32());
                    in.popLimit(limit);
                }
                default -> in.skipField(tag);
            }
        }
        return ids;
    }

    /** Logs which CmdId a mail request arrived on, to tell the two 7.3 candidates apart. */
    public static void log(String handler, int cmdId, int uid, List<Integer> ids) {
        Grasscutter.getLogger()
                .info("[MailProbe] {} cmdId={} uid={} mailIds={}", handler, cmdId, uid, ids);
    }
}
