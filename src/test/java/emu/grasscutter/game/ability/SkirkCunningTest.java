package emu.grasscutter.game.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.protobuf.ByteString;
import emu.grasscutter.net.proto.AbilityMetaSpecialEnergyOuterClass.AbilityMetaSpecialEnergy;
import org.junit.jupiter.api.Test;

/** Skirk's bar filled itself: her mode's "-1.4" was read as nothing and then taken for a rift. */
final class SkirkCunningTest {
    /** Bytes a 7.3 client sent while her mode ran. */
    @Test
    void theClientsAmountIsRead() throws Exception {
        assertEquals(-1.4f, amount(0x55, 0x33, 0x33, 0xb3, 0xbf));
        assertEquals(45f, amount(0x55, 0x00, 0x00, 0x34, 0x42));
        // Mavuika, a normal attack hit at C1.
        assertEquals(1.875f, amount(0x55, 0x00, 0x00, 0xf0, 0x3f));
    }

    @Test
    void theBarRunsDownAndStaysInItsBounds() {
        float bar = SkirkCunningBridge.afterChange(0f, 45f);
        bar = SkirkCunningBridge.afterChange(bar, 10f);
        for (int tick = 0; tick < 10; tick++) bar = SkirkCunningBridge.afterChange(bar, -1.4f);
        assertEquals(41f, bar, 1e-3f);
        assertEquals(100f, SkirkCunningBridge.afterChange(96f, 8f));
        assertEquals(0f, SkirkCunningBridge.afterChange(bar, -100f));
    }

    private static float amount(int... bytes) throws Exception {
        var raw = new byte[bytes.length];
        for (int i = 0; i < raw.length; i++) raw[i] = (byte) bytes[i];
        return AbilityMetaSpecialEnergy.parseFrom(ByteString.copyFrom(raw)).getValue();
    }
}
