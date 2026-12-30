package emu.grasscutter.game.beyond.graph;

import emu.grasscutter.game.beyond.graph.GraphValues.Vec;
import emu.grasscutter.net.proto.BeyondGraph.*;

/** What the logic of a level can do to the game. */
public interface GraphHost {
    /** Puts an object into the scene. */
    void show(GraphEntity entity);

    void hide(GraphEntity entity);

    /** How it looks or feels is different now. */
    void changed(GraphEntity entity);

    void valueChanged(GraphEntity entity, GraphVariable variable);

    default void lookChanged(GraphEntity entity) {}

    default void visibilityChanged(GraphEntity entity) {}

    default void collisionChanged(GraphEntity entity) {}

    /** Other nameplates or another text bubble. */
    default void labelsChanged(GraphEntity entity, int component) {}

    default void effectChanged(GraphEntity entity, _GraphEffect effect, boolean added) {}

    default void soundChanged(GraphEntity entity, _GraphSoundInfo sound, boolean removed) {}

    default void musicChanged(GraphEntity player) {}

    /** A sound that is heard once. */
    default void soundPlayed(GraphEntity player, _GraphSound sound) {}

    enum StatusChange {
        ADDED,
        ENDED,
        CHANGED
    }

    default void statusChanged(GraphStatus status, StatusChange change) {}

    /** One numbered part of a component, for example one option, is switched on or off. */
    void switched(GraphEntity entity, int component, int index, boolean active);

    void componentSwitched(GraphEntity entity, int component, boolean active);

    void layoutChanged(GraphEntity player);

    void controlChanged(GraphEntity player, int control, int status);

    void clockChanged(GraphClock clock);

    /** The clock that runs in the scene, in milliseconds. */
    default long sceneTime() {
        return 0;
    }

    /** A motion of an object has begun, was paused, goes on or is over. */
    void motionChanged(GraphMotion motion);

    /** Called while an object moves. */
    void moved(GraphEntity entity);

    void teleport(GraphEntity player, Vec position, Vec rotation);

    String nickname(GraphEntity player);

    /** Level, health, highest health, attack, basic attack, defence and basic defence. */
    default float[] attributes(GraphEntity entity) {
        return new float[7];
    }

    /** Nothing left means that the figure is down, and anything above revives it. */
    default void healthChanged(GraphEntity entity, float health) {}

    /** The time of day in hours, and the minutes that pass in a second. The clock of the world stays as it is. */
    default void timeChanged(float hours, float speed) {}

    /** The game is over. What each player has reached stands in their entity. */
    void settle();

    /** Text from a node that only exists for whoever builds the level. */
    void print(String text);
}
