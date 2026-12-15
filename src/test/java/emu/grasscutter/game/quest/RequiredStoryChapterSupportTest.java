package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.binout.MainQuestData;
import emu.grasscutter.data.excels.ChapterData;
import emu.grasscutter.data.excels.PersonalLineData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.utils.JsonUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Inazuma Act II waits for the end of two free Story Quest chapters whose first quest waits for
 * "quest 0"; the story stopped after Act I because nothing started them.
 */
@ExtendWith(ServerResourceFixture.class)
class RequiredStoryChapterSupportTest {
    // A Story Quest chapter in two main quests: FIRST suggests SECOND, SECOND holds the end quest.
    private static final int FIRST = 99120;
    private static final int SECOND = 99121;
    private static final int FIRST_STEP = 9912001;
    private static final int END = 9912101;
    private static final int CHAPTER = 99020;
    // The Archon Quest step that waits for the chapter to end.
    private static final int WAITER = 9920001;

    private final List<Runnable> cleanup = new ArrayList<>();

    @AfterEach
    void restoreData() {
        cleanup.forEach(Runnable::run);
    }

    @Test
    void stepWaitingForAFreeChapterStartsTheChaptersFirstMainQuest() {
        chapter("[0, 3]");

        assertEquals(FIRST, RequiredStoryChapterSupport.chapterHead(END));
        assertEquals(List.of(FIRST), RequiredStoryChapterSupport.chapterHeadsFor(waiter()));
    }

    @Test
    void chapterThatStartsOnItsOwnIsLeftAlone() {
        chapter("[1000, 3]"); // A real prerequisite: the chapter starts by itself.

        assertEquals(0, RequiredStoryChapterSupport.chapterHead(END));
        assertTrue(RequiredStoryChapterSupport.chapterHeadsFor(waiter()).isEmpty());
    }

    @Test
    void chapterUnlockedWithAStoryKeyIsLeftToThePlayer() {
        chapter("[0, 3]");
        put(
                GameData.getPersonalLineDataMap(),
                99,
                JsonUtils.decode(
                        "{\"id\":99,\"chapterId\":%d}".formatted(CHAPTER), PersonalLineData.class));

        assertEquals(0, RequiredStoryChapterSupport.chapterHead(END));
    }

    @Test
    void waitingForAnArchonQuestStepStartsNothing() {
        chapter("[0, 3]");
        // The waited-for quest does not end a Story Quest chapter.
        var data =
                JsonUtils.decode(
                        """
                        {"subId":%d,"mainId":99200,"order":1,"acceptCond":[],"failCond":[],
                         "finishCond":[{"type":"QUEST_CONTENT_QUEST_STATE_EQUAL","param":[%d,3]}]}
                        """
                                .formatted(WAITER, FIRST_STEP),
                        QuestData.class);

        assertTrue(RequiredStoryChapterSupport.chapterHeadsFor(data).isEmpty());
    }

    /** Builds the chapter; the first quest's start condition is "quest X is finished". */
    private void chapter(String firstStepCondition) {
        put(
                GameData.getMainQuestDataMap(),
                FIRST,
                main(FIRST, FIRST_STEP, "[%d]".formatted(SECOND)));
        put(GameData.getMainQuestDataMap(), SECOND, main(SECOND, END, "null"));
        put(
                GameData.getQuestDataMap(),
                FIRST_STEP,
                JsonUtils.decode(
                        """
                        {"subId":%d,"mainId":%d,"order":1,"finishCond":[],"failCond":[],
                         "acceptCond":[{"type":"QUEST_COND_STATE_EQUAL","param":%s}]}
                        """
                                .formatted(FIRST_STEP, FIRST, firstStepCondition),
                        QuestData.class));
        put(
                GameData.getQuestDataMap(),
                END,
                JsonUtils.decode(
                        """
                        {"subId":%d,"mainId":%d,"order":1,"acceptCond":[],"finishCond":[],
                         "failCond":[]}
                        """
                                .formatted(END, SECOND),
                        QuestData.class));
        put(
                ChapterData.getEndQuestChapterMap(),
                END,
                JsonUtils.decode(
                        "{\"id\":%d,\"beginQuestId\":%d,\"endQuestId\":%d,\"needPlayerLevel\":30}"
                                .formatted(CHAPTER, FIRST_STEP, END),
                        ChapterData.class));
    }

    private static QuestData waiter() {
        return JsonUtils.decode(
                """
                {"subId":%d,"mainId":99200,"order":1,"acceptCond":[],"failCond":[],
                 "finishCond":[{"type":"QUEST_CONTENT_QUEST_STATE_EQUAL","param":[%d,3]}]}
                """
                        .formatted(WAITER, END),
                QuestData.class);
    }

    private static MainQuestData main(int id, int firstStep, String next) {
        return JsonUtils.decode(
                """
                {"id":%d,"type":"LQ","subQuests":[{"subId":%d,"order":1}],
                 "suggestTrackMainQuestList":%s}
                """
                        .formatted(id, firstStep, next),
                MainQuestData.class);
    }

    private <K, V> void put(Map<K, V> map, K key, V value) {
        var previous = map.put(key, value);
        cleanup.add(() -> {
            if (previous == null) map.remove(key);
            else map.put(key, previous);
        });
    }
}
