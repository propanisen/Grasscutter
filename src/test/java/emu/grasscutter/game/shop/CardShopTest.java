package emu.grasscutter.game.shop;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.excels.ShopGoodsData;
import org.junit.jupiter.api.Test;

final class CardShopTest {
    private static int condition(String list) {
        var goods =
                new Gson().fromJson("{\"preconditionParamList\": " + list + "}", ShopGoodsData.class);
        goods.onLoad();
        return new ShopInfo(goods).getPrecondition();
    }

    @Test
    void theConditionOfGoodsIsRead() {
        assertEquals(5, condition("[\"5\", \"\"]"));
        assertEquals(7302514, condition("[\"7302514\", \"\"]"));
        assertEquals(0, condition("[\"\", \"\"]"));
        assertEquals(0, condition("[]"));
        assertEquals(0, condition("null"));
        assertEquals(0, condition("[\"1200311,1200314\", \"\"]"));
    }

    @Test
    void onlyTheFourCardShopsAreCardShops() {
        assertTrue(ShopSystem.isCardShop(2000));
        assertTrue(ShopSystem.isCardShop(2003));
        assertFalse(ShopSystem.isCardShop(1999));
        assertFalse(ShopSystem.isCardShop(2100));
    }
}
