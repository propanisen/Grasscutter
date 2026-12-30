package emu.grasscutter.game.beyond;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import com.google.protobuf.CodedInputStream;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.command.CommandOutputCapture;
import emu.grasscutter.command.commands.GiveCommand;
import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.BeyondCostumePieceInfo._BeyondCostumePieceInfo;
import emu.grasscutter.net.proto.PLAMDHLIDCCOuterClass.PLAMDHLIDCC;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ServerResourceFixture.class)
final class BeyondInventorySystemTest {
    @Test
    @Tag("integration") // Audits the external 7.2 resource pack, not the empty startup fixture.
    void giveBeyondUnlocksResourcesAndSendsTheIndependentInventoryWithoutChangingTeyvatAppearance()
            throws Exception {
        var player = new RecordingPlayer();
        player.setUid(1099);
        int oldHead = player.getHeadImage();
        var output =
                CommandOutputCapture.capture(() ->
                        assertEquals(
                                0,
                                new GiveCommand()
                                        .createCommandLine(null, player)
                                        .execute("beyond", "-n", "7")));
        assertEquals(1, player.saves);
        assertEquals(oldHead, player.getHeadImage());
        assertTrue(output.getFirst().contains("1099"));
        var state = player.getBeyondInventory();
        assertTrue(state.getCostumes().containsKey(260001));
        assertTrue(state.getSuits().containsKey(265001));
        assertTrue(state.getDrawings().containsKey(270001));
        assertTrue(state.getPoses().keySet().containsAll(List.of(611001, 621001)));
        assertTrue(state.getEmojis().containsKey(1001));
        assertTrue(state.getTransferEffects().containsKey(1001));
        assertEquals(12, state.getHallThemes().size());
        assertEquals(7, state.getMaterials().get(233));
        assertEquals(7, state.getMaterials().get(250001));
        assertFalse(
                state.getMaterials().containsKey(260001)); // Used-on-gain clothes become ownership.
        var packet =
                player.packets.stream()
                        .filter(p -> p.getOpcode() == PacketOpcodes.BeyondInventoryDataNotify)
                        .findFirst()
                        .orElseThrow();
        var snapshot = PLAMDHLIDCC.parseFrom(packet.getData());
        assertEquals(7, snapshot.getNFDNIEOLBOEOrThrow(233));
        assertTrue(
                snapshot.getGGLPFPHKDLFList().stream().anyMatch(c -> c.getCostumeId() == 260001));
        assertTrue(snapshot.getAHKINKOGLJNList().stream().anyMatch(p -> p.getPoseId() == 611001));
        assertTrue(
                player.packets.stream()
                        .anyMatch(p -> p.getOpcode() == PacketOpcodes.BeyondHallUnlockNotify));
        // Native inventory currency map is field 11 (7.3), key 1 / value 2 in each entry.
        var wire = CodedInputStream.newInstance(packet.getData());
        for (int tag; (tag = wire.readTag()) != 90; ) {
            assertNotEquals(0, tag);
            wire.skipField(tag);
        }
        var firstCurrency = CodedInputStream.newInstance(wire.readByteArray());
        assertEquals(8, firstCurrency.readTag());
        assertTrue(firstCurrency.readUInt32() > 0);
        assertEquals(16, firstCurrency.readTag());
        assertEquals(7, firstCurrency.readUInt32());
    }

    @Test
    @Tag("integration") // Audits the external 7.2 resource pack, not the empty startup fixture.
    void repeatGrantsKeepFirstAcquisitionTimesAndClampStacksWithoutOverflow() {
        var player = new RecordingPlayer();
        var first = BeyondInventorySystem.grantAll(player, Integer.MAX_VALUE);
        var state = player.getBeyondInventory();
        int timestamp = state.getCostumes().get(260001);
        assertTrue(first.uniqueUnlocks() > 1000);
        assertEquals(Integer.MAX_VALUE, state.getMaterials().get(250001));
        assertEquals(Integer.MAX_VALUE, state.getMaterials().get(233));
        var second = BeyondInventorySystem.grantAll(player, Integer.MAX_VALUE);
        assertEquals(0, second.uniqueUnlocks());
        assertEquals(timestamp, state.getCostumes().get(260001));
        assertTrue(second.rejected() > Integer.MAX_VALUE);
        assertEquals(Integer.MAX_VALUE, state.getMaterials().get(250001));
        assertEquals(Integer.MAX_VALUE, state.getMaterials().get(233));
        var gson = new Gson();
        var reloaded = gson.fromJson(gson.toJson(state), BeyondInventoryState.class);
        assertEquals(state.getCostumes(), reloaded.getCostumes());
        assertEquals(state.getMaterials(), reloaded.getMaterials());
        assertEquals(state.getHallThemes(), reloaded.getHallThemes());
    }

    @Test
    @Tag("integration") // Audits the external 7.2 resource pack, not the empty startup fixture.
    void grantedCostumeCanBeSavedWhileAnUnownedOrOtherBodyCostumeIsRejected() {
        var player = new RecordingPlayer();
        var avatar =
                new Avatar() {
                    @Override
                    public int getAvatarId() {
                        return 10000118;
                    }

                    @Override
                    public void save() {}
                };
        var base = BeyondAvatarSystem.outfit(avatar);
        var changed =
                base.toBuilder()
                        .setCostumeSet(
                                base.getCostumeSet().toBuilder()
                                        .setPieceInfo(
                                                0,
                                                _BeyondCostumePieceInfo.newBuilder()
                                                        .setCostumeId(260001)))
                        .build();
        assertEquals(
                Retcode.RET_BEYOND_COSTUME_SETTING_INVALID,
                BeyondOutfitPlans.save(player, avatar, changed, 0));
        BeyondInventorySystem.grantAll(player, 1);
        assertEquals(Retcode.RET_SUCC, BeyondOutfitPlans.save(player, avatar, changed, 0));
        // Pieces of the makeup set that the costume set lost are added back (BeyondAvatarSystem.complete).
        assertEquals(BeyondAvatarSystem.complete(changed), BeyondAvatarSystem.outfit(avatar));
        assertFalse(BeyondInventorySystem.ownsCostume(player, 10000117, 260001, true));
        assertFalse(BeyondInventorySystem.ownsCostume(player, 10000118, 260001, false));
        assertTrue(
                BeyondItemCatalog.data().costumes().values().stream()
                        .anyMatch(c -> c.clothing() && c.id() != 260001));
    }

    @Test
    void invalidAmountsDoNotChangeOrSaveThePlayer() {
        var player = new RecordingPlayer();
        assertThrows(
                IllegalArgumentException.class, () -> BeyondInventorySystem.grantAll(player, 0));
        assertThrows(
                IllegalArgumentException.class, () -> BeyondInventorySystem.grantAll(player, -1));
        assertEquals(0, player.saves);
        assertTrue(player.packets.isEmpty());
        assertTrue(player.getBeyondInventory().getCostumes().isEmpty());
    }

    @Test
    void eventCoresBecomeCrystalsAndNothingIsTakenWhenTheyAreNotEnough() {
        var player = new RecordingPlayer();
        var materials = player.getBeyondInventory().getMaterials();
        materials.put(231, 10);
        assertEquals(Retcode.RET_SUCC, BeyondInventorySystem.exchangeForCrystals(player, 3, 3));
        assertEquals(Retcode.RET_SUCC, BeyondInventorySystem.exchangeForFestiveCores(player, 2));
        // One festive core pays for the rest.
        assertEquals(Retcode.RET_SUCC, BeyondInventorySystem.exchangeForCrystals(player, 2, 1));
        assertEquals(
                Retcode.RET_ITEM_COUNT_NOT_ENOUGH,
                BeyondInventorySystem.exchangeForCrystals(player, 5, 5));
        assertEquals(
                Retcode.RET_SVR_ERROR, BeyondInventorySystem.exchangeForCrystals(player, 1, -1));
        assertEquals(4, materials.get(231));
        assertEquals(5, materials.get(241));
        assertEquals(1, materials.get(244));
    }

    private static final class RecordingPlayer extends Player {
        int saves;
        final List<BasePacket> packets = new ArrayList<>();

        @Override
        public void save() {
            saves++;
        }

        @Override
        public void sendPacket(BasePacket packet) {
            packets.add(packet);
        }
    }
}
