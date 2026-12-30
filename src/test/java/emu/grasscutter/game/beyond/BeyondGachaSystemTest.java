package emu.grasscutter.game.beyond;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.proto.BeyondGachaItem._BeyondGachaItem;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ServerResourceFixture.class)
final class BeyondGachaSystemTest {
    private final Player player =
            new Player() {
                @Override
                public void save() {}

                @Override
                public void sendPacket(emu.grasscutter.net.packet.BasePacket packet) {}
            };

    @Test
    void ratesMatchThePublishedOnes() {
        var random = new Random(7);
        var counters = new HashMap<String, Integer>();
        int five = 0;
        int four = 0;
        int longest = 0;
        int since = 0;
        int wishes = 400_000;
        for (int i = 0; i < wishes; i++) {
            since++;
            int stars = BeyondGachaSystem.roll(counters, true, random);
            if (stars == 5) {
                five++;
                longest = Math.max(longest, since);
                since = 0;
            } else if (stars == 4) four++;
        }
        assertTrue(longest <= BeyondGachaSystem.TOP_GUARANTEE);
        assertEquals(0.02, five / (double) wishes, 0.002);
        assertEquals(0.123, four / (double) wishes, 0.01);
    }

    @Test
    void everyEventWishHasItsOutfitRecolourAndThreeFourStarSets() {
        Assumptions.assumeFalse(BeyondGachaCatalog.banners().isEmpty(), "no resource pack");
        var pools = BeyondGachaSystem.pools();
        assertEquals(20, pools.event().size());
        pools.event().forEach((id, pool) -> {
            assertEquals(pool.outfit() + 2, pool.recolour(), "wish " + id);
            assertEquals(3, pool.fourStar().size(), "wish " + id);
            assertEquals(24, pool.threeStar().size(), "wish " + id);
        });
        assertEquals(12, pools.standard().get(4).size());
        assertEquals(220, pools.standard().get(3).size());
        assertEquals(180, pools.standard().get(2).size());
    }

    @Test
    void aSingleCurrencyCanBeGranted() {
        Assumptions.assumeFalse(BeyondGachaCatalog.banners().isEmpty(), "no resource pack");
        assertTrue(BeyondInventorySystem.grant(player, 233, 160));
        assertFalse(BeyondInventorySystem.grant(player, 104003, 1));
        assertEquals(160, player.getBeyondInventory().getMaterials().get(233));
    }

    @Test
    void wishesArePaidAndCopiesOfTheBestOutfitBecomeTheRecolourThenAShard() {
        Assumptions.assumeFalse(BeyondGachaCatalog.banners().isEmpty(), "no resource pack");
        var state = player.getBeyondInventory();
        var prizes = new ArrayList<_BeyondGachaItem>();
        assertEquals(
                Retcode.RET_ITEM_COUNT_NOT_ENOUGH,
                BeyondGachaSystem.wish(player, 102, 1, prizes));
        state.getMaterials().put(BeyondGachaSystem.ARCANE_KEYSTONE, 500);
        for (int i = 0; i < 3; i++) {
            state.getWishCounters().put("eventTop", 69);
            assertEquals(Retcode.RET_SUCC, BeyondGachaSystem.wish(player, 102, 1, prizes));
        }
        assertEquals(20, state.getMaterials().get(BeyondGachaSystem.ARCANE_KEYSTONE));
        assertEquals(265044, prizes.get(0).getItemParam().getItemId());
        assertEquals(265046, prizes.get(1).getItemParam().getItemId());
        assertFalse(prizes.get(2).getIsBeyondGachaItemNew());
        assertEquals(1, state.getMaterials().get(BeyondGachaSystem.RADIANT_SHARD));

        prizes.clear();
        state.getMaterials().put(BeyondGachaSystem.GEODE_OF_REPLICATION, 1600);
        assertEquals(Retcode.RET_SUCC, BeyondGachaSystem.wish(player, 1, 10, prizes));
        assertEquals(10, prizes.size());
        assertEquals(0, state.getMaterials().get(BeyondGachaSystem.GEODE_OF_REPLICATION));
        assertFalse(state.getDrawings().isEmpty());
    }

    @Test
    void starStampsMakeEventWishesCheaper() {
        var state = new BeyondInventoryState();
        assertEquals(java.util.Map.of(232, 1600), BeyondGachaSystem.price(state, true, 10));
        state.getMaterials().put(BeyondGachaSystem.STAR_STAMP, 3);
        assertEquals(
                java.util.Map.of(232, 128, 250002, 1), BeyondGachaSystem.price(state, true, 1));
        assertEquals(
                java.util.Map.of(232, 1504, 250002, 3), BeyondGachaSystem.price(state, true, 10));
        assertEquals(java.util.Map.of(233, 160), BeyondGachaSystem.price(state, false, 1));
    }

    @Test
    void theChosenCatalogueComesNextAndOnlyOnce() {
        Assumptions.assumeFalse(BeyondGachaCatalog.banners().isEmpty(), "no resource pack");
        var state = player.getBeyondInventory();
        assertNotEquals(Retcode.RET_SUCC, BeyondGachaSystem.chooseCatalogue(player, 1, 270001));
        assertEquals(Retcode.RET_SUCC, BeyondGachaSystem.chooseCatalogue(player, 1, 275386));
        state.getMaterials().put(BeyondGachaSystem.GEODE_OF_REPLICATION, 160);
        state.getWishCounters().put("standardTop", 69);
        var prizes = new ArrayList<_BeyondGachaItem>();
        assertEquals(Retcode.RET_SUCC, BeyondGachaSystem.wish(player, 1, 1, prizes));
        assertEquals(275386, prizes.get(0).getItemParam().getItemId());
        assertEquals(0, state.getWishedCatalogue());
    }

    @Test
    void aCatalogueForBothFiguresIsKeptTwiceAndThenBecomesMaterial() {
        Assumptions.assumeFalse(BeyondGachaCatalog.banners().isEmpty(), "no resource pack");
        var state = player.getBeyondInventory();
        state.getMaterials().put(BeyondGachaSystem.GEODE_OF_REPLICATION, 480);
        var prizes = new ArrayList<_BeyondGachaItem>();
        for (int i = 0; i < 3; i++) {
            BeyondGachaSystem.chooseCatalogue(player, 1, 275386);
            state.getWishCounters().put("standardTop", 69);
            BeyondGachaSystem.wish(player, 1, 1, prizes);
        }
        assertEquals(2, state.getDrawingCopies().get(275386));
        assertTrue(state.getSuits().isEmpty());
        assertEquals(1, state.getMaterials().get(250011));
        assertEquals(0, prizes.get(1).getTransferItemListCount());
        assertEquals(1, prizes.get(2).getTransferItemListCount());
    }

    @Test
    void anOutfitIsMadeFromItsCatalogueAndTheMaterials() {
        Assumptions.assumeFalse(BeyondGachaCatalog.banners().isEmpty(), "no resource pack");
        var state = player.getBeyondInventory();
        int first =
                BeyondGachaSystem.pools().standard().get(4).stream()
                        .filter(schematic -> schematic.id() == 275386)
                        .findFirst()
                        .orElseThrow()
                        .unlocks()
                        .get(0);
        state.getDrawings().put(275386, 1);
        assertEquals(
                Retcode.RET_ITEM_COUNT_NOT_ENOUGH, BeyondGachaSystem.make(player, 275386, first));
        for (int id : List.of(250011, 250012, 250013)) state.getMaterials().put(id, 12);
        assertEquals(3, BeyondInventorySystem.storeItems(player).size());
        assertEquals(Retcode.RET_SUCC, BeyondGachaSystem.make(player, 275386, first));
        assertTrue(state.getSuits().containsKey(first));
        assertEquals(11, state.getMaterials().get(250011));
        assertEquals(8, state.getMaterials().get(250012));
        assertEquals(0, state.getMaterials().get(250013));
        assertEquals(2, BeyondInventorySystem.storeItems(player).size());
        // One catalogue makes one outfit.
        assertEquals(Retcode.RET_FAIL, BeyondGachaSystem.make(player, 275386, first));
    }
}
