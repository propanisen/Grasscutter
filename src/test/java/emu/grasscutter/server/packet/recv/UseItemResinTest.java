package emu.grasscutter.server.packet.recv;

import static emu.grasscutter.config.Configuration.GAME_OPTIONS;
import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.excels.ItemData;
import emu.grasscutter.utils.JsonUtils;
import org.junit.jupiter.api.Test;

final class UseItemResinTest {
    private static ItemData adds(int itemId) {
        var item =
                JsonUtils.decode(
                        "{\"id\":107009,\"itemType\":\"ITEM_MATERIAL\",\"itemUse\":[{\"useOp\":\"ITEM_USE_ADD_ITEM\",\"useParam\":[\""
                                + itemId
                                + "\",\"60\"]}]}",
                        ItemData.class);
        item.onLoad();
        return item;
    }

    @Test
    void resinIsOnlyUselessWhileItIsNeverSpent() {
        boolean before = GAME_OPTIONS.resinOptions.resinUsage;
        try {
            GAME_OPTIONS.resinOptions.resinUsage = false;
            assertTrue(HandlerUseItemReq.isUselessResin(adds(106)));
            assertFalse(HandlerUseItemReq.isUselessResin(adds(202)));
            GAME_OPTIONS.resinOptions.resinUsage = true;
            assertFalse(HandlerUseItemReq.isUselessResin(adds(106)));
        } finally {
            GAME_OPTIONS.resinOptions.resinUsage = before;
        }
    }
}
