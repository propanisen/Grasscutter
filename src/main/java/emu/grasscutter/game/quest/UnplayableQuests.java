package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.binout.MainQuestData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.inventory.ItemType;
import emu.grasscutter.game.inventory.MaterialType;
import emu.grasscutter.game.quest.enums.*;
import emu.grasscutter.scripts.SceneScriptIndex;
import it.unimi.dsi.fastutil.ints.*;
import java.util.*;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;

/**
 * Quest steps that cannot work because their scene scripts are missing from the resources.
 *
 * <p>The community resource packs carry server scene scripts from an older game version. Newer
 * quest scenes, domains and groups have no script, so their people, gadgets, monsters and triggers
 * never appear and the step waits forever. A step counts as unplayable when
 *
 * <ul>
 *   <li>it must enter or finish a domain whose scene has no block script,
 *   <li>its guide points into a scene other than the open world that has no block script,
 *   <li>it must clear the monsters of a group without a script, or
 *   <li>its begin or finish actions address a group without a script (the talk partner or gadget of
 *       the step lives in that group, as with Caribert's sphere step 800911).
 * </ul>
 *
 * <p>Archon, story and world quests that matter skip such a step as if the player had just done it,
 * so the story goes on. A world quest that is broken and matters to nothing else is not offered at
 * all: no follow-up quest waits for it, it unlocks nothing and its reward holds no weapon,
 * namecard, gadget, furnishing blueprint, outfit or character.
 */
public final class UnplayableQuests {
    private static final Set<QuestExec> GROUP_EXECS =
            EnumSet.of(
                    QuestExec.QUEST_EXEC_REGISTER_DYNAMIC_GROUP,
                    QuestExec.QUEST_EXEC_REGISTER_DYNAMIC_GROUP_ONLY,
                    QuestExec.QUEST_EXEC_REFRESH_GROUP_SUITE,
                    QuestExec.QUEST_EXEC_REFRESH_GROUP_MONSTER,
                    QuestExec.QUEST_EXEC_NOTIFY_GROUP_LUA);
    private static final Set<QuestExec> UNLOCK_EXECS =
            EnumSet.of(
                    QuestExec.QUEST_EXEC_SET_OPEN_STATE,
                    QuestExec.QUEST_EXEC_BATCH_SET_OPEN_STATE,
                    QuestExec.QUEST_EXEC_UNLOCK_AREA,
                    QuestExec.QUEST_EXEC_UNLOCK_POINT,
                    QuestExec.QUEST_EXEC_SET_MAP_LAYER_UNLOCK_STATE,
                    QuestExec.QUEST_EXEC_SET_IS_FLYABLE,
                    QuestExec.QUEST_EXEC_UNLOCK_PLAYER_WORLD_SCENE);
    private static final Set<MaterialType> SPECIAL_MATERIALS =
            EnumSet.of(
                    MaterialType.MATERIAL_NAMECARD,
                    MaterialType.MATERIAL_WIDGET,
                    MaterialType.MATERIAL_FURNITURE_FORMULA,
                    MaterialType.MATERIAL_COSTUME,
                    MaterialType.MATERIAL_AVATAR);
    private static final Set<QuestType> SKIPPED_TYPES =
            EnumSet.of(QuestType.AQ, QuestType.LQ, QuestType.WQ);
    private static final int OPEN_WORLD = 3;

    private static volatile UnplayableQuests current;

    private final Int2ObjectMap<String> stepReasons;
    private final IntSet brokenMains;
    private final IntSet blockedMains;

    UnplayableQuests(Int2ObjectMap<String> stepReasons, IntSet brokenMains, IntSet blockedMains) {
        this.stepReasons = stepReasons;
        this.brokenMains = brokenMains;
        this.blockedMains = blockedMains;
    }

    /** The table for the loaded resources, built on first use. */
    public static UnplayableQuests get() {
        var table = current;
        if (table == null) {
            synchronized (UnplayableQuests.class) {
                table = current;
                if (table == null) {
                    table = fromGameData();
                    current = table;
                }
            }
        }
        return table;
    }

    /** Replaces the table, for tests. */
    static void use(UnplayableQuests table) {
        current = table;
    }

    private static UnplayableQuests fromGameData() {
        var index = SceneScriptIndex.get();
        var types = new Int2ObjectOpenHashMap<QuestType>();
        GameData.getMainQuestDataMap()
                .forEach((id, main) -> {
                    if (main.getType() != null) types.put((int) id, main.getType());
                });
        var table =
                build(
                        index,
                        GameData.getQuestDataMap().values(),
                        types,
                        UnplayableQuests::dungeonScene,
                        UnplayableQuests::hasSpecialReward);
        Grasscutter.getLogger()
                .info(
                        "Quests without scene scripts: {} steps in {} main quests; {} unimportant"
                                + " world quests are not offered.",
                        table.stepReasons.size(),
                        table.brokenMains.size(),
                        table.blockedMains.size());
        return table;
    }

    private static int dungeonScene(int dungeonId) {
        var dungeon = GameData.getDungeonDataMap().get(dungeonId);
        return dungeon == null ? -1 : dungeon.getSceneId();
    }

    private static boolean hasSpecialReward(int mainId) {
        MainQuestData main = GameData.getMainQuestDataMap().get(mainId);
        if (main == null || main.getRewardIdList() == null) return false;
        for (int rewardId : main.getRewardIdList()) {
            var reward = GameData.getRewardDataMap().get(rewardId);
            if (reward == null || reward.getRewardItemList() == null) continue;
            for (var entry : reward.getRewardItemList()) {
                var item = GameData.getItemDataMap().get(entry.getId());
                if (item == null) continue;
                if (item.getItemType() == ItemType.ITEM_WEAPON
                        || SPECIAL_MATERIALS.contains(item.getMaterialType())) return true;
            }
        }
        return false;
    }

    /**
     * Classifies every step and main quest.
     *
     * @param dungeonScene scene id of a dungeon, or -1 if unknown
     * @param specialReward whether a main quest's reward holds something that cannot be had
     *     elsewhere
     */
    static UnplayableQuests build(
            SceneScriptIndex index,
            Collection<QuestData> quests,
            Int2ObjectMap<QuestType> types,
            IntUnaryOperator dungeonScene,
            IntPredicate specialReward) {
        var reasons = new Int2ObjectOpenHashMap<String>();
        var broken = new IntOpenHashSet();
        var unlocks = new IntOpenHashSet();
        var subToMain = new Int2IntOpenHashMap();
        for (var quest : quests) subToMain.put(quest.getSubId(), quest.getMainId());

        // dependents.get(m): other main quests whose steps wait on main quest m
        var dependents = new Int2ObjectOpenHashMap<IntSet>();
        for (var quest : quests) {
            var reason = whyUnplayable(quest, index, dungeonScene);
            if (reason != null) {
                reasons.put(quest.getSubId(), reason);
                broken.add(quest.getMainId());
            }
            if (anyExec(quest, UNLOCK_EXECS)) unlocks.add(quest.getMainId());
            for (int other : referencedMains(quest, subToMain, types)) {
                if (other != quest.getMainId())
                    dependents
                            .computeIfAbsent(other, k -> new IntOpenHashSet())
                            .add(quest.getMainId());
            }
        }

        var blocked = new IntOpenHashSet();
        var memo = new Int2BooleanOpenHashMap();
        for (int main : broken) {
            if (types.get(main) != QuestType.WQ) continue;
            if (!matters(
                    main,
                    broken,
                    types,
                    unlocks,
                    dependents,
                    specialReward,
                    memo,
                    new IntOpenHashSet())) blocked.add(main);
        }
        return new UnplayableQuests(reasons, broken, blocked);
    }

    /**
     * Whether a broken world quest must stay: it unlocks something, has a special reward, or a
     * quest that is not itself a dropped world quest waits for it.
     */
    private static boolean matters(
            int main,
            IntSet broken,
            Int2ObjectMap<QuestType> types,
            IntSet unlocks,
            Int2ObjectMap<IntSet> dependents,
            IntPredicate specialReward,
            Int2BooleanMap memo,
            IntSet visiting) {
        if (memo.containsKey(main)) return memo.get(main);
        if (!visiting.add(main)) return false;
        boolean result = unlocks.contains(main) || specialReward.test(main);
        if (!result) {
            for (int next : dependents.getOrDefault(main, IntSets.EMPTY_SET)) {
                if (types.get(next) != QuestType.WQ
                        || !broken.contains(next)
                        || matters(
                                next,
                                broken,
                                types,
                                unlocks,
                                dependents,
                                specialReward,
                                memo,
                                visiting)) {
                    result = true;
                    break;
                }
            }
        }
        memo.put(main, result);
        return result;
    }

    private static IntSet referencedMains(
            QuestData quest, Int2IntMap subToMain, Int2ObjectMap<QuestType> types) {
        var out = new IntOpenHashSet();
        if (quest.getAcceptCond() != null)
            for (var cond : quest.getAcceptCond()) addReference(cond, subToMain, types, out);
        if (quest.getFinishCond() != null)
            for (var cond : quest.getFinishCond()) addReference(cond, subToMain, types, out);
        return out;
    }

    private static void addReference(
            QuestData.QuestCondition<?> cond,
            Int2IntMap subToMain,
            Int2ObjectMap<QuestType> types,
            IntSet out) {
        if (cond == null || cond.getType() == null || cond.getParam() == null) return;
        if (cond.getParam().length == 0) return;
        var name = cond.getType().name();
        if (!name.contains("STATE")
                || !(name.contains("QUEST") || name.startsWith("QUEST_COND_STATE"))) return;
        int target = cond.getParam()[0];
        if (subToMain.containsKey(target)) out.add(subToMain.get(target));
        else if (types.containsKey(target)) out.add(target);
    }

    private static boolean anyExec(QuestData quest, Set<QuestExec> types) {
        for (var list : List.of(nonNull(quest.getBeginExec()), nonNull(quest.getFinishExec()))) {
            for (var exec : list) if (exec != null && types.contains(exec.getType())) return true;
        }
        return false;
    }

    private static <T> List<T> nonNull(List<T> list) {
        return list == null ? List.of() : list;
    }

    /** Why a step cannot work with the loaded scripts, or null if it can. */
    static String whyUnplayable(
            QuestData quest, SceneScriptIndex index, IntUnaryOperator dungeonScene) {
        for (var cond : nonNull(quest.getFinishCond())) {
            if (cond == null || cond.getType() == null || cond.getParam() == null) continue;
            if (cond.getParam().length == 0) continue;
            int param = cond.getParam()[0];
            switch (cond.getType()) {
                case QUEST_CONTENT_ENTER_DUNGEON, QUEST_CONTENT_FINISH_DUNGEON -> {
                    int scene = dungeonScene.applyAsInt(param);
                    if (scene > 0 && !index.canPlayScene(scene))
                        return "domain " + param + " (scene " + scene + ") has no scene scripts";
                }
                case QUEST_CONTENT_CLEAR_GROUP_MONSTER -> {
                    if (isGroupId(param) && !index.hasGroup(param))
                        return "group " + param + " has no script";
                }
                default -> {}
            }
        }
        var guide = quest.getGuide();
        if (guide != null) {
            int scene = guide.getGuideScene();
            if (scene > 0 && scene != OPEN_WORLD && !index.canPlayScene(scene))
                return "scene " + scene + " has no scene scripts";
        }
        for (var list : List.of(nonNull(quest.getBeginExec()), nonNull(quest.getFinishExec()))) {
            for (var exec : list) {
                if (exec == null
                        || !GROUP_EXECS.contains(exec.getType())
                        || exec.getParam() == null) continue;
                for (var param : exec.getParam()) {
                    if (param == null) continue;
                    for (var token : param.split("[,;]")) {
                        var value = token.trim();
                        if (value.length() != 9 || !value.chars().allMatch(Character::isDigit))
                            continue;
                        int group = Integer.parseInt(value);
                        if (!index.hasGroup(group)) return "group " + group + " has no script";
                    }
                }
            }
        }
        return null;
    }

    private static boolean isGroupId(int value) {
        return value >= 100_000_000 && value <= 999_999_999;
    }

    /** Why the step cannot work, or null. */
    public String reason(int subId) {
        return this.stepReasons.get(subId);
    }

    /** Whether the main quest is a broken world quest that nothing needs, and is not offered. */
    public boolean isBlocked(int mainId) {
        return this.blockedMains.contains(mainId);
    }

    /** Whether any step of the main quest cannot work. */
    public boolean isBroken(int mainId) {
        return this.brokenMains.contains(mainId);
    }

    /** Whether a step of this quest type is skipped when it cannot work. */
    static boolean skipsSteps(QuestType type) {
        return type != null && SKIPPED_TYPES.contains(type);
    }

    /** Skips a step that just started if it cannot work. */
    static void onQuestStarted(GameQuest quest) {
        var reason = get().reason(quest.getSubQuestId());
        if (reason == null) return;
        var main = GameData.getMainQuestDataMap().get(quest.getMainQuestId());
        if (main == null || !skipsSteps(main.getType())) return;
        QuestManager.eventExecutor.submit(() -> skip(quest, reason));
    }

    /** Skips the running steps that cannot work, for steps started before this check existed. */
    static void resumeOnLogin(QuestManager manager) {
        for (var main : List.copyOf(manager.getMainQuests().values())) {
            for (var quest : List.copyOf(main.getChildQuests().values())) {
                if (quest.getState() == QuestState.QUEST_STATE_UNFINISHED) onQuestStarted(quest);
            }
        }
    }

    private static void skip(GameQuest quest, String reason) {
        if (quest.getState() != QuestState.QUEST_STATE_UNFINISHED) return;
        Grasscutter.getLogger()
                .info(
                        "Skipping quest step {} of main quest {} for uid {}: {}.",
                        quest.getSubQuestId(),
                        quest.getMainQuestId(),
                        quest.getOwner().getUid(),
                        reason);
        quest.getOwner()
                .dropMessage(
                        "Quest step "
                                + quest.getSubQuestId()
                                + " was skipped: "
                                + reason
                                + " in the server resources, so it cannot be played here.");
        quest.finish();
    }
}
