package emu.grasscutter.game.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.player.WeeklyBossClaimState;
import org.junit.jupiter.api.Test;

class WeeklyBossDiscountTest {
    @Test
    void theFirstThreeClaimsAreShownAtHalfPrice() {
        var first = WeeklyBossDiscount.info(WeeklyBossClaimState.decide(0, 0, false, 113001, 60));
        assertEquals(30, first.getResinCost());
        assertEquals(60, first.getOriginalResinCost());
        assertEquals(3, first.getDiscountNum());
        assertEquals(3, first.getDiscountNumLimit());

        var fourth = WeeklyBossDiscount.info(WeeklyBossClaimState.decide(3, 3, false, 113001, 60));
        assertEquals(60, fourth.getResinCost());
        assertEquals(0, fourth.getDiscountNum());
    }
}
