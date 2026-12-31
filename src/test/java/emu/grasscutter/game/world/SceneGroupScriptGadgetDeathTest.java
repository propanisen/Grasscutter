package emu.grasscutter.game.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

final class SceneGroupScriptGadgetDeathTest {
    @Test
    void scriptedKillsStayRecordedEvenWhenTargetWasNotLoaded() {
        var group = new SceneGroupInstance();
        assertFalse(group.isScriptGadgetDestroyed(7));
        assertTrue(group.markScriptGadgetDestroyed(7));
        assertTrue(group.isScriptGadgetDestroyed(7));
        assertFalse(group.markScriptGadgetDestroyed(7));
        assertTrue(group.markScriptGadgetDestroyed(300));
        assertTrue(group.isScriptGadgetDestroyed(300));
        assertFalse(group.isScriptGadgetDestroyed(304));
    }

    @Test
    void invalidConfigIdsDoNotCreateTombstones() {
        var group = new SceneGroupInstance();
        assertFalse(group.markScriptGadgetDestroyed(0));
        assertFalse(group.markScriptGadgetDestroyed(-1));
        assertFalse(group.isScriptGadgetDestroyed(0));
    }

    @Test
    void olderSavedGroupsCanInitializeMissingMarkerSet() throws Exception {
        var group = new SceneGroupInstance();
        var field = SceneGroupInstance.class.getDeclaredField("scriptDestroyedGadgets");
        field.setAccessible(true);
        field.set(group, null);
        assertFalse(group.isScriptGadgetDestroyed(1));
        assertTrue(group.markScriptGadgetDestroyed(1));
        assertTrue(group.isScriptGadgetDestroyed(1));
    }

    @Test
    void scriptCreatedGadgetsAreRememberedUntilTheGroupRefreshes() throws Exception {
        var group = new SceneGroupInstance();
        // Documents saved before the field existed come back with it unset.
        var field = SceneGroupInstance.class.getDeclaredField("scriptCreatedGadgets");
        field.setAccessible(true);
        field.set(group, null);
        assertTrue(group.getScriptCreatedGadgets().isEmpty());
        assertFalse(group.forgetScriptCreatedGadgets());

        // The beams over two solved crane statues of 133103010.
        assertTrue(group.markScriptGadgetCreated(10042));
        assertTrue(group.markScriptGadgetCreated(10044));
        assertFalse(group.markScriptGadgetCreated(10042));
        assertFalse(group.markScriptGadgetCreated(0));
        assertEquals(java.util.Set.of(10042, 10044), group.getScriptCreatedGadgets());

        assertTrue(group.forgetScriptCreatedGadgets());
        assertTrue(group.getScriptCreatedGadgets().isEmpty());
    }

    /** 240066001: 1019 starts the challenge, 1024 is the chest. */
    @Test
    void aDungeonBringsItsStartDeviceBackOnTheNextVisitButNotAnOpenedChest() throws Exception {
        var visit = new SceneGroupInstance();
        visit.markScriptGadgetDestroyed(1019);
        visit.markScriptGadgetDestroyed(1024);
        assertTrue(visit.staysDestroyed(1019, true, false));
        assertTrue(visit.staysDestroyed(1024, true, true));

        // The next visit loads the saved document into a new instance.
        var next = new SceneGroupInstance();
        var field = SceneGroupInstance.class.getDeclaredField("scriptDestroyedGadgets");
        field.setAccessible(true);
        field.set(next, new java.util.HashSet<>(java.util.Set.of(1019, 1024)));
        assertFalse(next.staysDestroyed(1019, true, false));
        assertTrue(next.staysDestroyed(1024, true, true));
        // Outside dungeons a scripted removal is permanent.
        assertTrue(next.staysDestroyed(1019, false, false));

        // Started again: gone for the rest of this visit, although it was on record already.
        assertFalse(next.markScriptGadgetDestroyed(1019));
        assertTrue(next.staysDestroyed(1019, true, false));
    }
}
