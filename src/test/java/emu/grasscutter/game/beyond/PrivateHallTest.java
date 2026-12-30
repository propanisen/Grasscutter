package emu.grasscutter.game.beyond;

import static org.junit.jupiter.api.Assertions.*;

import com.mongodb.client.MongoClients;
import dev.morphia.Morphia;
import emu.grasscutter.database.MorphiaDocuments;
import emu.grasscutter.net.proto.BeyondHallAuthMode._BeyondHallAuthMode.Value;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import java.util.List;
import org.junit.jupiter.api.Test;

final class PrivateHallTest {
    private static PrivateHall hall(Value mode, long passcode) {
        return new PrivateHall(2, "x".repeat(300), List.of(1, 1, 2, 3), mode, passcode);
    }

    @Test
    void settingsStayWithinTheLimitsOfTheGame() {
        var hall = hall(Value.HallAuthModeNone, 0);
        assertEquals(200, hall.getDescription().length());
        assertEquals(List.of(1, 2), hall.getTags());
        assertEquals(Value.HallAuthModeFreedom, hall.getAuthMode());
        assertEquals(10002, hall.getMusic());
        assertEquals(10011, PrivateHall.musicOf(1011));
    }

    @Test
    void theDoorChecksThePasswordAndKeepsInvitationHallsClosed() {
        assertEquals(
                Retcode.RET_SUCC,
                BeyondHallSystem.refusal(hall(Value.HallAuthModeFreedom, 0), 7, 0));
        assertEquals(
                Retcode.RET_SUCC,
                BeyondHallSystem.refusal(hall(Value.HallAuthModeNeedPasscode, 1234), 7, 1234));
        assertEquals(
                Retcode.RET_HALL_INCORRECT_PASSCODE,
                BeyondHallSystem.refusal(hall(Value.HallAuthModeNeedPasscode, 1234), 7, 1));
        assertEquals(
                Retcode.RET_HALL_AUTH_CHECK_FAILED,
                BeyondHallSystem.refusal(hall(Value.HallAuthModeOnlyInvite, 0), 7, 0));
    }

    @Test
    void anInvitationOpensEveryDoorForThatPlayerOnly() {
        var hall = hall(Value.HallAuthModeOnlyInvite, 0);
        hall.getInvited().add(7);
        assertEquals(Retcode.RET_SUCC, BeyondHallSystem.refusal(hall, 7, 0));
        assertEquals(Retcode.RET_HALL_AUTH_CHECK_FAILED, BeyondHallSystem.refusal(hall, 8, 0));
    }

    @Test
    void theDoorStaysLockedAfterANewLogin() {
        try (var client = MongoClients.create("mongodb://127.0.0.1:1")) {
            var datastore = Morphia.createDatastore(client, "test");
            datastore.getMapper().map(PrivateHall.class);
            var hall = hall(Value.HallAuthModeNeedPasscode, 123456);
            hall.getInvited().add(7);

            var saved =
                    MorphiaDocuments.fromDocument(
                            datastore,
                            PrivateHall.class,
                            MorphiaDocuments.toDocument(datastore, hall));

            assertEquals(Value.HallAuthModeNeedPasscode, saved.getAuthMode());
            assertEquals(123456, saved.getPasscode());
            assertEquals(hall.getTemplate(), saved.getTemplate());
            assertEquals(hall.getTags(), saved.getTags());
            assertEquals(hall.getMusic(), saved.getMusic());
            assertTrue(saved.getInvited().isEmpty());
        }
    }
}
