package emu.grasscutter.game.props.ItemUseAction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import emu.grasscutter.data.common.ItemUseData;
import emu.grasscutter.utils.JsonUtils;
import org.junit.jupiter.api.Test;

/** Item 2035, the ball a Kresnik crystal leaves: ITEM_USE_ADD_SNEZHNAYA_ENERGY with "100". */
class ItemUseAddSnezhnayaEnergyTest {
    @Test
    void theItemDataGivesTheWarmthOfOneBall() {
        var action =
                ItemUseAction.fromItemUseData(
                        JsonUtils.decode(
                                "{\"useOp\": \"ITEM_USE_ADD_SNEZHNAYA_ENERGY\","
                                        + " \"useParam\": [\"100\", \"\", \"\", \"\", \"\"]}",
                                ItemUseData.class));
        assertEquals(100, assertInstanceOf(ItemUseAddSnezhnayaEnergy.class, action).getI());
    }

    @Test
    void withoutAPlayerNothingIsUsed() {
        assertFalse(
                new ItemUseAddSnezhnayaEnergy(new String[] {"100"})
                        .useItem(new UseItemParams(null, null)));
    }
}
