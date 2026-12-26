package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.CookRecipeData;
import emu.grasscutter.data.excels.ItemData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.inventory.Inventory;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.quest.enums.QuestState;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ServerResourceFixture.class)
final class QuestRecipesTest {
    private static final int STEP = 1100516;
    private static final int ITEM = 109404;
    private static final int RECIPE = 4101;
    private static final Map<Integer, Integer> GIFT = Map.of(ITEM, 1, 100026, 3, 110005, 1);

    private ItemData original;
    private CookRecipeData originalRecipe;
    private TestPlayer player;

    @BeforeEach
    void setUp() {
        player = new TestPlayer();
        var recipe =
                new Gson()
                        .fromJson(
                                """
                                {"id": 4101, "inputVec": [
                                  {"id": 100026, "count": 3}, {"id": 110005, "count": 1}, {}],
                                 "qualityOutputVec": [{"id": 108070, "count": 1}]}
                                """,
                                CookRecipeData.class);
        recipe.onLoad();
        originalRecipe = GameData.getCookRecipeDataMap().put(RECIPE, recipe);
        original =
                GameData.getItemDataMap()
                        .put(
                                ITEM,
                                new Gson()
                                        .fromJson(
                                                """
                                                {"id": 109404, "itemUse": [{
                                                  "useOp": "ITEM_USE_UNLOCK_COOK_RECIPE",
                                                  "useParam": ["4101", "", ""]}]}
                                                """,
                                                ItemData.class));
    }

    @AfterEach
    void restore() {
        if (originalRecipe == null) GameData.getCookRecipeDataMap().remove(RECIPE);
        else GameData.getCookRecipeDataMap().put(RECIPE, originalRecipe);
        if (original == null) GameData.getItemDataMap().remove(ITEM);
        else GameData.getItemDataMap().put(ITEM, original);
    }

    private GameQuest step(int id, QuestState state) {
        var data =
                new Gson()
                        .fromJson(
                                "{\"subId\": %d, \"finishCond\": [], \"failCond\": []}"
                                        .formatted(id),
                                QuestData.class);
        var main =
                new GameMainQuest() {
                    @Override
                    public Player getOwner() {
                        return player;
                    }
                };
        var quest = new GameQuest(main, data);
        quest.setState(state);
        return quest;
    }

    @Test
    void theOpenStepGivesTheRecipeAndItsIngredientsOnce() {
        var quest = step(STEP, QuestState.QUEST_STATE_UNFINISHED);
        QuestRecipes.giveMissing(quest);
        assertEquals(GIFT, player.inventory.given);

        // Still in the bag.
        QuestRecipes.giveMissing(quest);
        assertEquals(GIFT, player.inventory.given);

        // Used.
        player.inventory.held = 0;
        player.getUnlockedRecipies().put(RECIPE, 0);
        QuestRecipes.giveMissing(quest);
        assertEquals(GIFT, player.inventory.given);
    }

    @Test
    void otherStepsAndFinishedStepsGiveNothing() {
        QuestRecipes.giveMissing(step(STEP, QuestState.QUEST_STATE_FINISHED));
        QuestRecipes.giveMissing(step(1100517, QuestState.QUEST_STATE_UNFINISHED));
        assertTrue(player.inventory.given.isEmpty());
    }

    @Test
    void everyEntryNamesItsSourceAndAStepOfItsOwn() {
        var seen = new HashSet<Integer>();
        var gifts = QuestRecipes.read();
        assertFalse(gifts.isEmpty());
        for (var gift : gifts) {
            assertTrue(seen.add(gift.subQuestId));
            assertTrue(gift.itemId > 0);
            assertTrue(gift.source != null && gift.source.startsWith("https://"));
        }
    }

    private static final class TestPlayer extends Player {
        private final TestInventory inventory = new TestInventory(this);

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private static final class TestInventory extends Inventory {
        private int held;
        private final Map<Integer, Integer> given = new HashMap<>();

        TestInventory(Player player) {
            super(player);
        }

        @Override
        public int getItemCountById(int itemId) {
            return itemId == ITEM ? held : 0;
        }

        @Override
        public boolean addItem(int itemId, int count, ActionReason reason) {
            if (itemId == ITEM) held += count;
            given.merge(itemId, count, Integer::sum);
            return true;
        }
    }
}
