package emu.grasscutter.game.inventory;

import static emu.grasscutter.config.Configuration.GAME_OPTIONS;

import emu.grasscutter.data.excels.ItemData;
import emu.grasscutter.game.props.ActionReason;
import java.util.*;

/**
 * Multiplies rewards by {@code gameOptions.rates.rewards}: quest, chest, drop, achievement and
 * other reward grants. Only plain stackable resources are scaled (Mora, Primogems, experience,
 * materials); quest items, keys, unlocks (also recipes and blueprints), characters and equipment
 * keep their count, so quest conditions that count items and one-time unlocks still work.
 * Purchases, crafting, mail, wishes and GM grants are never scaled, nor is the Blessing of the Welkin
 * Moon: its shop page names the amount, which has a setting of its own.
 */
public final class RewardMultiplier {
    private static final Set<ActionReason> REWARD_REASONS =
            EnumSet.of(
                    ActionReason.QuestReward,
                    ActionReason.OpenChest,
                    ActionReason.OpenWorldBossChest,
                    ActionReason.MonsterDie,
                    ActionReason.MonsterEnvAnimal,
                    ActionReason.SubfieldDrop,
                    ActionReason.DungeonStatueDrop,
                    ActionReason.Gather,
                    ActionReason.PlayerUpgradeReward,
                    ActionReason.CityLevelupReward,
                    ActionReason.UnlockPointReward,
                    ActionReason.InvestigationReward,
                    ActionReason.InvestigationTargetReward,
                    ActionReason.DailyTaskScore,
                    ActionReason.DailyTaskHost,
                    ActionReason.ExpeditionReward,
                    ActionReason.AchievementReward,
                    ActionReason.AchievementGoalReward,
                    ActionReason.DungeonFirstPass,
                    ActionReason.TowerFirstPassReward,
                    ActionReason.TowerFloorStarReward,
                    ActionReason.TowerSkipFloorReward,
                    ActionReason.FetterLevelReward,
                    ActionReason.HomeAvatarEventReward,
                    ActionReason.TrialAvatarActivityFirstPassReward,
                    ActionReason.OfferingItem,
                    ActionReason.ActivityWatcher,
                    ActionReason.PushTipsReward,
                    ActionReason.BattlePassLevelReward,
                    ActionReason.BattlePassPaidReward);

    /** Virtual items that are plain currencies or experience. Resin and keys are left alone. */
    private static final Set<Integer> VIRTUAL_IDS = Set.of(101, 102, 105, 121, 201, 202, 204);

    /** Materials that unlock something, belong to a quest or only make sense once. */
    private static final Set<MaterialType> KEEP_MATERIALS =
            EnumSet.of(
                    MaterialType.MATERIAL_QUEST,
                    MaterialType.MATERIAL_AVATAR,
                    MaterialType.MATERIAL_ADSORBATE,
                    MaterialType.MATERIAL_FAKE_ABSORBATE,
                    MaterialType.MATERIAL_CRICKET,
                    MaterialType.MATERIAL_CHEST,
                    MaterialType.MATERIAL_SELECTABLE_CHEST,
                    MaterialType.MATERIAL_CHEST_BATCH_USE,
                    MaterialType.MATERIAL_FLYCLOAK,
                    MaterialType.MATERIAL_NAMECARD,
                    MaterialType.MATERIAL_TALENT,
                    MaterialType.MATERIAL_WIDGET,
                    MaterialType.MATERIAL_FURNITURE_FORMULA,
                    MaterialType.MATERIAL_FURNITURE_SUITE_FORMULA,
                    MaterialType.MATERIAL_COSTUME,
                    MaterialType.MATERIAL_FISH_ROD,
                    MaterialType.MATERIAL_BGM,
                    MaterialType.MATERIAL_SEA_LAMP,
                    MaterialType.MATERIAL_NOTICE_ADD_HP,
                    MaterialType.MATERIAL_CHANNELLER_SLAB_BUFF,
                    MaterialType.MATERIAL_SUMO_BUFF,
                    MaterialType.MATERIAL_ACTIVITY_ROBOT,
                    MaterialType.MATERIAL_ACTIVITY_GEAR,
                    MaterialType.MATERIAL_ACTIVITY_JIGSAW,
                    MaterialType.MATERIAL_ARANARA,
                    MaterialType.MATERIAL_DESHRET_MANUAL,
                    // Oculi: each one on the map is one offering at the Statues of The Seven.
                    MaterialType.MATERIAL_ELEM_CRYSTAL);

    private RewardMultiplier() {}

    /** The configured factor; values below 1 count as 1. */
    public static float factor() {
        float f = GAME_OPTIONS.rates.rewards;
        return Float.isFinite(f) && f > 1f ? f : 1f;
    }

    /** The factor for one kind of reward: the Battle Pass tracks may have their own. */
    public static float factor(ActionReason reason) {
        var rates = GAME_OPTIONS.rates;
        float own =
                reason == ActionReason.BattlePassLevelReward
                        ? rates.battlePassFree
                        : reason == ActionReason.BattlePassPaidReward ? rates.battlePassPaid : 0f;
        if (Float.isFinite(own) && own > 0f) return Math.max(1f, own);
        return factor();
    }

    public static boolean isReward(ActionReason reason) {
        return reason != null && REWARD_REASONS.contains(reason);
    }

    static boolean isScalable(ItemData data) {
        if (data == null || data.isUseOnGain() || unlocksSomething(data)) return false;
        return switch (data.getItemType()) {
            case ITEM_VIRTUAL -> VIRTUAL_IDS.contains(data.getId());
            case ITEM_MATERIAL ->
                    data.getStackLimit() > 1 && !KEEP_MATERIALS.contains(data.getMaterialType());
            default -> false;
        };
    }

    /**
     * Recipes, forging blueprints and other unlock items: one is all the player can use. Many of
     * them are plain consumables with a stack limit of 2000, so the material type does not tell.
     */
    static boolean unlocksSomething(ItemData data) {
        var uses = data.getItemUse();
        if (uses == null) return false;
        for (var use : uses) {
            if (use != null && use.getUseOp().name().contains("UNLOCK")) return true;
        }
        return false;
    }

    /** The count a reward grant of {@code count} becomes, capped at the item's stack limit. */
    static int scaledCount(ItemData data, int count, float factor) {
        long scaled = Math.round((double) count * factor);
        if (data.getItemType() == ItemType.ITEM_MATERIAL) {
            scaled = Math.min(scaled, data.getInventoryStackLimit());
        }
        return (int) Math.max(count, Math.min(scaled, Integer.MAX_VALUE));
    }

    /** Scale one grant; returns the same item when nothing changes. */
    public static GameItem scale(GameItem item, ActionReason reason) {
        float factor = factor(reason);
        if (item == null || factor == 1f || !isReward(reason)) return item;
        ItemData data = item.getItemData();
        if (!isScalable(data)) return item;
        int count = scaledCount(data, item.getCount(), factor);
        return count == item.getCount() ? item : new GameItem(data, count);
    }

    /** Scale every grant in a reward. */
    public static Collection<GameItem> scale(Collection<GameItem> items, ActionReason reason) {
        if (items == null || factor(reason) == 1f || !isReward(reason)) return items;
        List<GameItem> out = new ArrayList<>(items.size());
        for (GameItem item : items) out.add(scale(item, reason));
        return out;
    }
}
