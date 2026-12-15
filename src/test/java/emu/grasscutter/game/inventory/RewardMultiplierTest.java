package emu.grasscutter.game.inventory;

import static emu.grasscutter.config.Configuration.GAME_OPTIONS;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.excels.ItemData;
import emu.grasscutter.game.props.ActionReason;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ServerResourceFixture.class)
class RewardMultiplierTest {
    private static final Gson GSON = new Gson();
    private float saved;

    private static ItemData item(String json) {
        return GSON.fromJson(json, ItemData.class);
    }

    private static final ItemData MORA = item("{\"id\":202,\"itemType\":\"ITEM_VIRTUAL\"}");
    private static final ItemData RESIN = item("{\"id\":106,\"itemType\":\"ITEM_VIRTUAL\"}");
    private static final ItemData ORE =
            item("{\"id\":101001,\"itemType\":\"ITEM_MATERIAL\",\"stackLimit\":9999}");
    private static final ItemData QUEST_ITEM =
            item(
                    "{\"id\":100530,\"itemType\":\"ITEM_MATERIAL\",\"materialType\":\"MATERIAL_QUEST\","
                            + "\"stackLimit\":9999}");
    private static final ItemData SMALL_STACK =
            item("{\"id\":101002,\"itemType\":\"ITEM_MATERIAL\",\"stackLimit\":10}");
    private static final ItemData WEAPON = item("{\"id\":11101,\"itemType\":\"ITEM_WEAPON\"}");
    private static final ItemData ANEMOCULUS =
            item(
                    "{\"id\":107001,\"itemType\":\"ITEM_MATERIAL\","
                            + "\"materialType\":\"MATERIAL_ELEM_CRYSTAL\",\"stackLimit\":9999}");

    private static final ItemData RECIPE =
            item(
                    "{\"id\":104137,\"itemType\":\"ITEM_MATERIAL\",\"materialType\":\"MATERIAL_CONSUME\","
                            + "\"stackLimit\":2000,\"itemUse\":[{\"useOp\":\"ITEM_USE_UNLOCK_COOK_RECIPE\","
                            + "\"useParam\":[\"1\"]}]}");

    @Test
    void recipesFromChestsStaySingle() {
        assertEquals(
                1,
                RewardMultiplier.scale(new GameItem(RECIPE, 1), ActionReason.OpenChest).getCount());
    }

    @BeforeEach
    void setUp() {
        saved = GAME_OPTIONS.rates.rewards;
        GAME_OPTIONS.rates.rewards = 8f;
    }

    @AfterEach
    void tearDown() {
        GAME_OPTIONS.rates.rewards = saved;
    }

    @Test
    void rewardsOfCurrencyAndMaterialsAreMultiplied() {
        assertEquals(
                800,
                RewardMultiplier.scale(new GameItem(MORA, 100), ActionReason.QuestReward)
                        .getCount());
        assertEquals(
                40,
                RewardMultiplier.scale(new GameItem(ORE, 5), ActionReason.OpenChest).getCount());
    }

    @Test
    void questItemsUnlocksAndEquipmentKeepTheirCount() {
        assertEquals(
                1,
                RewardMultiplier.scale(new GameItem(QUEST_ITEM, 1), ActionReason.QuestReward)
                        .getCount());
        assertEquals(
                20,
                RewardMultiplier.scale(new GameItem(RESIN, 20), ActionReason.QuestReward)
                        .getCount());
        assertFalse(RewardMultiplier.isScalable(WEAPON));
        assertEquals(
                1,
                RewardMultiplier.scale(new GameItem(ANEMOCULUS, 1), ActionReason.Gather)
                        .getCount());
    }

    @Test
    void purchasesAndCommandsAreNotRewards() {
        assertEquals(
                100, RewardMultiplier.scale(new GameItem(MORA, 100), ActionReason.Shop).getCount());
        assertEquals(
                100, RewardMultiplier.scale(new GameItem(MORA, 100), ActionReason.Gm).getCount());
        assertEquals(100, RewardMultiplier.scale(new GameItem(MORA, 100), null).getCount());
    }

    @Test
    void countsStayWithinTheStackLimit() {
        assertEquals(10, RewardMultiplier.scaledCount(SMALL_STACK, 3, 8f));
    }

    @Test
    void battlePassTracksCanHaveTheirOwnFactor() {
        var rates = GAME_OPTIONS.rates;
        float free = rates.battlePassFree, paid = rates.battlePassPaid;
        try {
            rates.battlePassFree = 4f;
            rates.battlePassPaid = 8f;
            rates.rewards = 2f;
            assertEquals(
                    400,
                    RewardMultiplier.scale(
                                    new GameItem(MORA, 100), ActionReason.BattlePassLevelReward)
                            .getCount());
            assertEquals(
                    800,
                    RewardMultiplier.scale(
                                    new GameItem(MORA, 100), ActionReason.BattlePassPaidReward)
                            .getCount());
            assertEquals(
                    200,
                    RewardMultiplier.scale(new GameItem(MORA, 100), ActionReason.QuestReward)
                            .getCount());
            rates.battlePassFree = 0f;
            assertEquals(
                    200,
                    RewardMultiplier.scale(
                                    new GameItem(MORA, 100), ActionReason.BattlePassLevelReward)
                            .getCount());
        } finally {
            rates.battlePassFree = free;
            rates.battlePassPaid = paid;
        }
    }

    @Test
    void factorOneLeavesTheGrantUntouched() {
        GAME_OPTIONS.rates.rewards = 1f;
        var grant = List.of(new GameItem(MORA, 100));
        assertSame(grant, RewardMultiplier.scale(grant, ActionReason.QuestReward));
    }
}
