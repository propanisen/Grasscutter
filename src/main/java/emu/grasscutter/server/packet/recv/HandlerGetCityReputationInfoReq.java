package emu.grasscutter.server.packet.recv;

import com.google.protobuf.CodedInputStream;
import com.google.protobuf.CodedOutputStream;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.server.game.GameSession;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Talking to a city's reputation officer (Hertha in Mondstadt) asks for the city's reputation.
 *
 * <p>In the 7.2 protocol dump the request (26100) carries the city id in field 4, and the response
 * (21262) carries retcode in field 5, the city id in field 8 and the reputation info in field 12,
 * the same city-id field name as the request. City reputation is not implemented and the fields
 * inside the reputation info are still obfuscated, so the response sends the city id and an empty
 * reputation info. Without any response the client waited for one.
 */
@Opcodes(PacketOpcodes.GetCityReputationInfoReq)
public class HandlerGetCityReputationInfoReq extends PacketHandler {
    static final int REQ_CITY_ID = 4;
    static final int RSP_CITY_ID = 8;
    static final int RSP_INFO = 12;

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var rsp = new BasePacket(PacketOpcodes.GetCityReputationInfoRsp);
        rsp.setData(response(cityId(payload)));
        session.send(rsp);
    }

    static int cityId(byte[] payload) throws IOException {
        if (payload == null) return 0;
        var in = CodedInputStream.newInstance(payload);
        int cityId = 0;
        while (!in.isAtEnd()) {
            int tag = in.readTag();
            if (tag == 0) break;
            if (tag >>> 3 == REQ_CITY_ID && (tag & 7) == 0) cityId = in.readUInt32();
            else if (!in.skipField(tag)) break;
        }
        return cityId;
    }

    static byte[] response(int cityId) throws IOException {
        var bytes = new ByteArrayOutputStream();
        var out = CodedOutputStream.newInstance(bytes);
        if (cityId != 0) out.writeUInt32(RSP_CITY_ID, cityId);
        out.writeTag(RSP_INFO, 2);
        out.writeUInt32NoTag(0);
        out.flush();
        return bytes.toByteArray();
    }
}
