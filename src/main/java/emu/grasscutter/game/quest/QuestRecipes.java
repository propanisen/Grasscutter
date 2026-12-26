package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.props.ItemUseOp;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.utils.JsonUtils;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Recipes a quest hands to the player right before it asks for the dish.
 *
 * <p>The quest data asks for the dish but lost the gift, and nothing else gives these recipes, so
 * the step could not be finished. Each entry in quest_recipes.json names its public source.
 */
public final class QuestRecipes {
    static final String RESOURCE = "/quests/quest_recipes.json";

    static final class Gift {
        int subQuestId;
        int itemId;
        /** The dialogue also hands over what one serving needs. */
        boolean withIngredients;
        String name;
        String source;
    }

    private static volatile Map<Integer, Gift> gifts;

    private QuestRecipes() {}

    /** Gives the recipe of an open step, unless the player knows it or has it in the bag. */
    static void giveMissing(GameQuest quest) {
        if (quest == null || quest.getState() != QuestState.QUEST_STATE_UNFINISHED) return;
        var gift = gifts().get(quest.getSubQuestId());
        if (gift == null) return;

        int recipe = recipeOf(gift.itemId);
        var player = quest.getOwner();
        if (recipe == 0 || player.getUnlockedRecipies().containsKey(recipe)) return;

        var inventory = player.getInventory();
        synchronized (inventory) {
            if (inventory.getItemCountById(gift.itemId) > 0) return;
            inventory.addItem(gift.itemId, 1, ActionReason.QuestItem);
            var data = GameData.getCookRecipeDataMap().get(recipe);
            if (!gift.withIngredients || data == null || data.getInputVec() == null) return;
            for (var input : data.getInputVec()) {
                inventory.addItem(input.getId(), input.getCount(), ActionReason.QuestItem);
            }
        }
    }

    /** For players who reached the step before the recipe was given. */
    static void giveMissing(GameMainQuest main) {
        for (var quest : List.copyOf(main.getChildQuests().values())) giveMissing(quest);
    }

    /** The recipe the item teaches, or 0. */
    static int recipeOf(int itemId) {
        var item = GameData.getItemDataMap().get(itemId);
        if (item == null || item.getItemUse() == null) return 0;
        for (var use : item.getItemUse()) {
            if (use.getUseOp() != ItemUseOp.ITEM_USE_UNLOCK_COOK_RECIPE
                    || use.getUseParam() == null
                    || use.getUseParam().length == 0) continue;
            try {
                return Integer.parseInt(use.getUseParam()[0]);
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }

    private static Map<Integer, Gift> gifts() {
        var loaded = gifts;
        if (loaded == null) {
            var map = new HashMap<Integer, Gift>();
            for (var gift : read()) map.put(gift.subQuestId, gift);
            loaded = Map.copyOf(map);
            gifts = loaded;
        }
        return loaded;
    }

    static List<Gift> read() {
        try (var in = QuestRecipes.class.getResourceAsStream(RESOURCE)) {
            if (in == null) return List.of();
            var list =
                    JsonUtils.loadToList(
                            new InputStreamReader(in, StandardCharsets.UTF_8), Gift.class);
            return list == null ? List.of() : List.copyOf(list);
        } catch (IOException | RuntimeException e) {
            Grasscutter.getLogger().warn("Cannot read {}: {}", RESOURCE, e.toString());
            return List.of();
        }
    }
}
