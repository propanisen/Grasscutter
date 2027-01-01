package emu.grasscutter.game.dungeons;

import emu.grasscutter.data.excels.dungeon.DungeonData;
import emu.grasscutter.game.dungeons.enums.DungeonSubType;
import emu.grasscutter.game.dungeons.enums.DungeonType;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.player.WeeklyBossClaimState;
import emu.grasscutter.net.proto.WeeklyBossResinDiscountInfoOuterClass.WeeklyBossResinDiscountInfo;
import java.time.Instant;
import javax.annotation.Nullable;

/** Tells the game what a weekly boss costs: the first three claims of a week are half price. */
public final class WeeklyBossDiscount {
    private WeeklyBossDiscount() {}

    /** The price for this player, or null when the dungeon is no weekly boss. */
    @Nullable public static WeeklyBossResinDiscountInfo info(Player player, DungeonData dungeon) {
        if (dungeon == null
                || dungeon.getType() != DungeonType.DUNGEON_BOSS
                || dungeon.getSubType() != DungeonSubType.DUNGEON_SUB_BOSS) return null;
        var quote =
                player.getWeeklyBossClaimState()
                        .quote(
                                Instant.now(),
                                WeeklyBossDropResolver.bossIdentity(dungeon),
                                WeeklyBossClaimState.ORIGINAL_RESIN_COST);
        return quote.allowed() ? info(quote) : null;
    }

    static WeeklyBossResinDiscountInfo info(WeeklyBossClaimState.Quote quote) {
        return WeeklyBossResinDiscountInfo.newBuilder()
                .setDiscountNum(quote.remainingDiscounts())
                .setDiscountNumLimit(WeeklyBossClaimState.DISCOUNT_LIMIT)
                .setResinCost(quote.cost())
                .setOriginalResinCost(quote.originalCost())
                .build();
    }
}
