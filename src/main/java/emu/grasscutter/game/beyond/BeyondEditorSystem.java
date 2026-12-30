package emu.grasscutter.game.beyond;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.player.Player.SceneLoadState;
import emu.grasscutter.game.props.EnterReason;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.game.world.data.TeleportProperties;
import emu.grasscutter.net.proto.EnterTypeOuterClass.EnterType;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.event.player.PlayerTeleportEvent.TeleportType;

/**
 * The game's own editor, "My Miliastra Wonderland". The game keeps and saves the levels itself; the
 * server only takes the player into the empty scene of the editor and back.
 */
public final class BeyondEditorSystem {
    /** "Level_Beyond_EditorScene", the scene the game itself expects for building. */
    private static final int SCENE = 47507;

    private BeyondEditorSystem() {}

    public static boolean isEditorScene(int sceneId) {
        return sceneId == SCENE;
    }

    /** Whether the player may go into the editor from here. */
    public static Retcode check(Player player) {
        if (player.getSceneLoadState() != SceneLoadState.LOADED)
            return Retcode.RET_PLAYER_IS_ENTER_SCENE;
        if (player.getWorld() == null || GameData.getSceneDataMap().get(SCENE) == null) return Retcode.RET_DUNGEON_ENTER_FAIL;
        if (BeyondLevelSystem.isLevelScene(player.getSceneId()))
            return Retcode.RET_DUNGEON_ENTER_FAIL;
        return Retcode.RET_SUCC;
    }

    public static void enter(Player player) {
        if (isEditorScene(player.getSceneId())) return;
        player.setBeyondEditorOrigin(BeyondLevelSystem.origin(player));
        open(player);
    }

    /** The scene of the editor. The game opens its editor there with the level it had last. */
    static boolean open(Player player) {
        return player.getWorld()
                        .transferPlayerToScene(
                                player,
                                TeleportProperties.builder()
                                        .sceneId(SCENE)
                                        .teleportTo(new Position(0, 0, 0))
                                        .teleportRot(new Position())
                                        .teleportType(TeleportType.DUNGEON)
                                        .enterReason(EnterReason.DungeonEnter)
                                        .enterType(EnterType.EnterType_ENTER_BEYOND)
                                        .build());
    }

    /** Whether a test play may begin: only from the editor, and with a level that has arrived. */
    public static Retcode checkTrial(Player player) {
        if (!isEditorScene(player.getSceneId())) return Retcode.RET_DUNGEON_ENTER_FAIL;
        return BeyondEditorTrial.prepare(player.getUid()) ? Retcode.RET_SUCC : Retcode.RET_FAIL;
    }

    public static void startTrial(Player player) {
        BeyondLevelSystem.play(player, BeyondEditorTrial.level(player.getUid()));
    }

    /** Brings the player back to where the editor was opened. */
    public static boolean leave(Player player) {
        if (player.getWorld() == null || !isEditorScene(player.getSceneId())) return false;
        if (player.getSceneLoadState() != SceneLoadState.LOADED) return true;
        var origin = player.getBeyondEditorOrigin();
        if (origin == null)
            BeyondHallSystem.findPublicHall()
                    .ifPresent(hall -> player.getWorld().transferPlayerToScene(player, hall));
        else if (BeyondLevelSystem.returnTo(player, origin)) player.setBeyondEditorOrigin(null);
        return true;
    }
}
