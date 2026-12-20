package emu.grasscutter.game.talk;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.excels.TalkConfigData;
import java.util.*;
import org.junit.jupiter.api.Test;

class FollowUpTalkNpcTest {
    private static TalkConfigData talk(int id, int npc, Integer... next) {
        var data = new TalkConfigData();
        data.setId(id);
        data.setNpcId(List.of(npc));
        data.setNextTalks(List.of(next));
        return data;
    }

    @Test
    void followUpTalkAcceptsTheNpcTheConversationStartedWith() {
        // Liyue Act I: seller 201301 (talk 101202) hands over to Zhongli 10232 (talk 101206).
        var talks = new HashMap<Integer, TalkConfigData>();
        talks.put(101202, talk(101202, 201301, 101206));
        talks.put(101206, talk(101206, 10232));
        talks.put(101203, talk(101203, 201601));

        var npcs = TalkManager.talkNpcs(101206, talks);
        assertTrue(npcs.contains(10232));
        assertTrue(npcs.contains(201301));
        assertFalse(npcs.contains(201601));
        assertEquals(Set.of(201301), TalkManager.talkNpcs(101202, talks));
    }

    @Test
    void longerChainsAndLoopsStayFinite() {
        var talks = new HashMap<Integer, TalkConfigData>();
        talks.put(1, talk(1, 11, 2));
        talks.put(2, talk(2, 12, 3));
        talks.put(3, talk(3, 13, 1));
        assertEquals(Set.of(11, 12, 13), TalkManager.talkNpcs(3, talks));
    }
}
