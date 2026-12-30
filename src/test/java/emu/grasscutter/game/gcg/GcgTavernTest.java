package emu.grasscutter.game.gcg;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.gcg.*;
import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.*;

/** Who comes to the tavern in a week, what they bring and which duels are open. */
final class GcgTavernTest {
    private static final Gson GSON = new Gson();
    private static final LocalDateTime MONDAY = LocalDateTime.of(2026, 12, 28, 12, 0);

    @BeforeAll
    static void data() {
        for (int id = 1; id <= 10; id++) {
            GameData.getGcgWeekLevelDataMap()
                    .put(
                            id,
                            GSON.fromJson(
                                    """
                                    {"id": %d, "npcId": %d, "openGcgLevel": %d, "levelCondList": [
                                      {"levelId": %d1, "gcgLevel": 1}, {"levelId": %d2, "gcgLevel": 3}]}
                                    """
                                            .formatted(id, 100 + id, id > 8 ? 3 : 0, id, id),
                                    GcgWeekLevelData.class));
        }
        GameData.getGcgWeekRewardDataMap()
                .put(
                        1,
                        GSON.fromJson(
                                """
                                {"gcgLevel": 1, "PPILLAAKFOA": [
                                  {"itemId": 107021, "NIEOALBMDMB": 600, "BKNLLENHINF": 2400}, {}]}
                                """,
                                GcgWeekRewardData.class));
        GameData.getGcgWeekRewardDataMap()
                .put(
                        10,
                        GSON.fromJson(
                                """
                                {"gcgLevel": 10, "PPILLAAKFOA": [
                                  {"itemId": 107021, "NIEOALBMDMB": 1500, "BKNLLENHINF": 6000}, {}]}
                                """,
                                GcgWeekRewardData.class));
        GameData.getGcgSceneDistributionDataMap()
                .put(
                        1,
                        GSON.fromJson(
                                """
                                {"id": 1, "ANAMDHGNCEJ": [101, 102], "PHMANODCJEL": [301, 303, 1, 3]}
                                """,
                                GcgSceneDistributionData.class));
        GameData.getGcgGameRewardDataMap()
                .put(
                        990504,
                        GSON.fromJson(
                                """
                                {"levelId": 990504, "condList": [
                                  {"type": "GCG_LEVEL", "paramList": [7, 0]},
                                  {"type": "FINISH_LEVEL_CHALLENGE", "paramList": [990501, 3]}]}
                                """,
                                GcgGameRewardData.class));
    }

    /** The board shows a character as locked when the game at the player's level is missing. */
    @Test
    void anInvitedCharacterIsOpenAtThePlayersLevel() {
        var diona =
                GSON.fromJson(
                        """
                        {"id": 7, "normalLevelId": 990501, "hardLevelId": 990504, "isNeedUnlock": true,
                         "normalLevelList": [{"gcgLevel": 1, "levelId": 990501},
                           {"gcgLevel": 3, "levelId": 990502}, {"gcgLevel": 5, "levelId": 990503}]}
                        """,
                        GcgCharacterLevelData.class);
        var rewards = GameData.getGcgGameRewardDataMap();
        for (int level : List.of(990501, 990502, 990503))
            rewards.put(level, GSON.fromJson("{\"levelId\": " + level + "}", GcgGameRewardData.class));
        try {
            var record = new GcgRecord();
            record.level = 3;
            assertEquals(List.of(), GcgTavern.levels(record, diona));
            record.invitable.add(7);
            assertEquals(List.of(990501, 990502), GcgTavern.levels(record, diona));
            assertTrue(GcgTavern.levels(record, diona).contains(diona.levelFor(record.level)));
        } finally {
            for (int level : List.of(990501, 990502, 990503)) rewards.remove(level);
        }
    }

    @AfterAll
    static void clean() {
        GameData.getGcgWeekLevelDataMap().clear();
        GameData.getGcgWeekRewardDataMap().clear();
        GameData.getGcgSceneDistributionDataMap().clear();
        GameData.getGcgGameRewardDataMap().remove(990504);
    }

    private static GcgRecord week(LocalDateTime now) {
        var record = new GcgRecord();
        assertTrue(GcgTavern.refresh(record, now, new SplittableRandom(1)));
        return record;
    }

    @Test
    void aNewPlayerMeetsOneMoreGuestEveryDay() {
        var record = week(MONDAY);
        assertEquals(4, record.guests.stream().map(guest -> guest.id).distinct().count());
        assertTrue(record.guests.stream().allMatch(guest -> guest.id <= 8), "level 3 is needed");
        for (int day = 0; day < 4; day++)
            assertEquals(day + 1, GcgTavern.seats(record, MONDAY.plusDays(day)).getWeekNpcListCount());
        assertEquals(4, GcgTavern.seats(record, MONDAY.plusDays(6)).getWeekNpcListCount());
        assertFalse(GcgTavern.refresh(record, MONDAY.plusDays(6), new SplittableRandom(2)));
    }

    @Test
    void fromLevelFourOnAllGuestsComeOnMonday() {
        var record = new GcgRecord();
        record.level = 4;
        GcgTavern.refresh(record, MONDAY, new SplittableRandom(1));
        assertEquals(4, GcgTavern.seats(record, MONDAY).getWeekNpcListCount());
    }

    @Test
    void theLevelAtTheResetDecidesAboutTheRewards() {
        var record = week(MONDAY);
        record.level = 10;
        assertEquals(1, record.weekLevel);
        assertEquals(Map.of(107021, 600), GcgTavern.rewards(record));
    }

    @Test
    void theWeekEndsOnMondayMorning() {
        var record = week(MONDAY);
        var before = record.guests.stream().map(guest -> guest.id).toList();
        record.weekRewards.put(107021, 600);
        var night = LocalDateTime.of(2027, 1, 4, 3, 59);
        assertFalse(GcgTavern.refresh(record, night, new SplittableRandom(2)));
        assertTrue(GcgTavern.refresh(record, night.plusMinutes(1), new SplittableRandom(2)));
        assertTrue(record.weekRewards.isEmpty());
        assertTrue(record.guests.stream().noneMatch(guest -> before.contains(guest.id)));
    }

    @Test
    void aGuestBringsNoMoreThanTheLimitOfTheWeek() {
        var record = new GcgRecord();
        assertEquals(Map.of(107021, 600), GcgTavern.rewards(record));
        record.weekRewards.put(107021, 2000);
        assertEquals(Map.of(107021, 400), GcgTavern.rewards(record));
        record.weekRewards.put(107021, 2400);
        assertTrue(GcgTavern.rewards(record).isEmpty());
    }

    @Test
    void theHardDuelNeedsTheLevelAndAllGoals() {
        var record = new GcgRecord();
        record.level = 7;
        assertFalse(GcgTavern.isOpen(record, 990504));
        for (int goal : new int[] {1, 3, 16}) record.goals.add(GcgRecord.goal(990501, goal));
        assertTrue(GcgTavern.isOpen(record, 990504));
        record.level = 6;
        assertFalse(GcgTavern.isOpen(record, 990504));
    }

    @Test
    void aBetterPlayerMeetsAStrongerGuest() {
        var guest = GameData.getGcgWeekLevelDataMap().get(5);
        assertEquals(51, guest.levelFor(2));
        assertEquals(52, guest.levelFor(3));
        assertEquals(52, guest.levelFor(10));
    }
}
