package emu.grasscutter.server.packet.send;

import static org.junit.jupiter.api.Assertions.assertEquals;

import emu.grasscutter.net.proto.RegionInfoOuterClass.RegionInfo;
import emu.grasscutter.net.proto.ResVersionConfigOuterClass.ResVersionConfig;
import org.junit.jupiter.api.Test;

class PacketPlayerLoginRspTest {
    @Test
    void namesNoVersionWhereTheRegionDataNamedNone() {
        var answer = PacketPlayerLoginRsp.versionsOf(RegionInfo.getDefaultInstance());

        assertEquals(0, answer.getClientDataVersion());
        assertEquals(0, answer.getClientSilenceDataVersion());
        assertEquals(0, answer.getResVersionConfig().getVersion());
        assertEquals("", answer.getClientMd5());
    }

    @Test
    void repeatsTheVersionsOfTheRegionData() {
        var region =
                RegionInfo.newBuilder()
                        .setClientDataVersion(3)
                        .setClientSilenceDataVersion(2)
                        .setClientDataMd5("data")
                        .setClientVersionSuffix("suffix")
                        .setResVersionConfig(ResVersionConfig.newBuilder().setVersion(1))
                        .build();

        var answer = PacketPlayerLoginRsp.versionsOf(region);

        assertEquals(3, answer.getClientDataVersion());
        assertEquals(2, answer.getClientSilenceDataVersion());
        assertEquals("data", answer.getClientMd5());
        assertEquals("suffix", answer.getClientVersionSuffix());
        assertEquals(region.getResVersionConfig(), answer.getResVersionConfig());
    }
}
