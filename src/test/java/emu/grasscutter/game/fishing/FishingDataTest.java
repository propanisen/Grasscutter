package emu.grasscutter.game.fishing;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.excels.fishing.FishBaitData;
import emu.grasscutter.data.excels.fishing.FishStockData;
import emu.grasscutter.data.excels.quest.QuestData.QuestContentCondition;
import emu.grasscutter.game.quest.content.ContentFishingSucc;
import emu.grasscutter.utils.JsonUtils;
import org.junit.jupiter.api.Test;

final class FishingDataTest {
    private static final String FRUIT_PASTE =
            "{\"id\":111023,\"featureList\":[{\"weight\":1,\"bonusRange\":1,\"featureTag\":9201},"
                    + "{\"bonusRange\":1,\"featureTag\":9200},{},{}]}";

    @Test
    void baitOnlyDrawsTheFishItIsMadeFor() {
        var bait = JsonUtils.decode(FRUIT_PASTE, FishBaitData.class);
        assertTrue(bait.attracts(new int[] {9001, 9004, 9200, 9201, 9301, 0}));
        // Every fish has 9200, and every bait names it without a weight.
        assertFalse(bait.attracts(new int[] {9001, 9004, 9200, 9202, 9302, 0}));
    }

    @Test
    void someFishOnlyComeAtNight() {
        var night =
                JsonUtils.decode("{\"id\":1,\"type\":\"FISH_STOCK_TYPE_NIGHT\"}", FishStockData.class);
        var any = JsonUtils.decode("{\"id\":2,\"type\":\"FISH_STOCK_TYPE_ANY\"}", FishStockData.class);
        assertTrue(night.isActive(true));
        assertFalse(night.isActive(false));
        assertTrue(any.isActive(true) && any.isActive(false));
    }

    @Test
    void aCaughtFishIsBackAfterThreeDays() {
        var record = new FishPoolRecord();
        record.add(1_000_000);
        record.add(1_100_000);
        assertEquals(2, record.missing(1_100_000));
        assertEquals(1, record.missing(1_000_000 + 72 * 3600));
        assertEquals(0, record.missing(1_100_000 + 72 * 3600));
    }

    @Test
    void questsAskForAnyOrAnOrnamentalFishAndMaybeASpot() {
        assertTrue(catches("[1,0]", 1, 101));
        assertTrue(catches("[1,0]", 2, 101));
        assertFalse(catches("[2,0]", 1, 101));
        assertTrue(catches("[2,0]", 2, 102));
        assertTrue(catches("[0,5001]", 1, 5001));
        assertFalse(catches("[0,5001]", 1, 101));
    }

    private static boolean catches(String wanted, int kind, int pool) {
        var condition =
                JsonUtils.decode("{\"param\":" + wanted + "}", QuestContentCondition.class);
        return new ContentFishingSucc().execute(null, condition, "", kind, pool);
    }
}
