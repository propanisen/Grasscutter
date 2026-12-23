package emu.grasscutter.game.quest;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.TribalQuestChapterData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.proto.TribalChapterInfoOuterClass.TribalChapterInfo;
import emu.grasscutter.net.proto.TribalChapterStateOuterClass.TribalChapterState;
import emu.grasscutter.server.packet.send.PacketTribalChapterDataNotify;
import java.util.*;

/**
 * The Tribal Chronicles of Natlan: up to three acts per tribe, played one after the other. They
 * need no Story Key. An act opens at the Adventure Rank of its chapter, once Natlan's Archon Quest
 * has begun and the quests before it are finished. The data has no start condition for them, so the
 * server starts an act that is open.
 */
public final class TribalChronicles {
    /** The first Archon Quest chapter of Natlan. */
    private static final int NATLAN_CHAPTER = 1500;

    private TribalChronicles() {}

    /** Starts what is open and tells the client the state of every act. */
    public static void refresh(Player player) {
        if (GameData.getTribalQuestChapterDataMap().isEmpty()) return;
        if (QuestManager.isQuestingActive()) startOpen(player);
        player.sendPacket(new PacketTribalChapterDataNotify(player));
    }

    static void startOpen(Player player) {
        var quests = player.getQuestManager();
        for (var act : sorted()) {
            if (stateOf(player, act) != TribalChapterState.TribalChapterState_UNLOCK) continue;
            int main = firstMainQuest(act);
            if (main != 0 && !StoryQuestLines.started(quests, main)) quests.startMainQuest(main);
        }
    }

    public static List<TribalChapterInfo> infos(Player player) {
        return sorted().stream()
                .map(act ->
                        TribalChapterInfo.newBuilder()
                                .setTribalChapterId(act.getId())
                                .setState(stateOf(player, act))
                                .build())
                .toList();
    }

    public static TribalChapterState stateOf(Player player, TribalQuestChapterData act) {
        var quests = player.getQuestManager();
        if (finished(quests, act)) return TribalChapterState.TribalChapterState_FINISH;
        if (StoryQuestLines.started(quests, firstMainQuest(act)))
            return TribalChapterState.TribalChapterState_UNLOCK;

        var chapter = GameData.getChapterDataMap().get(act.getChapterId());
        boolean open =
                chapter != null
                        && player.getLevel() >= chapter.getNeedPlayerLevel()
                        && natlanReached(quests)
                        && (act.getPreMainQuestIds() == null
                                || act.getPreMainQuestIds().stream()
                                        .allMatch(id -> mainQuestFinished(quests, id)))
                        && GameData.getTribalQuestChapterDataMap().values().stream()
                                .filter(other ->
                                        other.getGroupId() == act.getGroupId()
                                                && other.getAct() < act.getAct())
                                .allMatch(other -> finished(quests, other));
        return open
                ? TribalChapterState.TribalChapterState_UNLOCK
                : TribalChapterState.TribalChapterState_LOCK;
    }

    /** Whether finishing this main quest can open or finish an act. */
    static boolean concerns(int mainQuestId) {
        var main = GameData.getMainQuestDataMap().get(mainQuestId);
        return GameData.getTribalQuestChapterDataMap().values().stream()
                .anyMatch(act ->
                        main != null && main.getChapterId() == act.getChapterId()
                                || act.getPreMainQuestIds() != null
                                        && act.getPreMainQuestIds().contains(mainQuestId));
    }

    private static boolean natlanReached(QuestManager quests) {
        var chapter = GameData.getChapterDataMap().get(NATLAN_CHAPTER);
        if (chapter == null) return true;
        var first = GameData.getQuestDataMap().get(chapter.getBeginQuestId());
        return first == null || StoryQuestLines.started(quests, first.getMainId());
    }

    private static boolean finished(QuestManager quests, TribalQuestChapterData act) {
        var chapter = GameData.getChapterDataMap().get(act.getChapterId());
        return chapter != null && StoryQuestLines.isDone(quests, chapter.getEndQuestId());
    }

    private static boolean mainQuestFinished(QuestManager quests, int mainQuestId) {
        var main = quests.getMainQuestById(mainQuestId);
        return main != null && main.isFinished();
    }

    static int firstMainQuest(TribalQuestChapterData act) {
        var step = GameData.getQuestDataMap().get(act.getGuideQuestId());
        return step == null ? 0 : step.getMainId();
    }

    private static List<TribalQuestChapterData> sorted() {
        return GameData.getTribalQuestChapterDataMap().values().stream()
                .sorted(Comparator.comparingInt(TribalQuestChapterData::getId))
                .toList();
    }
}
