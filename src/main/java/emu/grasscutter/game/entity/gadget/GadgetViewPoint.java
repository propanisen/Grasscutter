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
        // Gone once seen, as in the original game; seenByAll keeps it from spawning again.
        return view != null;
    }

    /** Whether every player has seen the viewpoint at this group gadget (false if none is). */
    public static boolean seenByAll(Iterable<Player> players, int groupId, int configId) {
        var view = CodexViewData.byGadget(groupId, configId);
        if (view == null || players == null) return false;
        boolean any = false;
        for (Player player : players) {
            if (player == null || player.getCodex() == null) continue;
            if (!player.getCodex().getUnlockedView().contains(view.getId())) return false;
            any = true;
        }
        return any;
    }

    @Override
    public void onBuildProto(SceneGadgetInfo.Builder gadgetInfo) {}
}
