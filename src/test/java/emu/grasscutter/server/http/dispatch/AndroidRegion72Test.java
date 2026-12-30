package emu.grasscutter.server.http.dispatch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class AndroidRegion72Test {
    private static final Path BUNDLED = Path.of("src/main/resources/defaults/data/version");

    @Test
    void bundledAndroidRegionCarriesTheVersionsOfTheOfficialClient() {
        // The official 7.2 client shows OSRELAndroid7.2.0_R49008628_S48722240_D49008628.
        var region = RegionVersionConfigLoader.load(BUNDLED, "OSRELAndroid7.2.0").orElseThrow();
        var info = region.regionInfo();

        assertEquals(49008628, info.getResVersionConfig().getVersion());
        assertEquals("644b3d946e", info.getResVersionConfig().getVersionSuffix());
        assertEquals("7.2_live", info.getResVersionConfig().getBranch());
        assertEquals(49008628, info.getClientDataVersion());
        assertEquals(48722240, info.getClientSilenceDataVersion());
        assertTrue(info.getResourceUrl().startsWith(RegionHandler.MIRROR_PLACEHOLDER));
        assertTrue(info.getDataUrl().startsWith(RegionHandler.MIRROR_PLACEHOLDER));
    }

    @Test
    void mirrorPlaceholderBecomesTheServerAddress() {
        assertEquals(
                "http://192.168.178.30:8088/mirror/client_game_res/7.2_live",
                RegionHandler.withMirror(
                        "{mirror}/client_game_res/7.2_live", "http://192.168.178.30:8088/mirror"));
        assertEquals(
                "7.2_live",
                RegionHandler.withMirror("7.2_live", "http://192.168.178.30:8088/mirror"));
        assertNull(RegionHandler.withMirror(null, "http://192.168.178.30:8088/mirror"));
    }

    @Test
    void onlyTheWindowsHotfixIsDroppedWithoutAMirror() {
        assertTrue(RegionHandler.needsMirror("OSRELWin7.3.0", "{mirror}/client_design_data/x"));
        assertFalse(RegionHandler.needsMirror("OSRELWin7.3.0", "https://example.org/x"));
        assertFalse(RegionHandler.needsMirror("OSRELAndroid7.3.0", "{mirror}/x"));
    }
}
