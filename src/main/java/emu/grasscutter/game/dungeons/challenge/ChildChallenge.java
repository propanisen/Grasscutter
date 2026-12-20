package emu.grasscutter.game.dungeons.challenge;

import emu.grasscutter.game.dungeons.challenge.trigger.ChallengeTrigger;
import emu.grasscutter.game.world.Scene;
import emu.grasscutter.scripts.constants.EventType;
import emu.grasscutter.scripts.data.*;
import java.util.List;
import lombok.Getter;

/**
 * One part of a {@link FatherChallenge}. It keeps no HUD of its own and despawns nothing: when it
 * ends it fires its Lua event and tells the father, which decides the whole challenge.
 */
@Getter
public final class ChildChallenge extends WorldChallenge {
    private final FatherChallenge father;
    private final int successWeight;
    private final int failWeight;

    public ChildChallenge(
            FatherChallenge father,
            Scene scene,
            SceneGroup group,
            int challengeId,
            int challengeIndex,
            List<Integer> paramList,
            int timeLimit,
            int goal,
            List<ChallengeTrigger> triggers,
            int successWeight,
            int failWeight) {
        super(scene, group, challengeId, challengeIndex, paramList, timeLimit, goal, triggers);
        this.father = father;
        this.successWeight = successWeight;
        this.failWeight = failWeight;
    }

    /** Starts this part without a begin packet: the father's HUD is the one the client shows. */
    void begin() {
        this.setProgress(true);
        this.setStartedAt(this.getScene().getSceneTimeSeconds());
        this.getChallengeTriggers().forEach(t -> t.onBegin(this));
    }

    /** Ends this part silently, when the father has already ended. */
    void stop() {
        this.setProgress(false);
    }

    @Override
    public void done() {
        if (!this.end(true)) return;
        this.fire(EventType.EVENT_CHALLENGE_SUCCESS);
        this.father.onChildFinished(this, true);
    }

    @Override
    public void fail() {
        if (!this.end(false)) return;
        this.fire(EventType.EVENT_CHALLENGE_FAIL);
        this.father.onChildFinished(this, false);
    }

    private boolean end(boolean success) {
        synchronized (this) {
            if (!this.inProgress()) return false;
            this.setProgress(false);
            this.setSuccess(success);
            this.setFinishedTime(this.getScene().getSceneTimeSeconds() - this.getStartedAt());
        }
        return true;
    }

    private void fire(int eventType) {
        this.getScene()
                .getScriptManager()
                .callEvent(
                        new ScriptArgs(this.getGroup().id, eventType)
                                .setParam2(this.getFinishedTime())
                                .setEventSource(this.getChallengeIndex()));
    }
}
