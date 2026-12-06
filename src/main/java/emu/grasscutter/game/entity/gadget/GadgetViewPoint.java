package emu.grasscutter.game.entity.gadget;

import emu.grasscutter.data.excels.codex.CodexViewData;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.proto.GadgetInteractReqOuterClass.GadgetInteractReq;
import emu.grasscutter.net.proto.InteractTypeOuterClass.InteractType;
import emu.grasscutter.net.proto.SceneGadgetInfoOuterClass.SceneGadgetInfo;
import emu.grasscutter.server.packet.send.PacketCodexDataUpdateNotify;
import emu.grasscutter.server.packet.send.PacketGadgetInteractRsp;

/** A viewpoint ("Aussichtspunkt"): looking at it adds the view to the archive. */
public final class GadgetViewPoint extends GadgetContent {
    /** CodexType.CODEX_VIEW. */
    public static final int CODEX_TYPE_VIEW = 7;

    public GadgetViewPoint(EntityGadget gadget) {
        super(gadget);
    }

    @Override
    public boolean onInteract(Player player, GadgetInteractReq req) {
        player.sendPacket(
                new PacketGadgetInteractRsp(getGadget(), InteractType.InteractType_INTERACT_VIEW));
        var view = CodexViewData.byGadget(getGadget().getGroupId(), getGadget().getConfigId());
        if (view != null && player.getCodex().unlockView(view.getId())) {
            player.sendPacket(new PacketCodexDataUpdateNotify(CODEX_TYPE_VIEW, view.getId()));
        }
        // Kept: the group does not mark it persistent, so a removed viewpoint would come back on
        // the next load anyway, and looking again only replays the camera.
        return false;
    }

    @Override
    public void onBuildProto(SceneGadgetInfo.Builder gadgetInfo) {}
}
