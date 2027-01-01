package emu.grasscutter.game.city;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.TribalReputationLevelData;
import org.junit.jupiter.api.*;

class TribalReputationManagerTest {
    private static final int TRIBE = 902;

    @BeforeEach
    void twoLevels() {
        for (String row :
                new String[] {
                    "{\"level\":902,\"id\":9006,\"nextLevelExp\":500}",
                    "{\"level\":902,\"id\":9007,\"rewardId\":2060021}"
                }) {
            var data = new Gson().fromJson(row, TribalReputationLevelData.class);
            GameData.getTribalReputationLevelDataMap().put(data.getId(), data);
        }
    }

    @AfterEach
    void cleanUp() {
        GameData.getTribalReputationLevelDataMap().remove(9006);
        GameData.getTribalReputationLevelDataMap().remove(9007);
    }

    @Test
    void theLevelsOfATribeCountFromItsFirstRow() {
        assertEquals(500, TribalReputationManager.level(TRIBE, 0).getNextLevelExp());
        assertEquals(2060021, TribalReputationManager.level(TRIBE, 1).getRewardId());
        assertNull(TribalReputationManager.level(TRIBE, -1));
        assertNull(TribalReputationManager.level(TRIBE, 2));
    }

    @Test
    void olderSavesMoveDownOneLevelOnce() {
        var data = new CityReputationData();
        data.setLevel(3);
        data.setExp(40);
        data.getTakenLevels().addAll(java.util.List.of(1, 2, 3));
        TribalReputationManager.countFromZero(data);
        TribalReputationManager.countFromZero(data);
        assertEquals(2, data.getLevel());
        assertEquals(40, data.getExp());
        assertEquals(java.util.Set.of(1, 2), data.getTakenLevels());
        assertEquals(0, TribalReputationManager.countFromZero(new CityReputationData()).getLevel());
    }

    @Test
    void theGoodsOfAWeekBelongToNoTribeYet() {
        var rows = GameData.getReputationDonationDataMap();
        for (int id = 90001; id <= 90009; id++)
            rows.put(
                    id,
                    new Gson()
                            .fromJson(
                                    "{\"donationId\":" + id + ",\"cityId\":6}",
                                    emu.grasscutter.data.excels.ReputationDonationData.class));
        try {
            var week = TribalReputationManager.draw(new java.util.Random(1));
            assertEquals(CityReputationManager.WEEKLY_REQUESTS, week.size());
            assertTrue(week.values().stream().allMatch(tribe -> tribe == 0));
            var data = new TribalDonationData();
            data.setDeliveries(week);
            assertEquals(0, data.finished());
            week.replace(week.keySet().iterator().next(), TRIBE);
            assertEquals(1, data.finished());
        } finally {
            for (int id = 90001; id <= 90009; id++) rows.remove(id);
        }
    }
}
