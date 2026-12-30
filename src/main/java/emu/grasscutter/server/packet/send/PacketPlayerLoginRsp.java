package emu.grasscutter.server.packet.send;

import static emu.grasscutter.config.Configuration.*;

import com.google.protobuf.ByteString;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.Grasscutter.ServerRunMode;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel._BeyondSandboxVersion;
import emu.grasscutter.net.proto.PlayerLoginRspOuterClass.PlayerLoginRsp;
import emu.grasscutter.net.proto.QueryCurrRegionHttpRspOuterClass;
import emu.grasscutter.net.proto.RegionInfoOuterClass.RegionInfo;
import emu.grasscutter.server.game.ClientVersion;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.http.dispatch.RegionHandler;
import emu.grasscutter.utils.Crypto;

public class PacketPlayerLoginRsp extends BasePacket {

    private static QueryCurrRegionHttpRspOuterClass.QueryCurrRegionHttpRsp regionCache;

    public PacketPlayerLoginRsp(GameSession session) {
        super(PacketOpcodes.PlayerLoginRsp, 1);

        // Not the dispatch key: the session's own key is in use since the token answer, and a client
        // silently drops a message it cannot read.

        RegionInfo info;
        var client = ClientVersion.parse(session.getClientVersion());

        if (Grasscutter.getRunMode() == ServerRunMode.GAME_ONLY) {
            if (regionCache == null) {
                try {
                    // todo: we might want to push custom config to client
                    RegionInfo serverRegion =
                            RegionInfo.newBuilder()
                                    .setGateserverIp(
                                            lr(GAME_INFO.accessAddress, GAME_INFO.bindAddress))
                                    .setGateserverPort(lr(GAME_INFO.accessPort, GAME_INFO.bindPort))
                                    .build();

                    regionCache =
                            QueryCurrRegionHttpRspOuterClass.QueryCurrRegionHttpRsp.newBuilder()
                                    .setRegionInfo(serverRegion)
                                    .setClientSecretKey(ByteString.copyFrom(Crypto.DISPATCH_SEED))
                                    .build();
                } catch (Exception e) {
                    Grasscutter.getLogger().error("Error while initializing region cache!", e);
                }
            }

            info = regionCache.getRegionInfo();
        } else {
            info = RegionHandler.regionInfoOf(client.name());
        }

        var resources = info.getResVersionConfig().toBuilder();
        if (client.resources() != 0) resources.setVersion(client.resources());

        PlayerLoginRsp p =
                PlayerLoginRsp.newBuilder()
                        // The client compares these with its own. With other numbers it stops here
                        // and never tells its account library who is playing.
                        .setGameBiz("hk4e_global")
                        .setClientDataVersion(client.data())
                        .setClientSilenceDataVersion(client.silenceData())
                        .setClientMd5(info.getClientDataMd5())
                        .setClientSilenceMd5(info.getClientSilenceDataMd5())
                        .setClientVersionSuffix(info.getClientVersionSuffix())
                        .setClientSilenceVersionSuffix(info.getClientSilenceVersionSuffix())
                        .setResVersionConfig(resources)
                        // The editor of Miliastra Wonderland only starts a test play when the program
                        // next to the game has exactly this version.
                        .setBeyondSandboxVersion(
                                _BeyondSandboxVersion.newBuilder().setVersion(ClientVersion.SANDBOX))
                        .build();

        this.setData(p.toByteArray());
    }
}
