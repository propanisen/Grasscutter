package emu.grasscutter.game.beyond.graph;

import static emu.grasscutter.game.beyond.graph.GraphEntityNodes.on;
import static emu.grasscutter.game.beyond.graph.GraphNodes.act;

import emu.grasscutter.net.proto.BeyondGraph.*;

/** Special effects and sounds. */
final class GraphEffectNodes {
    private GraphEffectNodes() {}

    static void register() {
        act("PlayTimedEffects", c -> effect(c, false));
        act("MountLoopingSpecialEffect", c -> effect(c, true));
        act(
                "ClearLoopingSpecialEffect",
                c -> {
                    var entity = c.entity(1);
                    if (entity != null) clear(c, entity, entity.getEffects().remove(c.integer(0)));
                });
        on(
                "ClearSpecialEffectsBasedOnSpecialEffectAssets",
                (c, entity) -> {
                    var asset = reference(c, 1);
                    for (var effect : java.util.List.copyOf(entity.getEffects().values()))
                        if (effect.getAsset().equals(asset))
                            clear(c, entity, entity.getEffects().remove(effect.getId()));
                });

        on(
                "AddSoundEffectPlayer",
                (c, entity) -> {
                    int id = entity.nextPart();
                    c.set(0, id);
                    var sound =
                            _GraphSound.newBuilder()
                                    .setIndex(id)
                                    .setAsset(c.integer(1))
                                    .setVolume(c.integer(2))
                                    .setSpeed(c.decimal(3))
                                    .setIsLoop(c.bool(4))
                                    .setInterval(c.decimal(5))
                                    .setIs3D(c.bool(6))
                                    .setRadius(c.decimal(7))
                                    .setAttenuation(c.integer(8))
                                    .setMountPoint(c.text(9))
                                    .setOffset(GraphValues.vector(c.vec(10)));
                    sound(c, entity, _GraphSoundInfo.newBuilder().setSound(sound));
                });
        on(
                "StartPauseSpecifiedSoundEffectPlayer",
                (c, entity) -> {
                    var info = entity.getSounds().get(c.integer(1));
                    if (info != null) sound(c, entity, info.toBuilder().setIsPaused(!c.bool(2)));
                });
        on(
                "AdjustSpecifiedSoundEffectPlayer",
                (c, entity) -> {
                    var info = entity.getSounds().get(c.integer(1));
                    if (info == null) return;
                    var changed = info.toBuilder();
                    changed.getSoundBuilder().setVolume(c.integer(2)).setSpeed(c.decimal(3));
                    sound(c, entity, changed);
                });
        on(
                "CloseSpecifiedSoundEffectPlayer",
                (c, entity) -> {
                    var info = entity.getSounds().remove(c.integer(1));
                    if (info != null) c.machine.host.soundChanged(entity, info, true);
                });
        on(
                "PlayerPlaysOneShot2DSoundEffect",
                (c, player) ->
                        c.machine.host.soundPlayed(
                                player,
                                _GraphSound.newBuilder()
                                        .setAsset(c.integer(1))
                                        .setVolume(c.integer(2))
                                        .setSpeed(c.decimal(3))
                                        .build()));
        on(
                "SetPlayerBackgroundMusic",
                (c, player) ->
                        music(
                                c,
                                player,
                                _GraphMusic.newBuilder()
                                        .setIsPlaying(true)
                                        .setTrack(c.integer(1))
                                        .setVolume(c.integer(4))
                                        .setIsLoop(c.bool(5))));
        on(
                "StartPausePlayerBackgroundMusic",
                (c, player) -> music(c, player, player.getMusic().toBuilder().setIsPlaying(c.bool(1))));
        on(
                "AdjustPlayerBackgroundMusicVolume",
                (c, player) -> music(c, player, player.getMusic().toBuilder().setVolume(c.integer(1))));
    }

    private static void music(GraphCall c, GraphEntity player, _GraphMusic.Builder music) {
        player.setMusic(music.build());
        c.machine.host.musicChanged(player);
    }

    private static void effect(GraphCall c, boolean stays) {
        var entity = c.entity(1);
        if (entity == null) return;
        int id = entity.nextPart();
        var effect =
                _GraphEffect.newBuilder()
                        .setId(id)
                        .setMountPoint(c.text(2))
                        .setMountName(_GraphText.newBuilder().setText(c.text(2)))
                        .setMovesAlong(c.bool(3))
                        .setTurnsAlong(c.bool(7))
                        .setOffset(GraphValues.vector(c.vec(4)))
                        .setRotation(GraphValues.vector(c.vec(5)))
                        .setScale(c.decimal(6))
                        .setAsset(reference(c, 0))
                        .setHasSound(c.bool(8))
                        .build();
        if (stays) {
            entity.getEffects().put(id, effect);
            c.set(0, id);
        }
        c.machine.host.effectChanged(entity, effect, true);
    }

    private static void clear(GraphCall c, GraphEntity entity, _GraphEffect effect) {
        if (effect != null) c.machine.host.effectChanged(entity, effect, false);
    }

    private static void sound(GraphCall c, GraphEntity entity, _GraphSoundInfo.Builder sound) {
        var info = sound.build();
        entity.getSounds().put(info.getSound().getIndex(), info);
        c.machine.host.soundChanged(entity, info, false);
    }

    private static _GraphReference reference(GraphCall c, int pin) {
        var asset = c.ref(pin);
        return _GraphReference.newBuilder().setCategory(asset.category()).setId(asset.id()).build();
    }
}
