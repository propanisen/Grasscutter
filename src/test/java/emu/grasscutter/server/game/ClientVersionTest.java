package emu.grasscutter.server.game;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ClientVersionTest {
    @Test
    void readsNameAndNumbers() {
        assertEquals(
                new ClientVersion("OSRELWin7.3.0", 50108615, 49615968, 50111167),
                ClientVersion.parse("OSRELWin7.3.0_R50108615_S49615968_D50111167"));
    }

    @Test
    void missingNumbersAreZero() {
        assertEquals(new ClientVersion("OSRELAndroid7.3.0", 0, 0, 0), ClientVersion.parse("OSRELAndroid7.3.0"));
        assertEquals(new ClientVersion("", 0, 0, 0), ClientVersion.parse(null));
    }
}
