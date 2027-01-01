package emu.grasscutter.game.world;

import static org.junit.jupiter.api.Assertions.*;

import com.google.protobuf.UnknownFieldSet;
import emu.grasscutter.net.proto.BMJNJLKCODGOuterClass.BMJNJLKCODG;
import org.junit.jupiter.api.Test;

class CurveMovementTest {
    @Test
    void aGadgetsMoveNamesItAndItsCurve() throws Exception {
        var curve = BMJNJLKCODG.newBuilder().setEEFABNDBKCO(10003).setIsStarted(true).build();

        var sent = UnknownFieldSet.parseFrom(CurveMovement.moves(77, curve));

        assertEquals(77, sent.getField(7).getVarintList().get(0));
        assertEquals(
                curve, BMJNJLKCODG.parseFrom(sent.getField(3).getLengthDelimitedList().get(0)));
    }

    @Test
    void aRideHasItsSpeedAsAFloat() throws Exception {
        var sent = UnknownFieldSet.parseFrom(CurveMovement.rides(10005, 2, true, 12.5f, 440));

        assertEquals(12.5f, Float.intBitsToFloat(sent.getField(1).getFixed32List().get(0)));
        assertEquals(1, sent.getField(8).getVarintList().get(0));
        assertEquals(10005, sent.getField(10).getVarintList().get(0));
        assertEquals(2, sent.getField(12).getVarintList().get(0));
        assertEquals(440, sent.getField(14).getVarintList().get(0));
    }

    @Test
    void whatIsNotGivenIsNotSent() throws Exception {
        var sent = UnknownFieldSet.parseFrom(CurveMovement.rides(10005, 0, false, 0, 0));

        assertEquals(java.util.Set.of(10), sent.asMap().keySet());
    }
}
