package emu.grasscutter.game.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.enums.QuestContent;
import org.junit.jupiter.api.Test;

class QuestDungeonChainEntryTest {
    private static QuestData.QuestContentCondition cond(QuestContent type, int... param) {
        var cond = new QuestData.QuestContentCondition();
        cond.setType(type);
        cond.setParam(param);
        return cond;
    }

    @Test
    void kabukimonoStepAllowsDungeon1171AtPoint16() {
        // 303113: QUEST_CONTENT_ENTER_DUNGEON [1171, 16], entered from inside dungeon 1170.
        var step = cond(QuestContent.QUEST_CONTENT_ENTER_DUNGEON, 1171, 16);
        assertTrue(DomainDungeonHelper.entersDungeon(step, 16, 1171));
        assertFalse(DomainDungeonHelper.entersDungeon(step, 17, 1171), "other point");
        assertFalse(DomainDungeonHelper.entersDungeon(step, 16, 1172), "other dungeon");
    }

    @Test
    void anyPointWhenTheStepNamesNone() {
        assertTrue(
                DomainDungeonHelper.entersDungeon(
                        cond(QuestContent.QUEST_CONTENT_ENTER_DUNGEON, 1171, 0), 5, 1171));
    }

    @Test
    void otherConditionsDoNotCount() {
        assertFalse(
                DomainDungeonHelper.entersDungeon(
                        cond(QuestContent.QUEST_CONTENT_FINISH_DUNGEON, 1171, 16), 16, 1171));
        assertFalse(DomainDungeonHelper.entersDungeon(null, 16, 1171));
        assertFalse(
                DomainDungeonHelper.entersDungeon(
                        cond(QuestContent.QUEST_CONTENT_ENTER_DUNGEON, 1171), 16, 1171));
    }
}
