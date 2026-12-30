package emu.grasscutter.game.gcg;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.gcg.*;
import emu.grasscutter.game.player.*;
import emu.grasscutter.game.quest.enums.QuestState;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToIntFunction;

/** How far a player is with the tasks in the handbook of the card game. */
public final class GcgHandbook {
    /** The coins the card shop takes. */
    private static final int COINS = 107021;

    /** The record the client last heard the progress of; every change makes a new one. */
    private static final Map<Player, GcgRecord> TOLD = new ConcurrentHashMap<>();

    private GcgHandbook() {}

    /** The progress of a task, by the name of what it counts. */
    public static int progress(Player player, String trigger, List<String> params) {
        int first = number(params, 0), second = number(params, 1);
        return switch (trigger) {
            case "TRIGGER_BUY_SHOP_GOODS_COUNT" -> bought(player, first, 0);
            case "TRIGGER_BUY_SHOP_ITEM_ID" -> bought(player, first, second);
            case "TRIGGER_OBTAIN_MATERIAL_NUM" ->
                    first != COINS
                            ? 0
                            : (int)
                                    Math.max(
                                            GcgCollection.of(player).coins,
                                            player.getInventory().getItemCountById(COINS));
            case "TRIGGER_FINISH_QUEST_OR" -> {
                var quest = player.getQuestManager().getQuestById(first);
                yield quest != null && quest.getState() == QuestState.QUEST_STATE_FINISHED ? 1 : 0;
            }
            default -> progress(GcgCollection.of(player), trigger, first);
        };
    }

    /** The tasks that only need what is in the record. */
    static int progress(GcgRecord record, String trigger, int param) {
        return switch (trigger) {
            case "TRIGGER_GCG_OBTAIN_CARD" ->
                    record.cards.values().stream().mapToInt(Integer::intValue).sum();
            case "TRIGGER_GCG_OBTAIN_CHARACTER_CARD" ->
                    (int) record.cards.keySet().stream().filter(GcgCollection::isCharacter).count();
            case "TRIGGER_GCG_VALID_DECK_NUM" ->
                    // The task has the number as its condition and counts whether it is reached.
                    record.decks.stream().filter(deck -> GcgCollection.isValid(record, deck)).count()
                                    >= param
                            ? 1
                            : 0;
            case "TRIGGER_GCG_FINISH_WEEK_CHALLENGE" -> record.guestsBeaten;
            case "TRIGGER_GCG_WORLD_CHALLENGE_TOTAL_STAR_NUM" ->
                    (int) goals(record, GameData.getGcgWorldLevelDataMap().values(), GcgWorldLevelData::getLevelId).count();
            case "TRIGGER_GCG_FINISH_NORMAL_BOSS_CHALLENGE" ->
                    games(record, GameData.getGcgBossLevelDataMap().values(), GcgBossLevelData::getNormalLevelId);
            case "TRIGGER_GCG_FINISH_HARD_BOSS_CHALLENGE" ->
                    games(record, GameData.getGcgBossLevelDataMap().values(), GcgBossLevelData::getHardLevelId);
            case "TRIGGER_GCG_FINISH_HARD_CHARACTER_CHALLENGE" ->
                    games(record, GameData.getGcgCharacterLevelDataMap().values(), GcgCharacterLevelData::getHardLevelId);
            case "TRIGGER_GCG_UNLOCK_CHARACTER_GOLD_FACE_NUM" ->
                    (int)
                            GameData.getGcgCardFaceDataMap().values().stream()
                                    .filter(face -> "GCG_CARD_FACE_GOLD".equals(face.getCardFaceType()))
                                    .filter(face -> record.faces.contains(face.getItemId()))
                                    .filter(face -> GcgCollection.isCharacter(face.getCardId()))
                                    .count();
            case "TRIGGER_GCG_FULL_PROFICIENCY_CHARACTER_NUM" ->
                    (int) record.proficiency.values().stream().filter(points -> points >= param).count();
            default -> 0;
        };
    }

    private static <T> java.util.stream.IntStream goals(
            GcgRecord record, Collection<T> rows, ToIntFunction<T> level) {
        var levels = new HashSet<Integer>();
        rows.forEach(row -> levels.add(level.applyAsInt(row)));
        return record.goals.stream().mapToInt(goal -> goal / 1000).filter(levels::contains);
    }

    /** In how many of these games at least one goal is reached. */
    private static <T> int games(GcgRecord record, Collection<T> rows, ToIntFunction<T> level) {
        return (int) goals(record, rows, level).distinct().count();
    }

    /** How much of a shop's goods the player bought, of one item or (0) of all. */
    private static int bought(Player player, int shop, int item) {
        var goods = player.getServer().getShopSystem().getShopData().get(shop);
        if (goods == null) return 0;
        int count = 0;
        for (var offer : goods) {
            if (item != 0 && (offer.getGoodsItem() == null || offer.getGoodsItem().getId() != item))
                continue;
            var limit = player.getGoodsLimit(offer.getGoodsId());
            if (limit != null) count += limit.getHasBought();
        }
        return count;
    }

    private static int number(List<String> params, int index) {
        if (index >= params.size() || params.get(index).isBlank()) return 0;
        return Integer.parseInt(params.get(index).trim());
    }

    /** Coins that were spent count for the tasks too. */
    public static void onItem(Player player, int item, int count) {
        if (item != COINS || count <= 0) return;
        int now = player.getInventory().getItemCountById(COINS);
        GcgCollection.change(
                player, record -> record.coins = Math.max(record.coins + count, now));
    }

    /** Something outside the record changed that a task may count. */
    public static void check(Player player) {
        TOLD.remove(player);
    }

    static void onTick(Player player) {
        var record = player.getGcgRecord();
        if (record == null || TOLD.put(player, record) == record) return;
        InvestigationHandbookHelper.refreshAndNotify(player);
    }

    static void onLogout(Player player) {
        TOLD.remove(player);
    }
}
