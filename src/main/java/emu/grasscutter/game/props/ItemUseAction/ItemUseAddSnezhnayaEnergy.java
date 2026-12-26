package emu.grasscutter.game.props.ItemUseAction;

import emu.grasscutter.game.player.SnezhnayaFrigid;
import emu.grasscutter.game.props.ItemUseOp;

/** The energy balls of a broken Kresnik crystal: warmth for Snezhnaya's cold areas. */
public final class ItemUseAddSnezhnayaEnergy extends ItemUseInt {
    public ItemUseAddSnezhnayaEnergy(String[] useParam) {
        super(useParam == null ? new String[0] : useParam);
    }

    @Override
    public ItemUseOp getItemUseOp() {
        return ItemUseOp.ITEM_USE_ADD_SNEZHNAYA_ENERGY;
    }

    @Override
    public boolean useItem(UseItemParams params) {
        if (params.player == null || this.i <= 0 || params.count <= 0) return false;
        return SnezhnayaFrigid.addEnergy(params.player, (float) this.i * params.count);
    }
}
