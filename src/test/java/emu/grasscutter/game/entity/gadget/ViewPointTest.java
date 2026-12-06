package emu.grasscutter.game.entity.gadget;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.excels.codex.CodexViewData;
import emu.grasscutter.game.player.PlayerCodex;
import emu.grasscutter.utils.JsonUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ServerResourceFixture.class)
class ViewPointTest {
    @Test
    void theCathedralViewpointIsFoundByItsGadget() {
        // The cathedral row of ViewCodexExcelConfigData.
        JsonUtils.decode(
                        """
                        {"sceneId":1008,"Id":70100004,"gadgetId":70800028,
                        "groupId":201008004,"configId":4001}
                        """,
                        CodexViewData.class)
                .onLoad();
        var view = CodexViewData.byGadget(201008004, 4001);
        assertNotNull(view);
        assertEquals(70100004, view.getId());
        assertNull(CodexViewData.byGadget(201008004, 4002));
    }

    @Test
    void aViewpointIsUnlockedOnlyOnce() {
        var codex = new PlayerCodex();
        assertTrue(codex.unlockView(70100004));
        assertFalse(codex.unlockView(70100004));
        assertEquals(java.util.Set.of(70100004), codex.getUnlockedView());
    }

    @Test
    void aSeenViewpointIsNotSpawnedAgain() {
        theCathedralViewpointIsFoundByItsGadget();
        var seen = new emu.grasscutter.game.player.Player();
        seen.getCodex().unlockView(70100004);
        var fresh = new emu.grasscutter.game.player.Player();
        assertTrue(GadgetViewPoint.seenByAll(java.util.List.of(seen), 201008004, 4001));
        assertFalse(GadgetViewPoint.seenByAll(java.util.List.of(seen, fresh), 201008004, 4001));
        assertFalse(GadgetViewPoint.seenByAll(java.util.List.of(), 201008004, 4001));
        assertFalse(GadgetViewPoint.seenByAll(java.util.List.of(seen), 201008004, 4002));
    }
}
