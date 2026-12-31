package emu.grasscutter.game.dungeons.challenge;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.dungeons.challenge.enums.*;
import emu.grasscutter.game.dungeons.challenge.factory.ChallengeFactory;
import emu.grasscutter.game.dungeons.challenge.trigger.*;
import emu.grasscutter.game.entity.*;
import emu.grasscutter.game.world.Scene;
import emu.grasscutter.scripts.data.*;
import java.util.*;
import lombok.Getter;

/**
 * A challenge made of parts (Lua CreateFatherChallenge, AttachChildChallenge,
 * StartFatherChallenge). Every part that succeeds adds its success weight, every part that fails
 * its fail weight. The whole challenge succeeds once the success sum reaches its success count
 * and fails once the fail sum reaches its fail count. When its time runs out it succeeds if the
 * success count is reached, else it fails.
 */
@Getter
public final class FatherChallenge extends WorldChallenge {
    private final int successCount;
    private final int failCount;
    private final List<ChildChallenge> children = new ArrayList<>();
    private int successSum;
    private int failSum;

    public FatherChallenge(
            Scene scene,
            SceneGroup group,
            int challengeIndex,
            int challengeId,
            int timeLimit,
            int successCount,
            int failCount) {
        super(
                scene,
                group,
                challengeId,
                challengeIndex,
                List.of(timeLimit),
                timeLimit,
                successCount,
                timeLimit > 0 ? List.of(new InTimeTrigger()) : List.of());
        this.successCount = successCount;
        this.failCount = failCount;
    }

    /** Adds a part. Parts of a type the server cannot track stay open and never decide. */
    public synchronized ChildChallenge attach(
            int childIndex, int childId, int[] params, int successWeight, int failWeight) {
        var p = Arrays.copyOf(params == null ? new int[0] : params, 4);
        var scene = this.getScene();
        var data = GameData.getDungeonChallengeConfigDataMap().get(childId);
        var type = data == null ? null : data.getChallengeType();

        SceneGroup group = this.getGroup();
        int timeLimit = 0;
        int goal = 0;
        List<ChallengeTrigger> triggers = List.of();
        List<Integer> paramList = List.of(p[0], p[1], p[2], p[3]);

        if (type == ChallengeType.CHALLENGE_GUARD_HP) {
            // {time, group id, gadget config id, 0}: keep the gadget alive until the time is up.
            group = groupOr(p[1], group);
            timeLimit = p[0];
            triggers = List.of(new GuardTrigger(p[2]), new ForTimeTrigger());
        } else if (type == ChallengeType.CHALLENGE_SURVIVE) {
            timeLimit = p[0];
            triggers = List.of(new ForTimeTrigger());
        } else if (type != null) {
            var built =
                    ChallengeFactory.getChallenge(
                            childIndex, childId, p[0], p[1], p[2], p[3], scene, group);
            if (built != null) {
                group = built.getGroup() != null ? built.getGroup() : group;
                timeLimit = built.getTimeLimit();
                goal = built.getGoal();
                triggers = built.getChallengeTriggers();
                paramList = built.getParamList();
            }
        }

        var child =
                new ChildChallenge(
                        this,
                        scene,
                        group,
                        childId,
                        childIndex,
                        paramList,
                        timeLimit,
                        goal,
                        triggers,
                        successWeight,
                        failWeight);
        this.children.add(child);
        if (this.inProgress()) child.begin();
        return child;
    }

    private SceneGroup groupOr(int groupId, SceneGroup fallback) {
        if (groupId <= 0) return fallback;
        var found = this.getScene().getScriptManager().getGroupById(groupId);
        return found != null ? found : fallback;
    }

    @Override
    public void start() {
        super.start();
        if (!this.inProgress()) return;
        List.copyOf(this.children).forEach(ChildChallenge::begin);
    }

    synchronized void onChildFinished(ChildChallenge child, boolean success) {
        if (!this.inProgress()) return;
        if (success) this.successSum += child.getSuccessWeight();
        else this.failSum += child.getFailWeight();
        this.decide();
    }

    /** Lua ModifyFatherChallengeProperty: adds seconds, or to the success or fail sum. */
    public synchronized void modify(FatherChallengeProperty property, int change) {
        if (!this.inProgress()) return;
        switch (property) {
            case DURATION -> this.changeTime(change, true);
            case CUR_SUCC -> this.successSum += change;
            case CUR_FAIL -> this.failSum += change;
            default -> {}
        }
        this.decide();
    }

    private void decide() {
        if (this.failCount > 0 && this.failSum >= this.failCount) this.fail();
        else if (this.successCount > 0 && this.successSum >= this.successCount) this.done();
    }

    @Override
    public void onCheckTimeOut() {
        if (!this.inProgress()) return;
        // Parts first: a part that lasts as long as the whole must count before the whole ends.
        List.copyOf(this.children).forEach(ChildChallenge::onCheckTimeOut);
        if (!this.inProgress() || this.getTimeLimit() <= 0) return;
        var elapsed = this.getScene().getSceneTimeSeconds() - this.getStartedAt();
        if (elapsed <= this.getTimeLimit()) return;
        if (this.successSum >= this.successCount) this.done();
        else this.fail();
    }

    @Override
    public void done() {
        super.done();
        this.stopChildren();
    }

    @Override
    public void fail() {
        super.fail();
        this.stopChildren();
    }

    @Override
    public void abortQuiet() {
        super.abortQuiet();
        this.stopChildren();
    }

    private void stopChildren() {
        List.copyOf(this.children).forEach(ChildChallenge::stop);
    }

    @Override
    public void onMonsterDeath(EntityMonster monster) {
        super.onMonsterDeath(monster);
        List.copyOf(this.children).forEach(c -> c.onMonsterDeath(monster));
    }

    @Override
    public void onGadgetDeath(EntityGadget gadget) {
        super.onGadgetDeath(gadget);
        List.copyOf(this.children).forEach(c -> c.onGadgetDeath(gadget));
    }

    @Override
    public void onGadgetDamage(EntityGadget gadget) {
        super.onGadgetDamage(gadget);
        List.copyOf(this.children).forEach(c -> c.onGadgetDamage(gadget));
    }

    @Override
    public void onGroupTriggerDeath(SceneTrigger trigger) {
        super.onGroupTriggerDeath(trigger);
        List.copyOf(this.children).forEach(c -> c.onGroupTriggerDeath(trigger));
    }
}
