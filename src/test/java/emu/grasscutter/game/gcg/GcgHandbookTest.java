package emu.grasscutter.game.gcg;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.gcg.*;
import java.util.List;
import org.junit.jupiter.api.*;

/** What the tasks in the handbook of the card game count. */
final class GcgHandbookTest {
    private static final Gson GSON = new Gson();

    @BeforeAll
    static void data() {
        GameData.getGcgCharDataMap().put(991101, GSON.fromJson("{\"id\": 991101}", GcgCharData.class));
        GameData.getGcgBossLevelDataMap()
                .put(
                        9901,
                        GSON.fromJson(
                                "{\"id\": 9901, \"normalLevelId\": 990701, \"hardLevelId\": 990702}",
                                GcgBossLevelData.class));
    }

    @AfterAll
    static void clean() {
        GameData.getGcgCharDataMap().remove(991101);
        GameData.getGcgBossLevelDataMap().remove(9901);
    }

    @Test
    void cards() {
        var record = new GcgRecord();
        record.cards.put(991101, 1);
        record.cards.put(993001, 2);
        assertEquals(3, GcgHandbook.progress(record, "TRIGGER_GCG_OBTAIN_CARD", 0));
        assertEquals(1, GcgHandbook.progress(record, "TRIGGER_GCG_OBTAIN_CHARACTER_CARD", 0));
        assertEquals(0, GcgHandbook.progress(record, "TRIGGER_GCG_VALID_DECK_NUM", 2));
    }

    @Test
    void aCatCountsOnceHoweverManyGoalsAreReached() {
        var record = new GcgRecord();
        record.goals.addAll(List.of(GcgRecord.goal(990701, 1), GcgRecord.goal(990701, 2)));
        assertEquals(1, GcgHandbook.progress(record, "TRIGGER_GCG_FINISH_NORMAL_BOSS_CHALLENGE", 0));
        assertEquals(0, GcgHandbook.progress(record, "TRIGGER_GCG_FINISH_HARD_BOSS_CHALLENGE", 0));
    }

    @Test
    void aProficiencyRewardComesOnceAndOnlyWhenReached() {
        GameData.getGcgProficiencyRewardDataMap()
                .put(
                        991101,
                        GSON.fromJson(
                                "{\"cardId\": 991101, \"proficiencyRewardList\": ["
                                        + "{\"rewardId\": 71, \"proficiency\": 10},"
                                        + "{\"rewardId\": 72, \"proficiency\": 30}, {}]}",
                                GcgProficiencyRewardData.class));
        var record = new GcgRecord();
        assertEquals(0, GcgCollection.proficiencyReward(record, 991101, 1));
        record.proficiency.put(991101, 10);
        assertEquals(71, GcgCollection.proficiencyReward(record, 991101, 1));
        assertEquals(0, GcgCollection.proficiencyReward(record, 991101, 2));
        assertEquals(0, GcgCollection.proficiencyReward(record, 991101, 0));
        assertEquals(0, GcgCollection.proficiencyReward(record, 991101, 3));
        record.proficiencyTaken.add(9911011);
        assertEquals(0, GcgCollection.proficiencyReward(record, 991101, 1));
        GameData.getGcgProficiencyRewardDataMap().remove(991101);
    }

    @Test
    void aCodeToShareHasTheLengthOfADeck() {
        assertTrue(
                GcgCollection.isCode(
                        "AGAQuAMLAIBQwj0MAyDQyz8MA7Dw30ENBPAQ8X4PBxDg948PCHDw+KUPCoFQDqYQCuAA"));
        assertFalse(GcgCollection.isCode("AGAQ"));
        assertFalse(GcgCollection.isCode("not a code"));
    }

    @Test
    void proficiencyAndGuestsStayInACopy() {
        var record = new GcgRecord();
        record.proficiency.put(991101, 10);
        record.proficiency.put(991102, 9);
        record.guestsBeaten = 2;
        record.coins = 700;
        var copy = record.copy();
        assertEquals(700, copy.coins);
        assertEquals(2, GcgHandbook.progress(copy, "TRIGGER_GCG_FINISH_WEEK_CHALLENGE", 0));
        assertEquals(1, GcgHandbook.progress(copy, "TRIGGER_GCG_FULL_PROFICIENCY_CHARACTER_NUM", 10));
    }
}
