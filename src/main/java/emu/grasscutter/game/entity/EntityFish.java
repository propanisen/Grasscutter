package emu.grasscutter.game.entity;

import emu.grasscutter.data.excels.fishing.FishData;
import emu.grasscutter.data.excels.monster.MonsterData;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.game.world.Scene;
import emu.grasscutter.net.proto.SceneEntityInfoOuterClass.SceneEntityInfo;
import emu.grasscutter.net.proto.SceneFishInfoOuterClass.SceneFishInfo;
import lombok.Getter;

/** A fish in a fishing spot. The client moves it and plays its behaviour. */
public class EntityFish extends EntityMonster {
    @Getter private final FishData fishData;
    @Getter private final EntityGadget pool;
    private final long spawnedAt = System.currentTimeMillis();

    public EntityFish(
            Scene scene, EntityGadget pool, FishData fish, MonsterData monster, Position position) {
        super(scene, monster, position, new Position(0, (float) (Math.random() * 360), 0), 1);
        this.fishData = fish;
        this.pool = pool;
        this.setPoseId(fish.getInitPose());
    }

    /** Milliseconds since the fish appeared. */
    public long getAge() {
        return System.currentTimeMillis() - this.spawnedAt;
    }

    @Override
    public SceneEntityInfo toProto() {
        var info = super.toProto().toBuilder();
        info.getMonsterBuilder()
                .setFishInfo(
                        SceneFishInfo.newBuilder()
                                .setFishId(this.fishData.getId())
                                .setFishPoolEntityId(this.pool.getId())
                                .setFishPoolGadgetId(this.pool.getGadgetId())
                                .setFishPoolPos(this.pool.getPosition().toProto()));
        return info.build();
    }
}
