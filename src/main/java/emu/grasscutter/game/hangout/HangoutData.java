package emu.grasscutter.game.hangout;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.CoopPointData;
import emu.grasscutter.utils.FileUtils;
import emu.grasscutter.utils.JsonUtils;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Fixed data of the Hangout Events that the resource tables do not say directly: which quests
 * belong to a chapter, which point a quest step opens, and which save point is which ending. The
 * last comes from {@code /quests/hangouts.json} (made by {@code tools/hangout-derive.py}).
 */
public final class HangoutData {
    static final String RESOURCE = "/quests/hangouts.json";
    static final int DEFAULT_CONFIDENCE = 5;

    private static volatile HangoutData instance;

    private final Map<Integer, Flow> flows = new HashMap<>();
    private final Map<Integer, Integer> chapterByQuest = new HashMap<>();
    private final Map<Integer, List<Integer>> questsByChapter = new HashMap<>();
    private final Map<Integer, CoopPointData> pointByStep = new HashMap<>();
    private final Map<Integer, List<CoopPointData>> pointsByChapter = new TreeMap<>();

    /** One chapter in {@code hangouts.json}. */
    static final class Flow {
        int chapterId;
        int confidence = DEFAULT_CONFIDENCE;

        /** Save point -> the ending point it reaches. */
        Map<Integer, Integer> endings = Map.of();

        List<Integer> failures = List.of();
    }

    private HangoutData() {
        for (var flow : read()) flows.put(flow.chapterId, flow);
        for (var main : GameData.getMainQuestDataMap().values()) {
            if (!GameData.getCoopChapterDataMap().containsKey(main.getSeries())) continue;
            chapterByQuest.put(main.getId(), main.getSeries());
            questsByChapter
                    .computeIfAbsent(main.getSeries(), k -> new ArrayList<>())
                    .add(main.getId());
        }
        for (var point : GameData.getCoopPointDataMap().values()) {
            pointsByChapter
                    .computeIfAbsent(point.getChapterId(), k -> new ArrayList<>())
                    .add(point);
            if (point.getAcceptQuest() > 0) pointByStep.put(point.getAcceptQuest(), point);
        }
        for (var points : pointsByChapter.values())
            points.sort(Comparator.comparingInt(CoopPointData::getId));
    }

    public static HangoutData get() {
        var data = instance;
        if (data == null) {
            synchronized (HangoutData.class) {
                data = instance;
                if (data == null) instance = data = new HangoutData();
            }
        }
        return data;
    }

    /** Forgets everything, so the next use reads the tables again. Called after a (re)load. */
    public static void reset() {
        instance = null;
    }

    private static List<Flow> read() {
        try {
            var raw = new String(FileUtils.readResource(RESOURCE), StandardCharsets.UTF_8);
            return JsonUtils.loadToList(new StringReader(raw), Flow.class);
        } catch (Exception e) {
            Grasscutter.getLogger().error("Could not read the Hangout Event endings", e);
            return List.of();
        }
    }

    /** The chapter a parent quest belongs to, or 0 when it is no Hangout Event. */
    public int chapterOfQuest(int mainQuestId) {
        return chapterByQuest.getOrDefault(mainQuestId, 0);
    }

    List<Integer> questsOf(int chapterId) {
        return questsByChapter.getOrDefault(chapterId, List.of());
    }

    List<CoopPointData> pointsOf(int chapterId) {
        return pointsByChapter.getOrDefault(chapterId, List.of());
    }

    /** The point that opens with this quest step, or null. */
    CoopPointData pointOpenedBy(int subQuestId) {
        return pointByStep.get(subQuestId);
    }

    int confidenceOf(int chapterId) {
        var flow = flows.get(chapterId);
        return flow == null ? DEFAULT_CONFIDENCE : flow.confidence;
    }

    /** The ending point this save point reaches, or 0 when it is no ending. */
    int endingOf(int chapterId, int savePoint) {
        var flow = flows.get(chapterId);
        return flow == null ? 0 : flow.endings.getOrDefault(savePoint, 0);
    }

    /** The save points that reach this ending point. */
    public List<Integer> savePointsOfEnding(int chapterId, int endingPoint) {
        var flow = flows.get(chapterId);
        if (flow == null) return List.of();
        return flow.endings.entrySet().stream()
                .filter(ending -> ending.getValue() == endingPoint)
                .map(Map.Entry::getKey)
                .toList();
    }

    static boolean isStart(CoopPointData point) {
        return "POINT_START".equals(point.getType());
    }

    static boolean isEnd(CoopPointData point) {
        return "POINT_END".equals(point.getType());
    }

    static boolean leadsTo(CoopPointData from, int to) {
        return from != null
                && from.getPostPointList() != null
                && Arrays.stream(from.getPostPointList()).anyMatch(next -> next == to);
    }
}
