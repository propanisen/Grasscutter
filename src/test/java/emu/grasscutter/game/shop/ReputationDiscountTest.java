package emu.grasscutter.game.shop;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.excels.ShopExcelData;
import org.junit.jupiter.api.Test;

class ReputationDiscountTest {
    private static ShopExcelData shop(String rest) {
        return new Gson()
                .fromJson("{\"cityId\":1,\"scoinDiscountRate\":90" + rest + "}", ShopExcelData.class);
    }

    private static boolean reached(ShopExcelData shop, int level, int tribes, int quest) {
        return ReputationDiscount.isReached(shop, c -> level, c -> tribes, id -> id == quest);
    }

    @Test
    void aCityNeedsItsLevel() {
        var shop = shop(",\"cityDiscountLevel\":4");
        assertFalse(reached(shop, 3, 9, 0));
        assertTrue(reached(shop, 4, 0, 0));
        assertEquals(540, ReputationDiscount.reduced(shop, 600));
    }

    @Test
    void natlanNeedsTribesAndTheLastRegionsAQuest() {
        assertFalse(reached(shop(",\"PCPEDGBOIFJ\":2"), 9, 1, 0));
        assertTrue(reached(shop(",\"PCPEDGBOIFJ\":2"), 0, 2, 0));
        assertFalse(reached(shop(",\"IHEPEBGALJM\":601108"), 9, 9, 1));
        assertTrue(reached(shop(",\"IHEPEBGALJM\":601108"), 0, 0, 601108));
        assertFalse(reached(shop(""), 9, 9, 0));
    }
}
