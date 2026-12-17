package emu.grasscutter.game.managers.energy;

import org.junit.jupiter.api.Tag;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.net.proto.AbilityActionGenerateElemBallOuterClass.AbilityActionGenerateElemBall;
import java.util.HexFormat;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 7.2 wire fixtures using the coordinates from earlier skill captures. */
// Pins 7.2 wire numbers; excluded from CI until ported to 7.3 (see CHANGELOG, v7.3.0-1).
@Tag("pending73")
final class ParticlePositionProtocolTest {
    @ParameterizedTest(name = "{0} particle position")
    @CsvSource({
        "Kazuha,520f0d5f3f2445152a6580431d451ad2c45a0515e21b8842,2627.9607,256.79034,-1680.8209,68.05446",
        "Arlecchino,520f0dbf3224451588d97d431d9a1ad2c45a0515ae299943,2627.1716,253.84973,-1680.8313,306.32562"
    })
    void skillPacketsDecodeTheirSpawnPosition(
            String character, String hex, float x, float y, float z, float yaw) throws Exception {
        var packet = AbilityActionGenerateElemBall.parseFrom(HexFormat.of().parseHex(hex));
        assertTrue(packet.hasPos(), character + " must not spawn particles at the default origin");
        assertTrue(packet.hasRot());
        assertEquals(x, packet.getPos().getX(), 0.001f);
        assertEquals(y, packet.getPos().getY(), 0.001f);
        assertEquals(z, packet.getPos().getZ(), 0.001f);
        assertEquals(yaw, packet.getRot().getY(), 0.001f);
        assertEquals(10, AbilityActionGenerateElemBall.POS_FIELD_NUMBER);
        assertEquals(11, AbilityActionGenerateElemBall.ROT_FIELD_NUMBER);
        assertEquals(packet, AbilityActionGenerateElemBall.parseFrom(packet.toByteArray()));
    }
}
