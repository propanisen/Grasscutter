package emu.grasscutter.game.city;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.*;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.utils.JsonUtils;
import java.util.*;
import org.junit.jupiter.api.*;

final class BountiesTest {
    private static final String[] LEVELS = {
        "", "HUNTING_DIFFICULTY_MEDIUM", "HUNTING_DIFFICULTY_HARD"
    };

    @BeforeEach
    void addACity() {
        for (int region = 1; region <= 4; region++) {
            GameData.getHuntingRegionDataMap()
                    .put(region, JsonUtils.decode("{\"id\":" + region + ",\"destinationGroup\":[" + (900 + region)
                                    + "],\"clueGroup\":[801,802,803]}", HuntingRegionData.class));
            GameData.getHuntingGroupInfoDataMap()
                    .put(900 + region, JsonUtils.decode("{\"groupId\":" + (900 + region)
                                    + ",\"pointType\":\"HUNTING_CLUE_FINAL\",\"posType\":\"HUNTING_POS_GROUND\"}", HuntingGroupInfoData.class));
            for (int level = 0; level < 3; level++) {
                int id = region * 10 + level;
                GameData.getHuntingRefreshDataMap()
                        .put(id, JsonUtils.decode("{\"id\":" + id + ",\"cityId\":77,\"regionId\":" + region
                                        + ",\"difficulty\":\"" + LEVELS[level] + "\"}", HuntingRefreshData.class));
            }
        }
        for (int level = 0; level < 3; level++)
            GameData.getHuntingMonsterDataMap()
                    .put(7000 + level, JsonUtils.decode("{\"configId\":" + (7000 + level)
                                    + ",\"cityList\":[77],\"difficulty\":\"" + LEVELS[level] + "\"}", HuntingMonsterData.class));
        GameData.getHuntingGroupInfoDataMap()
                .put(801, JsonUtils.decode("{\"groupId\":801,\"pointType\":\"HUNTING_CLUE_GATHER\"}", HuntingGroupInfoData.class));
        for (int id : List.of(802, 803))
            GameData.getHuntingGroupInfoDataMap()
                    .put(id, JsonUtils.decode("{\"groupId\":" + id + "}", HuntingGroupInfoData.class));
    }

    @AfterEach
    void clear() {
        GameData.getHuntingRegionDataMap().clear();
        GameData.getHuntingGroupInfoDataMap().clear();
        GameData.getHuntingRefreshDataMap().clear();
        GameData.getHuntingMonsterDataMap().clear();
    }

    @Test
    void aCityOffersEachDifficultyInAnotherRegion() {
        for (int seed = 0; seed < 50; seed++) {
            var offers = Bounties.draw(77, new Random(seed));
            assertEquals(3, offers.size());
            var refresh = GameData.getHuntingRefreshDataMap();
            assertEquals(3, offers.stream().map(o -> refresh.get(o.getRefreshId()).getRegionId()).distinct().count());
            assertEquals(3, offers.stream().map(BountyData.Offer::getMonsterConfigId).distinct().count());
        }
        assertTrue(Bounties.draw(78, new Random(1)).isEmpty());
    }

    @Test
    void anEnemyThatNeedsWaterGetsNoPlaceOnLand() {
        GameData.getHuntingMonsterDataMap()
                .put(7000, JsonUtils.decode("{\"configId\":7000,\"cityList\":[77],\"createPosType\":\"HUNTING_POS_SHOAL_WATER\"}", HuntingMonsterData.class));
        assertTrue(Bounties.monstersOf(GameData.getHuntingRefreshDataMap().get(10)).isEmpty());
    }

    @Test
    void cluesHiddenInPlantsAreLeftOut() {
        var region = GameData.getHuntingRegionDataMap().get(1);
        assertEquals(Set.of(802, 803), new HashSet<>(Bounties.clues(region, 3, new Random(1))));
        assertTrue(Bounties.clues(region, 0, new Random(1)).isEmpty());
    }

    @Test
    void theHuntBeginsInsideTheCircleAtAnyHeight() {
        var region = JsonUtils.decode("{\"id\":9,\"centerPosList\":[100,50,-200],\"centerRadius\":120}", HuntingRegionData.class);
        assertTrue(region.contains(new Position(219, 400, -200)));
        assertFalse(region.contains(new Position(221, 50, -200)));
        assertFalse(region.contains(new Position(190, 50, -110)));
        assertFalse(GameData.getHuntingRegionDataMap().get(1).contains(new Position(0, 0, 0)));
    }

    @Test
    void aPaidBountyMakesRoomForAnotherOfItsDifficulty() {
        var refresh = GameData.getHuntingRefreshDataMap();
        for (int seed = 0; seed < 50; seed++) {
            var offers = Bounties.draw(77, new Random(seed));
            int others = offers.get(0).getRefreshId() + offers.get(2).getRefreshId();
            int old = offers.get(1).getRefreshId();
            offers.get(1).setFinished(true);
            offers.get(1).setPaid(true);
            Bounties.replacePaid(offers, new Random(seed));
            assertEquals(others, offers.get(0).getRefreshId() + offers.get(2).getRefreshId());
            assertNotEquals(old, offers.get(1).getRefreshId());
            assertFalse(offers.get(1).isFinished() || offers.get(1).isPaid());
            assertEquals("HUNTING_DIFFICULTY_MEDIUM", refresh.get(offers.get(1).getRefreshId()).getDifficulty());
            assertEquals(3, offers.stream().map(o -> refresh.get(o.getRefreshId()).getRegionId()).distinct().count());
        }
    }
}
