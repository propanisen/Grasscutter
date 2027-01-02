package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.binout.MainQuestData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.city.WeeklyStories;
import emu.grasscutter.game.inventory.ItemType;
import emu.grasscutter.game.inventory.MaterialType;
import emu.grasscutter.game.quest.enums.*;
import emu.grasscutter.game.talk.exec.ExecNotifyGroupLuaTalkFinish;
import emu.grasscutter.scripts.SceneScriptIndex;
import emu.grasscutter.utils.FileUtils;
import emu.grasscutter.utils.JsonUtils;
import it.unimi.dsi.fastutil.ints.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.BiPredicate;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;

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
 *   <li>it must clear the monsters of a group without a script,
 *   <li>it waits for a Lua notify named after a group of its own quest that has no script, or that
 *       no script sends at all (Caribert 800922 waits for "13330272802", which the older script of
 *       group 133302728 does not have), or
 *   <li>its begin or finish actions address a group without a script that it needs (the gadget of
 *       the step lives in that group, as with Caribert's sphere step 800911). A talk that the
 *       client starts itself does not need it.
 * </ul>
 *
 * <p>A step that only waits for a cutscene also counts when every step after it is set in a scene
 * or domain without scripts: the cutscene leads there.
 *
 * <p>Finish conditions count together: when one of several is enough, the step is only unplayable
 * if none can be met.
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
    private static final int PAIMON = 1005;

    /** The steps that the end of a talk finishes. */
    static Supplier<Set<Integer>> answeredByTalks =
            () ->
                    ExecNotifyGroupLuaTalkFinish.answeredSteps(
                            GameData.getTalkConfigDataMap().values());

    /** Conditions that a player meets without anything from a group. */
    private static final Set<QuestContent> WITHOUT_GROUPS =
            EnumSet.of(
                    QuestContent.QUEST_CONTENT_QUEST_STATE_EQUAL,
                    QuestContent.QUEST_CONTENT_PRESENT_AT_SPECIFIC_SCENE,
                    QuestContent.QUEST_CONTENT_LEAVE_SCENE,
                    QuestContent.QUEST_CONTENT_LEAVE_SCENE_RANGE,
                    QuestContent.QUEST_CONTENT_UNLOCK_TRANS_POINT,
                    QuestContent.QUEST_CONTENT_GAME_TIME_TICK);

    static final String FILE = "Server/quest_skips.json";

    private static volatile UnplayableQuests current;

    private final Int2ObjectMap<String> stepReasons;
    private final IntSet brokenMains;
    private final IntSet blockedMains;
    private final Int2ObjectMap<String> keepReasons;

    UnplayableQuests(
            Int2ObjectMap<String> stepReasons,
            IntSet brokenMains,
            IntSet blockedMains,
            Int2ObjectMap<String> keepReasons) {
        this.stepReasons = stepReasons;
        this.brokenMains = brokenMains;
        this.blockedMains = blockedMains;
        this.keepReasons = keepReasons;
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

    /** Steps of {@link #FILE}: their scripts are there, but they cannot be finished yet. */
    record Listed(String missing, List<Integer> steps) {}

    static List<Listed> readListed(Path file) {
        if (!Files.isRegularFile(file)) return List.of();
        try (var in = Files.newBufferedReader(file)) {
            return JsonUtils.loadToList(in, Listed.class);
        } catch (IOException | RuntimeException e) {
            Grasscutter.getLogger().error("Could not read the quest steps to skip in {}", file, e);
            return List.of();
        }
    }

    /** Adds the listed steps; a reason found in the data stays. */
    void addListed(List<Listed> listed, IntFunction<QuestData> steps) {
        for (var entry : listed) {
            for (int id : entry.steps()) {
                var step = steps.apply(id);
                if (step == null) continue;
                stepReasons.putIfAbsent(id, entry.missing() + " is missing");
                brokenMains.add(step.getMainId());
            }
        }
    }

    /** Replaces the table, for tests. */
    static void use(UnplayableQuests table) {
        current = table;
    }

    private static UnplayableQuests fromGameData() {
        var index = SceneScriptIndex.get();
        var types = new Int2ObjectOpenHashMap<QuestType>();
        GameData.getMainQuestDataMap().forEach((id, main) -> types.put((int) id, typeOf(main)));
        var table =
                build(
                        index,
                        GameData.getQuestDataMap().values(),
                        types,
                        UnplayableQuests::dungeonScene,
                        // The weekly quests follow each other: one left out would end the series.
                        main -> hasSpecialReward(main) || WeeklyStories.concerns(main));
        table.addListed(readListed(FileUtils.getResourcePath(FILE)), GameData.getQuestDataMap()::get);
        Grasscutter.getLogger()
                .info(
                        "Quests without scene scripts: {} steps in {} main quests; {} unimportant"
                                + " world quests are not offered.",
                        table.stepReasons.size(),
                        table.brokenMains.size(),
                        table.blockedMains.size());
        return table;
    }

    /**
     * The quest type; Archon Quests carry none in the data, because AQ is the enum's zero value and
     * the export leaves zero values out.
     */
    static QuestType typeOf(MainQuestData main) {
        return main.getType() == null ? QuestType.AQ : main.getType();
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
        var groupsByMain = new Int2ObjectOpenHashMap<IntSet>();
        var steps = new Int2ObjectOpenHashMap<QuestData>();
        for (var quest : quests) {
            subToMain.put(quest.getSubId(), quest.getMainId());
            steps.put(quest.getSubId(), quest);
            groupsByMain
                    .computeIfAbsent(quest.getMainId(), k -> new IntOpenHashSet())
                    .addAll(namedGroups(quest));
        }

        // dependents.get(m): other main quests whose steps wait on main quest m
        var dependents = new Int2ObjectOpenHashMap<IntSet>();
        for (var quest : quests) {
            var reason =
                    whyUnplayable(
                            quest,
                            index,
                            dungeonScene,
                            groupsByMain.getOrDefault(quest.getMainId(), IntSets.EMPTY_SET),
                            steps::get);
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

        // An Archon Quest step that the next one waits for, while nothing sends its signal: no
        // script, no talk and no marker. The player would be stuck there for good.
        var needed = ArrivalSteps.neededSteps(quests);
        var answered = answeredByTalks.get();
        for (var quest : quests) {
            int id = quest.getSubId();
            if (types.get(quest.getMainId()) != QuestType.AQ
                    || reasons.containsKey(id)
                    || !needed.contains(id)
                    || answered.contains(id)) continue;
            var reason = nobodySends(quest, quests, index);
            if (reason == null) continue;
            reasons.put(id, reason);
            broken.add(quest.getMainId());
        }

        // A step that only waits for a cutscene, when every step after it is set in a scene without
        // scripts or in a domain without them: the cutscene leads there, and the client asks to
        // enter it as a domain, which is refused (Caribert 800909 and 801018 lead into the empty
        // house, scene 20180; 801214 into the cavern, domain 1176).
        var followers = new Int2ObjectOpenHashMap<IntList>();
        for (var quest : quests) {
            for (var accept : nonNull(quest.getAcceptCond())) {
                if (accept != null
                        && accept.getType() == QuestCond.QUEST_COND_STATE_EQUAL
                        && accept.getParam() != null
                        && accept.getParam().length >= 2
                        && accept.getParam()[1] == QuestState.QUEST_STATE_FINISHED.getValue())
                    followers
                            .computeIfAbsent(accept.getParam()[0], k -> new IntArrayList())
                            .add(quest.getSubId());
            }
        }
        for (var quest : quests) {
            if (reasons.containsKey(quest.getSubId()) || !onlyWaitsForCutscene(quest)) continue;
            var next = followers.get(quest.getSubId());
            if (next == null || next.isEmpty()) continue;
            String place = null;
            for (int follower : next) {
                var reason = reasons.get(follower);
                var where = reason == null ? null : placeOf(reason);
                if (where == null) {
                    place = null;
                    break;
                }
                if (place == null) place = where;
            }
            if (place != null) {
                reasons.put(
                        quest.getSubId(),
                        "its cutscene leads into " + place + ", which has no scene scripts");
                broken.add(quest.getMainId());
            }
        }

        // What follows the way into such a domain without a marker of its own plays inside it (Come
        // Play With the Moon 7612204, 7612202 and 7612203: domain 1298). World quests only.
        var inside = new ArrayDeque<QuestData>();
        for (var quest : quests)
            if (reasons.containsKey(quest.getSubId())
                    && types.get(quest.getMainId()) == QuestType.WQ
                    && onlyEntersDomain(quest)) inside.add(quest);
        while (!inside.isEmpty()) {
            var entry = inside.poll();
            for (int id : followers.getOrDefault(entry.getSubId(), IntList.of())) {
                var step = steps.get(id);
                if (step == null
                        || step.getMainId() != entry.getMainId()
                        || reasons.containsKey(id)
                        || step.getAcceptCond().size() != 1
                        || step.isHidden()
                        || step.isFinishParent()
                        || hasMarker(step)) continue;
                reasons.put(id, "it plays in a domain that cannot be entered");
                inside.add(step);
            }
        }

        var blocked = new IntOpenHashSet();
        var keep = new Int2ObjectOpenHashMap<String>();
        var memo = new Int2ObjectOpenHashMap<String>();
        for (int main : broken) {
            if (types.get(main) != QuestType.WQ) continue;
            var why =
                    matters(
                            main,
                            broken,
                            types,
                            unlocks,
                            dependents,
                            specialReward,
                            memo,
                            new IntOpenHashSet());
            if (why.isEmpty()) blocked.add(main);
            else keep.put(main, why);
        }
        return new UnplayableQuests(reasons, broken, blocked, keep);
    }

    /**
     * Why a broken world quest must stay, or "" if it need not: it unlocks something, has a special
     * reward, or a quest that is not itself a dropped world quest waits for it.
     */
    private static String matters(
            int main,
            IntSet broken,
            Int2ObjectMap<QuestType> types,
            IntSet unlocks,
            Int2ObjectMap<IntSet> dependents,
            IntPredicate specialReward,
            Int2ObjectMap<String> memo,
            IntSet visiting) {
        if (memo.containsKey(main)) return memo.get(main);
        if (!visiting.add(main)) return "";
        String result = "";
        if (unlocks.contains(main)) result = "unlocks an area, waypoint, open state or gliding";
        else if (specialReward.test(main)) result = "its reward cannot be had elsewhere";
        else {
            var next = new IntArrayList(dependents.getOrDefault(main, IntSets.EMPTY_SET));
            next.sort(null);
            for (int other : next) {
                if (types.get(other) != QuestType.WQ || !broken.contains(other)) {
                    result = "main quest " + other + " waits for it";
                    break;
                }
                if (!matters(
                                other,
                                broken,
                                types,
                                unlocks,
                                dependents,
                                specialReward,
                                memo,
                                visiting)
                        .isEmpty()) {
                    result = "main quest " + other + " waits for it";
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
        return whyUnplayable(quest, index, dungeonScene, namedGroups(quest), id -> null);
    }

    /** Groups that a step's actions name, by any group action, also ones that only drop a group. */
    static IntSet namedGroups(QuestData quest) {
        var out = new IntOpenHashSet();
        for (var list :
                List.of(
                        nonNull(quest.getBeginExec()),
                        nonNull(quest.getFinishExec()),
                        nonNull(quest.getFailExec()))) {
            for (var exec : list) {
                if (exec == null || exec.getType() == null || exec.getParam() == null) continue;
                if (!exec.getType().name().contains("GROUP")) continue;
                for (var param : exec.getParam()) {
                    if (param == null) continue;
                    for (var token : param.split("[,;]")) {
                        var value = token.trim();
                        if (value.length() == 9 && value.chars().allMatch(Character::isDigit))
                            out.add(Integer.parseInt(value));
                    }
                }
            }
        }
        return out;
    }

    /**
     * @param questGroups groups that the actions of the step's main quest name; a Lua notify whose
     *     name starts with one of them comes from that group's script
     * @param steps step data by id, to see which steps only start after this one
     */
    static String whyUnplayable(
            QuestData quest,
            SceneScriptIndex index,
            IntUnaryOperator dungeonScene,
            IntSet questGroups,
            IntFunction<QuestData> steps) {
        var conds = nonNull(quest.getFinishCond());
        // The server sends a signal that is missing when the player reaches the marker.
        var sentAtMarker = ArrivalSteps.goalOf(quest, index) == null ? Set.<String>of()
                : Set.copyOf(ExecNotifyGroupLuaTalkFinish.missingNotifies(quest, index));
        if (!conds.isEmpty()) {
            // A condition that can never be met counts 0, every other one 1; the step cannot
            // finish when its combinator fails even with all the others met.
            var possible = new int[conds.size()];
            String first = null;
            for (int i = 0; i < conds.size(); i++) {
                var reason = whyImpossible(conds.get(i), index, dungeonScene, questGroups);
                if (reason == null) reason = notifyFromStubOnly(quest, conds.get(i), index);
                if (isNotify(conds.get(i), sentAtMarker)) reason = null;
                // Waiting for a step that only starts after this one never helps (Caribert 800917
                // waits for 800922, which waits for 800917); it alone does not make a step
                // unplayable, only together with a missing script.
                boolean loop = waitsForLaterStep(quest, conds.get(i), steps);
                possible[i] = reason == null && !loop ? 1 : 0;
                if (first == null) first = reason;
            }
            if (first != null && !LogicType.calculate(quest.getFinishCondComb(), possible))
                return first;
        }
        var guide = quest.getGuide();
        if (guide != null) {
            int scene = guide.getGuideScene();
            if (scene > 0 && scene != OPEN_WORLD && !index.canPlayScene(scene))
                return "scene " + scene + " has no scene scripts";
        }
        var missing = new IntLinkedOpenHashSet();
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
                        if (!index.hasGroup(group)) missing.add(group);
                    }
                }
            }
        }
        return missing.isEmpty() || finishesWithoutGroups(quest, missing, steps, sentAtMarker, index)
                ? null
                : "group " + missing.firstInt() + " has no script";
    }

    private static boolean namesAny(List<QuestData.QuestExecParam> execs, IntSet groups) {
        for (var exec : nonNull(execs)) {
            if (exec == null || exec.getParam() == null) continue;
            for (var param : exec.getParam())
                for (int group : groups)
                    if (param != null && param.contains(Integer.toString(group))) return true;
        }
        return false;
    }

    private static boolean isNotify(
            QuestData.QuestContentCondition cond, Set<String> names) {
        return cond != null
                && cond.getType() == QuestContent.QUEST_CONTENT_LUA_NOTIFY
                && cond.getParamStr() != null
                && names.contains(cond.getParamStr());
    }

    /** Whether the step can end although these groups, which its actions name, have no script. */
    private static boolean finishesWithoutGroups(
            QuestData quest,
            IntSet missing,
            IntFunction<QuestData> steps,
            Set<String> sentAtMarker,
            SceneScriptIndex index) {
        var conds = nonNull(quest.getFinishCond());
        if (conds.isEmpty()) return false;
        var possible = new int[conds.size()];
        for (int i = 0; i < conds.size(); i++) {
            var cond = conds.get(i);
            if (cond == null || cond.getType() == null) continue;
            boolean talk =
                    cond.getType() == QuestContent.QUEST_CONTENT_COMPLETE_TALK
                            && cond.getParam() != null
                            && cond.getParam().length > 0
                            && startsWithoutGroups.test(cond.getParam()[0], missing);
            boolean other =
                    WITHOUT_GROUPS.contains(cond.getType())
                            && !waitsForLaterStep(quest, cond, steps);
            // The missing groups only follow when the step is over: the signal comes from a group
            // that is there, and the client plays the cutscene.
            boolean signal =
                    !namesAny(quest.getBeginExec(), missing)
                            && (cond.getType() == QuestContent.QUEST_CONTENT_FINISH_PLOT
                                    || cond.getType() == QuestContent.QUEST_CONTENT_LUA_NOTIFY
                                            && cond.getParamStr() != null
                                            && Boolean.TRUE.equals(
                                                    index.mentions(cond.getParamStr())));
            possible[i] =
                    talk || other || signal || isNotify(cond, sentAtMarker) ? 1 : 0;
        }
        return LogicType.calculate(quest.getFinishCondComb(), possible);
    }

    /**
     * Whether the client can start the talk without the scripts of these groups. It places the
     * people of a quest itself; only those of older quests stand in a group. A talk at a gadget
     * needs the gadget, and one with nobody but Paimon is started by a gadget or a place.
     */
    static BiPredicate<Integer, IntSet> startsWithoutGroups =
            (id, groups) -> {
                var talk = GameData.getTalkConfigDataMap().get((int) id);
                if (talk == null || talk.needsGadget() || talk.marksAny(groups)) return false;
                var people = talk.getNpcId() == null ? List.<Integer>of() : talk.getNpcId();
                if (people.equals(List.of(PAIMON))) return false;
                return GameData.getSceneNpcBornData().values().stream()
                        .flatMap(scene -> scene.getBornPosList().stream())
                        .noneMatch(
                                npc ->
                                        groups.contains(npc.getGroupId())
                                                && people.contains(npc.getConfigId()));
            };

    /** "scene 20180" or "domain 1176" when a step's reason is an empty scene or domain. */
    private static String placeOf(String reason) {
        var words = reason.split(" ");
        if (words.length < 2) return null;
        if (reason.startsWith("scene ") || reason.startsWith("domain "))
            return words[0] + " " + words[1];
        return null;
    }

    private static boolean onlyWaitsForCutscene(QuestData quest) {
        var conds = nonNull(quest.getFinishCond());
        if (conds.isEmpty()) return false;
        for (var cond : conds) {
            if (cond == null || cond.getType() != QuestContent.QUEST_CONTENT_FINISH_PLOT)
                return false;
        }
        return true;
    }

    private static boolean onlyEntersDomain(QuestData quest) {
        var conds = nonNull(quest.getFinishCond());
        return !conds.isEmpty()
                && conds.stream()
                        .allMatch(
                                c ->
                                        c != null
                                                && c.getType()
                                                        == QuestContent.QUEST_CONTENT_ENTER_DUNGEON);
    }

    private static boolean hasMarker(QuestData quest) {
        var guide = quest.getGuide();
        return guide != null
                && guide.getParam() != null
                && guide.getParam().stream().anyMatch(p -> p != null && !p.isBlank());
    }

    /** Whether the condition waits for a step that is only started once this step is finished. */
    private static boolean waitsForLaterStep(
            QuestData quest, QuestData.QuestContentCondition cond, IntFunction<QuestData> steps) {
        if (cond == null
                || cond.getType() != QuestContent.QUEST_CONTENT_QUEST_STATE_EQUAL
                || cond.getParam() == null
                || cond.getParam().length < 2
                || cond.getParam()[1] != QuestState.QUEST_STATE_FINISHED.getValue()) return false;
        var other = steps.apply(cond.getParam()[0]);
        if (other == null || other.getAcceptCond() == null) return false;
        for (var accept : other.getAcceptCond()) {
            if (accept != null
                    && accept.getType() == QuestCond.QUEST_COND_STATE_EQUAL
                    && accept.getParam() != null
                    && accept.getParam().length >= 2
                    && accept.getParam()[0] == quest.getSubId()
                    && accept.getParam()[1] == QuestState.QUEST_STATE_FINISHED.getValue())
                return true;
        }
        return false;
    }

    /**
     * A Lua notify that no script writes, while every group the step's own actions name has only a
     * generated stub script (or none): nothing can ever send it. Snezhnaya Act I waited at 701104
     * for "Q70110401", and the groups 133700006 and 133704009 of that step are stubs.
     */
    static String notifyFromStubOnly(
            QuestData quest, QuestData.QuestContentCondition cond, SceneScriptIndex index) {
        if (cond == null || cond.getType() != QuestContent.QUEST_CONTENT_LUA_NOTIFY) return null;
        var name = cond.getParamStr();
        if (name == null || name.isBlank() || !Boolean.FALSE.equals(index.mentions(name)))
            return null;
        var groups = new IntOpenHashSet();
        for (var list : List.of(nonNull(quest.getBeginExec()), nonNull(quest.getFinishExec()))) {
            for (var exec : list) {
                if (exec == null || exec.getParam() == null) continue;
                for (var param : exec.getParam()) {
                    if (param == null) continue;
                    for (var token : param.split("[,;]")) {
                        var value = token.trim();
                        if (value.length() == 9 && value.chars().allMatch(Character::isDigit))
                            groups.add(Integer.parseInt(value));
                    }
                }
            }
        }
        if (groups.isEmpty()) return null;
        for (int group : groups)
            if (index.hasGroup(group) && !index.isStub(group)) return null;
        return "no script sends notify " + name + " (groups " + groups + " are only stubs)";
    }

    /** Why the signals of a step come from nowhere, or null if one of them or another way is left. */
    private static String nobodySends(
            QuestData quest, Collection<QuestData> quests, SceneScriptIndex index) {
        var missing = ExecNotifyGroupLuaTalkFinish.missingNotifies(quest, index);
        if (missing.isEmpty() || missing.stream().anyMatch(ArrivalSteps::isFailure)) return null;
        if (quest.getFinishCondComb() == LogicType.LOGIC_OR
                && missing.size() < quest.getFinishCond().size()) return null;
        for (var name : missing) {
            if (name.length() < 9 || !name.substring(0, 9).chars().allMatch(Character::isDigit))
                continue;
            int group = Integer.parseInt(name.substring(0, 9));
            // The script puts its names together: it may well send this one.
            if (index.hasGroup(group) && index.buildsNotifyNames(group)) return null;
        }
        if (ArrivalSteps.goalOf(quest, index) != null
                || ArrivalSteps.sharedGoal(quest, quests, index) != null) return null;
        return "nothing sends notify " + String.join(", ", missing);
    }

    /** Why one finish condition can never be met, or null. */
    private static String whyImpossible(
            QuestData.QuestContentCondition cond,
            SceneScriptIndex index,
            IntUnaryOperator dungeonScene,
            IntSet questGroups) {
        if (cond == null || cond.getType() == null || cond.getParam() == null) return null;
        if (cond.getType() == QuestContent.QUEST_CONTENT_LUA_NOTIFY) {
            var name = cond.getParamStr() == null ? "" : cond.getParamStr();
            if (name.length() <= 9 || !name.chars().allMatch(Character::isDigit)) return null;
            int group = Integer.parseInt(name.substring(0, 9));
            if (!questGroups.contains(group)) return null;
            if (!index.hasGroup(group))
                return "group " + group + " has no script (notify " + name + ")";
            if (!index.buildsNotifyNames(group) && Boolean.FALSE.equals(index.sendsNotify(name)))
                return "no script sends notify " + name;
            return null;
        }
        if (cond.getParam().length == 0) return null;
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

    /** Why a broken world quest is still offered, or null. */
    public String keepReason(int mainId) {
        return this.keepReasons.get(mainId);
    }

    /** Steps that cannot work, by step id. */
    public Int2ObjectMap<String> stepReasons() {
        return Int2ObjectMaps.unmodifiable(this.stepReasons);
    }

    /** Whether any step of the main quest cannot work. */
    public boolean isBroken(int mainId) {
        return this.brokenMains.contains(mainId);
    }

    /** Whether a step of this quest type is skipped when it cannot work. */
    static boolean skipsSteps(QuestType type) {
        return type != null && SKIPPED_TYPES.contains(type);
    }

    /** Whether the client has a talk with this id: from the talk table or a quest's talk list. */
    static IntPredicate talkKnown =
            id ->
                    GameData.getTalkConfigDataMap().containsKey(id)
                            || GameData.getQuestTalkMap().containsKey(id);

    /**
     * Why a step that only waits for talks can never finish, or null: none of its talks exists in
     * the talk data, so the client never starts one (A Teapot to Call Home, step 1100803, waits for
     * talk 1100803, of which only the dialog line is left).
     */
    static String missingTalkReason(QuestData quest) {
        if (quest == null) return null;
        var conds = nonNull(quest.getFinishCond());
        if (conds.isEmpty()) return null;
        var possible = new int[conds.size()];
        Integer missing = null;
        for (int i = 0; i < conds.size(); i++) {
            var cond = conds.get(i);
            if (cond == null
                    || cond.getType() != QuestContent.QUEST_CONTENT_COMPLETE_TALK
                    || cond.getParam() == null
                    || cond.getParam().length == 0
                    || cond.getParam()[0] <= 0) return null;
            int talk = cond.getParam()[0];
            if (talkKnown.test(talk)) possible[i] = 1;
            else if (missing == null) missing = talk;
        }
        if (missing == null || LogicType.calculate(quest.getFinishCondComb(), possible)) return null;
        return "talk " + missing + " is missing from the talk data";
    }

    /** Skips a step that just started if it cannot work. */
    static void onQuestStarted(GameQuest quest) {
        var listed = get().reason(quest.getSubQuestId());
        var reason = listed != null ? listed : missingTalkReason(quest.getQuestData());
        if (reason == null) return;
        var main = GameData.getMainQuestDataMap().get(quest.getMainQuestId());
        if (main == null || !skipsSteps(typeOf(main))) return;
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
