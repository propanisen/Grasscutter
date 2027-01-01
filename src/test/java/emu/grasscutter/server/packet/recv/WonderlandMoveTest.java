package emu.grasscutter.server.packet.recv;

import static org.junit.jupiter.api.Assertions.assertEquals;

import emu.grasscutter.net.proto.InterpolateMoveInfo._InterpolateMoveInfo;
import emu.grasscutter.net.proto.Vector3IntOuterClass.Vector3Int;
import org.junit.jupiter.api.Test;

final class WonderlandMoveTest {
    private static Vector3Int at(int x, int y, int z) {
        return Vector3Int.newBuilder().setX(x).setY(y).setZ(z).build();
    }

    @Test
    void onAMovingObjectThePlaceInTheWorldCounts() {
        var move =
                _InterpolateMoveInfo.newBuilder()
                        .setPos(at(-73, 200, 0))
                        .setWorldPos(at(3668, 42200, 41000))
                        .setWorldRot(at(0, 90000, 0));
        assertEquals(-0.073f, HandlerCombatInvocationsNotify.placeOf(move.build()).getX(), 1e-4);

        var carried = move.setRefId(5).build();
        assertEquals(3.668f, HandlerCombatInvocationsNotify.placeOf(carried).getX(), 1e-4);
        assertEquals(41, HandlerCombatInvocationsNotify.placeOf(carried).getZ(), 1e-4);
        assertEquals(90, HandlerCombatInvocationsNotify.rotationOf(carried).getY(), 1e-4);
    }
}
