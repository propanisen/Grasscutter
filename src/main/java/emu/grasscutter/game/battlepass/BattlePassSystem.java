package emu.grasscutter.game.battlepass;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.BattlePassMissionData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.*;
import emu.grasscutter.server.event.player.PlayerFinishBattlePassMission;
import emu.grasscutter.server.game.*;
import emu.grasscutter.server.packet.send.PacketBattlePassMissionUpdateNotify;
import emu.grasscutter.server.packet.send.PacketBeyondBattlePassMissionUpdateNotify;
import emu.grasscutter.utils.logging.SilentErrors;
import java.util.*;

public class BattlePassSystem extends BaseGameSystem {
    private volatile Map<WatcherTriggerType, List<BattlePassMissionData>> cachedTriggers = Map.of();

    // BP Mission manager for the server, contains cached triggers so we dont have to load it for
    // each
    // player
    public BattlePassSystem(GameServer server) {
        super(server);
        this.loadTriggers();
    }

    /**
     * Lists the missions by what counts towards them. The game server is built before the resources
     * are loaded, so this has to run again afterwards; until then no mission can make progress.
     */
    public void loadTriggers() {
        var triggers = new HashMap<WatcherTriggerType, List<BattlePassMissionData>>();

        for (BattlePassMissionData missionData : GameData.getBattlePassMissionDataMap().values()) {
            var trigger = missionData.getTriggerType();
            if (missionData.isValidRefreshType() && trigger != WatcherTriggerType.TRIGGER_NONE) {
                triggers.computeIfAbsent(trigger, e -> new ArrayList<>()).add(missionData);
            }
        }
        this.cachedTriggers = triggers;
    }

    public GameServer getServer() {
        return server;
    }

    private Map<WatcherTriggerType, List<BattlePassMissionData>> getTriggers() {
        return cachedTriggers;
    }

    /**
     * Counts something the player did towards the missions. The Battle Pass is bookkeeping: a
     * failure here must not undo or repeat what the player did.
     */
    public static void count(Player player, WatcherTriggerType type, int param, int progress) {
        if (player == null || progress <= 0) return;
        try {
            var pass = player.getBattlePassManager();
            if (pass != null) pass.triggerMission(type, param, progress);
        } catch (RuntimeException e) {
            Grasscutter.getLogger()
                    .warn("Battle Pass did not count {} of uid {}.", type, player.getUid(), e);
        }
    }

    public void triggerMission(Player player, WatcherTriggerType triggerType) {
        triggerMission(player, triggerType, 0, 1);
    }

    public void triggerMission(
            Player player, WatcherTriggerType triggerType, int param, int progress) {
        List<BattlePassMissionData> triggerList = getTriggers().get(triggerType);

        if (triggerList == null || triggerList.isEmpty()) return;

        for (BattlePassMissionData data : triggerList) {
            // Skip params check if param == 0
            if (param != 0
                    && (data.getMainParams() == null || !data.getMainParams().contains(param))) {
                continue;
            }

            // Get mission from player, if it doesnt exist, then we make one
            BattlePassMission mission = player.getBattlePassManager().loadMissionById(data.getId());

            if (mission.isFinshed()) continue;

            // Add progress
            mission.addProgress(progress, data.getProgress());

            if (mission.getProgress() >= data.getProgress()) {
                mission.setStatus(BattlePassMissionStatus.MISSION_STATUS_FINISHED);

                new PlayerFinishBattlePassMission(player, mission).call();
            }

            // Save to db
            player.getBattlePassManager().save();

            // Packet
            player.sendPacket(new PacketBattlePassMissionUpdateNotify(mission));
            try {
                player.sendPacket(new PacketBeyondBattlePassMissionUpdateNotify(mission));
            } catch (Throwable ignored) {
                SilentErrors.note(ignored);
                // Beyond battle-pass data is a compatibility extension; the normal BP packet is
                // authoritative.
            }
        }
    }
}
