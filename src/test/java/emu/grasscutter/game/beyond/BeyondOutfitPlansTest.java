package emu.grasscutter.game.beyond;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ServerResourceFixture.class)
final class BeyondOutfitPlansTest {
    private final Player player =
            new Player() {
                @Override
                public void save() {}
            };
    private final Avatar girl =
            new Avatar() {
                @Override
                public int getAvatarId() {
                    return 10000118;
                }

                @Override
                public void save() {}
            };

    @BeforeEach
    void outfitTables() {
        Assumptions.assumeTrue(BeyondAvatarSystem.outfit(girl) != null, "no resource pack");
    }

    @Test
    void theWornOutfitIsPlanZeroAndACopyGoesToTheWantedRow() {
        var state = BeyondOutfitPlans.state(player, girl);
        assertEquals(1, BeyondOutfitPlans.plans(state).size());
        assertEquals(0, state.getPlanOrder().get(0));

        var copy = BeyondAvatarSystem.outfit(girl).toBuilder().setDataIndex(1).build();
        assertEquals(Retcode.RET_SUCC, BeyondOutfitPlans.save(player, girl, copy, 4));
        assertEquals(1, state.getPlanOrder().get(4));
        assertEquals(0, state.getCurrentPlan());

        assertEquals(Retcode.RET_SUCC, BeyondOutfitPlans.use(player, girl, 1));
        assertEquals(1, state.getCurrentPlan());
        assertEquals(1, BeyondAvatarSystem.outfit(girl).getDataIndex());
    }

    @Test
    void plansAreNamedMovedAndDeletedButThePlanInUseStays() {
        var state = BeyondOutfitPlans.state(player, girl);
        var copy = BeyondAvatarSystem.outfit(girl).toBuilder().setDataIndex(1).build();
        BeyondOutfitPlans.save(player, girl, copy, 1);
        assertEquals(Retcode.RET_SUCC, BeyondOutfitPlans.rename(player, girl, 1, "Winter"));
        assertNotEquals(Retcode.RET_SUCC, BeyondOutfitPlans.rename(player, girl, 1, " "));
        assertNotEquals(Retcode.RET_SUCC, BeyondOutfitPlans.rename(player, girl, 9, "x"));
        assertEquals(Retcode.RET_SUCC, BeyondOutfitPlans.move(player, girl, 0, 1));
        assertEquals(1, state.getPlanOrder().get(0));
        assertEquals(0, state.getPlanOrder().get(1));
        assertNotEquals(Retcode.RET_SUCC, BeyondOutfitPlans.delete(player, girl, 0));
        assertEquals(Retcode.RET_SUCC, BeyondOutfitPlans.delete(player, girl, 1));
        assertEquals(1, state.getPlans().size());
        assertEquals(1, state.getPlanOrder().size());
        assertTrue(state.getPlanNames().isEmpty());

        var gson = new Gson();
        var reloaded = gson.fromJson(gson.toJson(state), BeyondFigureState.class);
        assertEquals(state.getPlans(), reloaded.getPlans());
    }

    @Test
    void buyingASetGivesItsClothes() {
        var pieces = BeyondItemCatalog.data().suits().get(265415);
        assertEquals(7, pieces.size());
        var changed = BeyondAvatarSystem.outfit(girl).toBuilder();
        var set = changed.getCostumeSet().toBuilder().clearPieceInfo();
        for (int piece : pieces)
            set.addPieceInfo(
                    emu.grasscutter.net.proto.BeyondCostumePieceInfo._BeyondCostumePieceInfo
                            .newBuilder()
                            .setCostumeId(piece));
        changed.setCostumeSet(set);
        assertNotEquals(
                Retcode.RET_SUCC, BeyondOutfitPlans.save(player, girl, changed.build(), 0));
        player.getBeyondInventory().getSuits().put(265415, 1);
        BeyondInventorySystem.snapshot(player);
        assertEquals(Retcode.RET_SUCC, BeyondOutfitPlans.save(player, girl, changed.build(), 0));
    }
}
