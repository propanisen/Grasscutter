package emu.grasscutter.server.packet.recv;

import com.google.protobuf.CodedInputStream;
import emu.grasscutter.game.city.CityReputationManager;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetCityReputationInfoRspOuterClass.GetCityReputationInfoRsp;
import emu.grasscutter.server.game.GameSession;
import java.io.IOException;

/**
 * Talking to a city's reputation officer (Hertha in Mondstadt) asks for the city's reputation.
 *
 * <p>A city without reputation tables gets RET_CITY_REPUTATION_ENTRANCE_NOT_OPEN. The page stays
 * closed then; an empty answer opened a blank page that could not be left.
 */
@Opcodes(PacketOpcodes.GetCityReputationInfoReq)
public class HandlerGetCityReputationInfoReq extends PacketHandler {
    static final int REQ_CITY_ID = 10;
    static final int RET_CITY_REPUTATION_ENTRANCE_NOT_OPEN = 7109;

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        send(session, cityId(payload));
    }

    static void send(GameSession session, int cityId) {
        var rsp = GetCityReputationInfoRsp.newBuilder().setCityId(cityId);
        if (CityReputationManager.hasReputation(cityId)) {
            rsp.setCityReputationInfo(new CityReputationManager(session.getPlayer()).info(cityId));
        } else {
            rsp.setRetcode(RET_CITY_REPUTATION_ENTRANCE_NOT_OPEN);
        }
        var packet = new BasePacket(PacketOpcodes.GetCityReputationInfoRsp);
        packet.setData(rsp);
        session.send(packet);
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
}
