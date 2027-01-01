package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.scripts.SceneScriptIndex;
import emu.grasscutter.utils.FileUtils;
import emu.grasscutter.utils.JsonUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import javax.annotation.Nullable;

/**
 * Where a quest puts the player in a room that is only there for a talk.
 *
 * <p>Several steps, even of different quests, use the same room, but the room has one point of
 * arrival. The talk of the step can be far away from it, or behind a closed gate. In such a room
 * the player arrives at the place the step names instead. {@code Server/quest_arrivals.json} in the
 * resource pack has the places of the steps that only name a person.
 */
final class QuestArrival {
    static final String FILE = "Server/quest_arrivals.json";

    /** Nearer than this the player walks. */
    private static final double WALKING_DISTANCE = 150;

    private static final Pattern PLACE =
            Pattern.compile("\\[(\\d+)_\\d+:([-\\d.]+),([-\\d.]+),([-\\d.]+)");

    /** The place of the talk of a step. */
    record Arrival(int step, List<Float> pos) {}

    private static volatile Map<Integer, Position> places;

    private QuestArrival() {}

    /** The place to arrive at, {@code null} to keep the room's own. */
    @Nullable static Position entering(Player player, int sceneId, @Nullable Position start) {
        if (!QuestManager.isQuestingActive()
                || start == null
                || !SceneScriptIndex.get().isTalkRoom(sceneId)) return null;
        for (var main : player.getQuestManager().getActiveMainQuests()) {
            var place = placeIn(main.getChildQuests().values(), sceneId);
            if (place != null) return place.computeDistance(start) > WALKING_DISTANCE ? place : null;
        }
        return null;
    }

    /** A quest that goes on in another part of the room brings the player there. */
    static void onStepFinished(GameQuest step) {
        var player = step.getMainQuest() == null ? null : step.getMainQuest().getOwner();
        var scene = player == null ? null : player.getScene();
        if (scene == null
                || scene.getHost() != player
                || !entersScene(step.getQuestData(), scene.getId())
                || !SceneScriptIndex.get().isTalkRoom(scene.getId())) return;
        var place = after(step, step.getMainQuest().getChildQuests().values(), scene.getId());
        if (place != null && place.computeDistance(player.getPosition()) > WALKING_DISTANCE)
            scene.getWorld().transferPlayerToScene(player, scene.getId(), place);
    }

    /** The place of the running step, or of the one that follows when it is done by entering. */
    @Nullable static Position placeIn(Collection<GameQuest> steps, int sceneId) {
        for (var step : steps) {
            if (step.getState() != QuestState.QUEST_STATE_UNFINISHED) continue;
            var place =
                    entersScene(step.getQuestData(), sceneId)
                            ? after(step, steps, sceneId)
                            : placeOf(step.getQuestData(), sceneId);
            if (place != null) return place;
        }
        return null;
    }

    @Nullable private static Position after(GameQuest step, Collection<GameQuest> steps, int sceneId) {
        return steps.stream()
                .map(GameQuest::getQuestData)
                .filter(data -> data != null && data.getOrder() > step.getQuestData().getOrder())
                .min(Comparator.comparingInt(QuestData::getOrder))
                .map(data -> placeOf(data, sceneId))
                .orElse(null);
    }

    @Nullable private static Position placeOf(@Nullable QuestData step, int sceneId) {
        var guide = step == null ? null : step.getGuide();
        if (guide == null || guide.getGuideScene() != sceneId) return null;
        var known = places;
        if (known == null) places = known = read(FileUtils.getResourcePath(FILE));
        var place = known.get(step.getId());
        if (place != null) return new Position(place);
        if (guide.getParam() == null || guide.getParam().isEmpty()) return null;
        return parse(guide.getParam().get(0), sceneId);
    }

    /** Reads "[scene_number:x,y,z…]". */
    @Nullable static Position parse(@Nullable String text, int sceneId) {
        var match = text == null ? null : PLACE.matcher(text);
        if (match == null || !match.find() || Integer.parseInt(match.group(1)) != sceneId) return null;
        return new Position(
                Float.parseFloat(match.group(2)),
                Float.parseFloat(match.group(3)),
                Float.parseFloat(match.group(4)));
    }

    private static boolean entersScene(@Nullable QuestData step, int sceneId) {
        if (step == null || step.getFinishCond() == null) return false;
        return step.getFinishCond().stream()
                .filter(cond -> cond.getParam() != null && cond.getParam().length > 0)
                .anyMatch(
                        cond ->
                                switch (cond.getType()) {
                                    case QUEST_CONTENT_PRESENT_AT_SPECIFIC_SCENE ->
                                            cond.getParam()[0] == sceneId;
                                    case QUEST_CONTENT_ENTER_DUNGEON -> {
                                        var dungeon =
                                                GameData.getDungeonDataMap().get(cond.getParam()[0]);
                                        yield dungeon != null && dungeon.getSceneId() == sceneId;
                                    }
                                    default -> false;
                                });
    }

    static Map<Integer, Position> read(Path file) {
        if (!Files.isRegularFile(file)) return Map.of();
        try (var in = Files.newBufferedReader(file)) {
            var read = new HashMap<Integer, Position>();
            for (var entry : JsonUtils.loadToList(in, Arrival.class))
                read.put(entry.step(), new Position(entry.pos()));
            return read;
        } catch (IOException | RuntimeException e) {
            Grasscutter.getLogger().error("Could not read the quest places in {}", file, e);
            return Map.of();
        }
    }
}
