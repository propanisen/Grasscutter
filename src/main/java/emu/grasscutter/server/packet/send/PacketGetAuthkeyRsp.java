package emu.grasscutter.server.packet.send;

import com.google.protobuf.UnknownFieldSet;
import emu.grasscutter.game.beyond.BeyondWebKeys;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetAuthkeyRspOuterClass.GetAuthkeyRsp;
import emu.grasscutter.utils.logging.SilentErrors;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Answers the client's request for a web page key. The client asks for one before it opens a web
 * page such as the feedback page, and shows "internal server error" if the answer is an error. Only
 * the pages of the level editor need to know the player, for the others any key will do.
 */
public class PacketGetAuthkeyRsp extends BasePacket {

    public PacketGetAuthkeyRsp() {
        this(null);
    }

    public PacketGetAuthkeyRsp(byte[] request) {
        this(request, 0);
    }

    public PacketGetAuthkeyRsp(byte[] request, int uid) {
        super(PacketOpcodes.GetAuthkeyRsp);
        var app = authAppid(request);

        GetAuthkeyRsp proto =
                GetAuthkeyRsp.newBuilder()
                        .setRetcode(0)
                        .setAuthkey(
                                app.equals(BeyondWebKeys.APP) && uid != 0
                                        ? BeyondWebKeys.of(uid)
                                        : UUID.randomUUID().toString().replace("-", ""))
                        .setAuthAppid(app)
                        .setAuthkeyVer(1)
                        .setSignType(2)
                        .setGameBiz("hk4e_global")
                        .build();

        this.setData(proto);
    }

    /**
     * The app the key is for, e.g. "csc" for the feedback page. The request's field numbers are not
     * mapped for 7.2; its only text field is the app id.
     */
    static String authAppid(byte[] request) {
        if (request == null || request.length == 0) return "";
        try {
            var fields = UnknownFieldSet.parseFrom(request);
            for (var field : fields.asMap().values()) {
                for (var bytes : field.getLengthDelimitedList()) {
                    String text = bytes.toString(StandardCharsets.UTF_8);
                    if (!text.isEmpty() && text.chars().allMatch(c -> c >= 0x20 && c < 0x7f))
                        return text;
                }
            }
        } catch (Exception ignored) {
            SilentErrors.note(ignored);
            // An unreadable request still gets a key.
        }
        return "";
    }
}
