package emu.grasscutter.game.dungeons.challenge.trigger;

import emu.grasscutter.game.dungeons.challenge.WorldChallenge;
import emu.grasscutter.game.entity.*;
import emu.grasscutter.scripts.data.SceneTrigger;

public abstract class ChallengeTrigger {
    public void onBegin(WorldChallenge challenge) {}

    public void onFinish(WorldChallenge challenge) {}

    public void onMonsterDeath(WorldChallenge challenge, EntityMonster monster) {}

    public void onGadgetDeath(WorldChallenge challenge, EntityGadget gadget) {}

    public void onCheckTimeout(WorldChallenge challenge) {}

    /** A script changed the time that is left. */
    public void onTimeChanged(WorldChallenge challenge) {}

    public void onGadgetDamage(WorldChallenge challenge, EntityGadget gadget) {}

    /** An avatar in the scene was frozen. */
    public void onAvatarFrozen(WorldChallenge challenge) {}

    public void onGroupTrigger(WorldChallenge challenge, SceneTrigger trigger) {}
}
