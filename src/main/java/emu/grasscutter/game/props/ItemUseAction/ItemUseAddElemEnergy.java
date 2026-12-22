package emu.grasscutter.game.props.ItemUseAction;

import emu.grasscutter.game.props.*;
import emu.grasscutter.utils.logging.SilentErrors;

public class ItemUseAddElemEnergy extends ItemUseAddEnergy {
    private ElementType element = ElementType.None;
    private float elemEnergy = 0f;
    private float otherEnergy = 0f;

    public ItemUseAddElemEnergy(String[] useParam) {
        try {
            this.element = ElementType.getTypeByValue(Integer.parseInt(useParam[0]));
        } catch (Exception ignored) {
            SilentErrors.note(ignored);
        }
        try {
            this.elemEnergy = Float.parseFloat(useParam[1]);
        } catch (Exception ignored) {
            SilentErrors.note(ignored);
        }
        try {
            // Empty for items that only give energy to their own element.
            if (!useParam[2].isEmpty()) this.otherEnergy = Float.parseFloat(useParam[2]);
        } catch (Exception ignored) {
            SilentErrors.note(ignored);
        }
    }

    @Override
    public ItemUseOp getItemUseOp() {
        return ItemUseOp.ITEM_USE_ADD_ELEM_ENERGY;
    }

    public float getAddEnergy(ElementType avatarElement) {
        return (avatarElement == this.element) ? this.elemEnergy : this.otherEnergy;
    }
}
