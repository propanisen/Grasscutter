package emu.grasscutter.game.props.ItemUseAction;

import emu.grasscutter.game.gcg.GcgCollection;
import emu.grasscutter.game.props.ItemUseOp;

/** Puts a card of the card game, a look for one, a card back or a table into the collection. */
public class ItemUseGainGcg extends ItemUseInt {
    private final ItemUseOp op;

    public ItemUseGainGcg(ItemUseOp op, String[] useParam) {
        super(useParam);
        this.op = op;
    }

    @Override
    public ItemUseOp getItemUseOp() {
        return this.op;
    }

    @Override
    public boolean useItem(UseItemParams params) {
        switch (this.op) {
            case ITEM_USE_GAIN_GCG_CARD -> GcgCollection.addCard(params.player, this.i, 1);
            case ITEM_USE_GAIN_GCG_CARD_FACE ->
                    GcgCollection.addFace(params.player, params.usedItemId);
            case ITEM_USE_GAIN_GCG_CARD_BACK -> GcgCollection.addBack(params.player, this.i);
            case ITEM_USE_GAIN_GCG_CARD_FIELD -> GcgCollection.addField(params.player, this.i);
            default -> {
                return false;
            }
        }
        return true;
    }
}
