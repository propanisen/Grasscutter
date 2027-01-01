package emu.grasscutter.game.world;

import com.google.protobuf.*;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BMJNJLKCODGOuterClass.BMJNJLKCODG;

/**
 * Movement along the curves of a scene, which only the client has: trains, sleds and balloons on
 * them, and players in an ocean current or a tube.
 */
public final class CurveMovement {
    private CurveMovement() {}

    public static void send(Scene scene, EntityGadget gadget, int curve, float speed, int from) {
        var info =
                BMJNJLKCODG.newBuilder()
                        .setStartTime(scene.getSceneTime())
                        .setEEFABNDBKCO(curve)
                        .setHMHCGLCNBMK(Math.max(1, from))
                        .setSpeed(speed)
                        .setIsStarted(true)
                        .build();
        // For players who come later.
        gadget.setCurveMoveInfo(info);
        scene.broadcastPacket(
                packet(PacketOpcodes.GadgetCurveMoveNotify, moves(gadget.getId(), info)));
    }

    public static void enter(
            Player player, int curve, int from, boolean mounted, float speed, int template) {
        player.sendPacket(
                packet(
                        PacketOpcodes.PlayerEnterCurveNotify,
                        rides(curve, from, mounted, speed, template)));
    }

    /** Neither message has a name in the 7.3 client, so their numbers are written here. */
    static byte[] moves(int entity, MessageLite info) {
        return fields()
                .mergeField(3, UnknownFieldSet.Field.newBuilder().addLengthDelimited(info.toByteString()).build())
                .mergeField(7, number(entity))
                .build()
                .toByteArray();
    }

    static byte[] rides(int curve, int from, boolean mounted, float speed, int template) {
        var ride = fields();
        if (speed != 0)
            ride.mergeField(
                    1,
                    UnknownFieldSet.Field.newBuilder()
                            .addFixed32(Float.floatToRawIntBits(speed))
                            .build());
        if (mounted) ride.mergeField(8, number(1));
        ride.mergeField(10, number(curve));
        if (from != 0) ride.mergeField(12, number(from));
        if (template != 0) ride.mergeField(14, number(template));
        return ride.build().toByteArray();
    }

    private static UnknownFieldSet.Builder fields() {
        return UnknownFieldSet.newBuilder();
    }

    private static UnknownFieldSet.Field number(int value) {
        return UnknownFieldSet.Field.newBuilder().addVarint(Integer.toUnsignedLong(value)).build();
    }

    private static BasePacket packet(int opcode, byte[] data) {
        var packet = new BasePacket(opcode);
        packet.setData(data);
        return packet;
    }
}
