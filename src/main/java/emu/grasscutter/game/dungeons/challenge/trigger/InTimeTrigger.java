package emu.grasscutter.game.dungeons.challenge.trigger;

import emu.grasscutter.game.dungeons.challenge.WorldChallenge;
import emu.grasscutter.server.packet.send.PacketChallengeDataNotify;

public class InTimeTrigger extends ChallengeTrigger {
    /** The number the challenge's own text gives the remaining time, such as the 2 in "#2#s". */
    private final int paramIndex;

    public InTimeTrigger() {
        this(2);
    }

    public InTimeTrigger(int paramIndex) {
        this.paramIndex = paramIndex;
    }

    @Override
    public void onBegin(WorldChallenge challenge) {
        // Show time remaining UI. Value is an absolute scene-time deadline:
        // remaining = value - currentSceneTime. Use startedAt (just set in start()) so mid-half /
        // long-lived scenes cannot display "9:27 left -> 0:27" from a bare duration.
        var scene = challenge.getScene();
        int deadline = challenge.getStartedAt() + challenge.getTimeLimit();
        scene.broadcastPacket(new PacketChallengeDataNotify(challenge, paramIndex, deadline));
    }

    @Override
    public void onTimeChanged(WorldChallenge challenge) {
        onBegin(challenge);
    }

    @Override
    public void onCheckTimeout(WorldChallenge challenge) {
        var current = challenge.getScene().getSceneTimeSeconds();
        if (current - challenge.getStartedAt() > challenge.getTimeLimit()) {
            challenge.fail();
        }
    }
}
