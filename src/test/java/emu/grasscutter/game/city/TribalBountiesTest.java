package emu.grasscutter.game.city;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.*;
import emu.grasscutter.game.world.Position;
import java.util.*;
import org.junit.jupiter.api.*;

class TribalBountiesTest {
    private static final int CITY = 96;

    @BeforeEach
    void places() {
        for (int id = 9001; id <= 9008; id++) {
            var region =
                    new Gson()
                            .fromJson(
                                    ("{\"id\":%d,\"cityId\":96,\"KEDLFALCFIJ\":100,\"KJDBLGILFJJ\":[%d],"
                                                    + "\"centerPosList\":[10,0,20],\"groupId\":%d}")
                                            .formatted(id, id + 100, id + 200),
                                    HuntingV2RegionData.class);
            GameData.getHuntingV2RegionDataMap().put(id, region);
        }
        for (String row :
                new String[] {
                    "{\"id\":9501,\"JPEMAICLDED\":9101,\"limitTime\":600}",
                    "{\"id\":9502,\"JPEMAICLDED\":9101,\"difficulty\":\"HUNTING_DIFFICULTY_MEDIUM\"}"
                }) {
            var enemy = new Gson().fromJson(row, HuntingV2MonsterData.class);
            GameData.getHuntingV2MonsterDataMap().put(enemy.getId(), enemy);
        }
    }

    @AfterEach
    void cleanUp() {
        for (int id = 9001; id <= 9008; id++) GameData.getHuntingV2RegionDataMap().remove(id);
        GameData.getHuntingV2MonsterDataMap().remove(9501);
        GameData.getHuntingV2MonsterDataMap().remove(9502);
    }

    @Test
    void aWeekOffersDifferentPlaces() {
        var offers = TribalBounties.draw(CITY, new Random(1));
        assertEquals(3, offers.size());
        assertEquals(3, offers.stream().map(BountyData.TribalOffer::getRegion).distinct().count());
        for (var offer : offers) assertEquals(offer.getRegion() + 100, offer.getBundle());
    }

    @Test
    void theDifficultyPicksTheEnemy() {
        assertEquals(9501, TribalBounties.enemy(9101, 0).getId());
        assertEquals(9502, TribalBounties.enemy(9101, 1).getId());
        assertNull(TribalBounties.enemy(9101, 2));
        assertNull(TribalBounties.enemy(9101, 3));
    }

    @Test
    void theEnemiesOfAPlaceWaitForTheHunt() {
        assertTrue(TribalBounties.keepsEnemiesAway(9201));
        assertFalse(TribalBounties.keepsEnemiesAway(9101));
        var region = GameData.getHuntingV2RegionDataMap().get(9001);
        assertFalse(TribalBounties.isOutside(region, new Position(10, 500, 119)));
        assertTrue(TribalBounties.isOutside(region, new Position(10, 0, 121)));
    }

    @Test
    void theBoardStandsOnlyWhileThePlaceIsAccepted() {
        var data = new BountyData();
        assertFalse(TribalBounties.isAccepted(null, 9001));
        var offer = new BountyData.TribalOffer(9001, 9101, 0, false);
        data.setTribalOffers(new java.util.ArrayList<>(java.util.List.of(offer)));
        assertFalse(TribalBounties.isAccepted(data, 9001));
        offer.setTribe(1);
        assertTrue(TribalBounties.isAccepted(data, 9001));
        assertFalse(TribalBounties.isAccepted(data, 9002));
        offer.setFinished(true);
        assertFalse(TribalBounties.isAccepted(data, 9001));
    }

    @Test
    void anEnemyTheScriptsDoNotKnowAppearsNextToTheBoard() {
        var region = GameData.getHuntingV2RegionDataMap().get(9001);
        float x = region.getCenterPosList().get(0), z = region.getCenterPosList().get(2);
        var pos = TribalBounties.besideTheBoard(region, new Position(x + 2, 5, z));
        assertEquals(x + 8, pos.getX(), 0.01);
        assertEquals(z, pos.getZ(), 0.01);
        assertEquals(5.5, pos.getY(), 0.01);
        assertEquals(6, Math.abs(TribalBounties.besideTheBoard(region, new Position(x, 5, z)).getX() - x), 0.01);
    }

    @Test
    void aPlaceLoadsWhenThePlayerIsNear() {
        var region = GameData.getHuntingV2RegionDataMap().get(9001);
        float x = region.getCenterPosList().get(0), z = region.getCenterPosList().get(2);
        assertTrue(TribalBounties.isNear(region, new Position(x + 100, 900, z + 100)));
        assertFalse(TribalBounties.isNear(region, new Position(x + 151, 0, z)));
    }
}
