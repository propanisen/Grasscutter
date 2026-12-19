package emu.grasscutter.data;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.binout.MainQuestData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.enums.LogicType;
import emu.grasscutter.game.quest.enums.QuestCond;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Snezhnaya Act V (7030) as the 7.3 data has it: every step waits for quest 0. */
final class PlaceholderOrderChainTest {
    private static final Gson GSON = new Gson();
    private static final int[] IDS = {990001, 990016, 990002, 990003, 990011, 990017};

    private static QuestData step(int id, int order, String finishCond) {
        var data =
                GSON.fromJson(
                        """
                        {"subId":%d,"mainId":9900,"order":%d,
                         "acceptCond":[{"type":"QUEST_COND_STATE_EQUAL","param":[0,3]}],
                         "finishCond":%s,"failCond":[]}
                        """
                                .formatted(id, order, finishCond),
                        QuestData.class);
        GameData.getQuestDataMap().put(id, data);
        return data;
    }

    private static int[] waitsFor(int id) {
        return GameData.getQuestDataMap().get(id).getAcceptCond().stream()
                .peek(c -> assertEquals(QuestCond.QUEST_COND_STATE_EQUAL, c.getType()))
                .mapToInt(c -> c.getParam()[0] * 10 + c.getParam()[1])
                .toArray();
    }

    @AfterEach
    void cleanUp() {
        for (int id : IDS) GameData.getQuestDataMap().remove(id);
    }

    @Test
    void stepsWaitForTheOrderBeforeAndWatchersAreNotWaitedFor() {
        step(990001, 1, "[{\"type\":\"QUEST_CONTENT_FINISH_PLOT\",\"param\":[990001,0]}]");
        step(990016, 2, "[{\"type\":\"QUEST_CONTENT_QUEST_STATE_EQUAL\",\"param\":[990002,3]}]");
        step(990002, 3, "[{\"type\":\"QUEST_CONTENT_COMPLETE_TALK\",\"param\":[990002,0]}]");
        step(990003, 4, "[{\"type\":\"QUEST_CONTENT_COMPLETE_TALK\",\"param\":[990003,0]}]");
        step(990011, 5, "[{\"type\":\"QUEST_CONTENT_COMPLETE_TALK\",\"param\":[990011,0]}]");
        step(990017, 5, "[{\"type\":\"QUEST_CONTENT_QUEST_STATE_EQUAL\",\"param\":[7713441,3]}]");
        var main = new MainQuestData();
        var subs = new MainQuestData.SubQuestData[IDS.length];
        for (int i = 0; i < IDS.length; i++) {
            subs[i] = new MainQuestData.SubQuestData();
            subs[i].setSubId(IDS[i]);
        }
        setSubQuests(main, subs);

        assertEquals(5, PlaceholderOrderChain.apply(main));

        // The first step keeps its placeholder: the server starts it with the quest.
        assertArrayEquals(new int[] {3}, waitsFor(990001));
        assertArrayEquals(new int[] {9900013}, waitsFor(990016));
        // 990016 watches 990002, so 990002 does not wait for it.
        assertArrayEquals(new int[] {9900013}, waitsFor(990002));
        assertArrayEquals(new int[] {9900023}, waitsFor(990003));
        assertArrayEquals(new int[] {9900033}, waitsFor(990011));
        assertArrayEquals(new int[] {9900033}, waitsFor(990017));
        assertEquals(LogicType.LOGIC_NONE, GameData.getQuestDataMap().get(990011).getAcceptCondComb());
    }

    @Test
    void questsWithARealConditionAreLeftAlone() {
        step(990001, 1, "[{\"type\":\"QUEST_CONTENT_FINISH_PLOT\",\"param\":[990001,0]}]");
        var second =
                GSON.fromJson(
                        """
                        {"subId":990002,"mainId":9900,"order":2,
                         "acceptCond":[{"type":"QUEST_COND_STATE_EQUAL","param":[990001,3]}],
                         "finishCond":[],"failCond":[]}
                        """,
                        QuestData.class);
        GameData.getQuestDataMap().put(990002, second);
        var main = new MainQuestData();
        var a = new MainQuestData.SubQuestData();
        a.setSubId(990001);
        var b = new MainQuestData.SubQuestData();
        b.setSubId(990002);
        setSubQuests(main, new MainQuestData.SubQuestData[] {a, b});

        assertEquals(0, PlaceholderOrderChain.apply(main));
        assertEquals(List.of(990001), second.getAcceptCond().stream().map(c -> c.getParam()[0]).toList());
    }

    private static void setSubQuests(MainQuestData main, MainQuestData.SubQuestData[] subs) {
        try {
            var field = MainQuestData.class.getDeclaredField("subQuests");
            field.setAccessible(true);
            field.set(main, subs);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
