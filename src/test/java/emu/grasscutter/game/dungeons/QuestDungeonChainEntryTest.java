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

    @Test
    void aStepCanNameTheSceneOfTheDungeon() {
        // 7469602: Qiqi's story, dungeon 1019 in scene 47825.
        var dungeons = emu.grasscutter.data.GameData.getDungeonDataMap();
        var previous =
                dungeons.put(
                        1019,
                        new com.google.gson.Gson()
                                .fromJson(
                                        "{\"id\":1019,\"sceneId\":47825}",
                                        emu.grasscutter.data.excels.dungeon.DungeonData.class));
        try {
            var step = cond(QuestContent.QUEST_CONTENT_PRESENT_AT_SPECIFIC_SCENE, 47825, 0);
            assertTrue(DomainDungeonHelper.entersDungeon(step, 2108, 1019));
            var other = cond(QuestContent.QUEST_CONTENT_PRESENT_AT_SPECIFIC_SCENE, 47821, 0);
            assertFalse(DomainDungeonHelper.entersDungeon(other, 2108, 1019), "other scene");
        } finally {
            if (previous == null) dungeons.remove(1019);
            else dungeons.put(1019, previous);
        }
    }

    @Test
    void aStepSetInTheDungeonAllowsIt() {
        // 603620: a talk in scene 20341 (dungeon 1311), reached from inside dungeon 1314.
        var gson = new com.google.gson.Gson();
        var dungeons = emu.grasscutter.data.GameData.getDungeonDataMap();
        var previous =
                dungeons.put(
                        1311,
                        gson.fromJson(
                                "{\"id\":1311,\"sceneId\":20341}",
                                emu.grasscutter.data.excels.dungeon.DungeonData.class));
        try {
            var inside =
                    gson.fromJson(
                            "{\"subId\":603620,\"guide\":{\"guideScene\":20341}}", QuestData.class);
            var elsewhere =
                    gson.fromJson("{\"subId\":1,\"guide\":{\"guideScene\":3}}", QuestData.class);
            assertTrue(DomainDungeonHelper.isSetIn(inside, 1311));
            assertFalse(DomainDungeonHelper.isSetIn(elsewhere, 1311), "other scene");
            assertFalse(DomainDungeonHelper.isSetIn(new QuestData(), 1311), "no marker");
            assertFalse(DomainDungeonHelper.isSetIn(inside, 999999), "unknown dungeon");
        } finally {
            if (previous == null) dungeons.remove(1311);
            else dungeons.put(1311, previous);
        }
    }
}
