package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.battlepass.BattlePassButton;
import emu.grasscutter.game.beyond.BeyondLevelSystem;
import emu.grasscutter.game.home.HomeWorld;
import emu.grasscutter.game.player.Player.SceneLoadState;
import emu.grasscutter.game.player.WidgetPetHelper;
import emu.grasscutter.game.shop.CrystalShop;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.SceneInitFinishReqOuterClass.SceneInitFinishReq;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.*;
import emu.grasscutter.utils.logging.SilentErrors;

@Opcodes(PacketOpcodes.SceneInitFinishReq)
public class HandlerSceneInitFinishReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        SceneInitFinishReq req = SceneInitFinishReq.parseFrom(payload);

        var player = session.getPlayer();
        var world = player.getWorld();

        // Preload follower-pet embryos before team AbilityControlBlock is sent
        WidgetPetHelper.preloadEquippedWidget(player);

        try {
            // Scrub dive leftovers before enter-scene ability blocks (login / teleport).
            emu.grasscutter.game.player.DiveAbilityHelper.onTeamOrSceneRebuild(player);
        } catch (Throwable ignored) {
            SilentErrors.note(ignored);
        }

        session.send(new PacketServerTimeNotify());
        session.send(new PacketWorldPlayerInfoNotify(world));
        session.send(new PacketWorldDataNotify(world));
        session.send(new PacketPlayerWorldSceneInfoListNotify(player));
        session.send(
                new PacketSceneForceUnlockNotify(
                        player.getScene() != null
                                ? player.getScene().getForcesToSend()
                                : java.util.Set.of(1),
                        true));
        session.send(new PacketHostPlayerNotify(world));
        session.send(new PacketSceneDataNotify(player));
        if (world instanceof HomeWorld homeWorld) {
            // The 7.3 client requests the layout itself. 7.2 did not, but sending it unasked as well
            // delivered every companion once more than needed.
            session.send(new PacketHomeBasicInfoNotify(player, homeWorld.getHost().isInEditMode()));
        }
        emu.grasscutter.game.entity.gadget.OfferingHelper.sendSceneOwnerChainLevels(player, true);

        session.send(new PacketSceneTimeNotify(player));
        session.send(new PacketPlayerGameTimeNotify(player));
        session.send(new PacketPlayerEnterSceneInfoNotify(player));
        int moonPhaseCount =
                (int)
                        player.getTeamManager().getActiveTeam().stream()
                                .filter(e ->
                                        PacketPlayerEnterSceneInfoNotify.getMoonphaseIds()
                                                .contains(e.getAvatar().getAvatarId()))
                                .count();
        session.send(new PacketTeamMoonPhaseChangeNotify(moonPhaseCount));
        int hexenzirkelCount =
                (int)
                        player.getTeamManager().getActiveTeam().stream()
                                .filter(e ->
                                        PacketPlayerEnterSceneInfoNotify.getHexenzirkelIds()
                                                .contains(e.getAvatar().getAvatarId()))
                                .count();
        session.send(new PacketTeamHexenzirkelChangeNotify(hexenzirkelCount));
        if (!player.getQuestManager().restoreActiveQuestWeather(player.getSceneId())) {
            session.send(new PacketSceneAreaWeatherNotify(player));
        }
        session.send(new PacketScenePlayerInfoNotify(world));
        session.send(new PacketSceneTeamUpdateNotify(player));

        session.send(new PacketSyncTeamEntityNotify(player));
        session.send(new PacketSyncScenePlayTeamEntityNotify(player));

        // Follower pets need the attach-ability notify again after scene ability block is set
        WidgetPetHelper.syncEquippedWidget(player);

        session.send(new PacketSceneInitFinishRsp(player));
        BeyondLevelSystem.sendLabel(player);
        BattlePassButton.hideWhenPaid(player);
        CrystalShop.showMoraIcon(player);

        player.setSceneLoadState(SceneLoadState.INIT);

        player.getScene().playerSceneInitialized(player);
    }
}
