package emu.grasscutter.game.ability;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.binout.AbilityModifier;
import emu.grasscutter.data.common.DynamicFloat;
import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.entity.EntityAvatar;
import emu.grasscutter.game.entity.GameEntity;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * A max HP bonus (Vodyanitsa C4) used to recompute the stats on every report and to make the client
 * rebuild its abilities each time, which made it report the bonus again without end.
 */
final class MaxHpRatioRefreshTest {
    private static final String BUFF = "Vodyanitsa_Constellation_4_Buff";

    /** Counts the stat passes and closes each one the way the real pass does. */
    static class CountingAvatar extends Avatar {
        List<Boolean> passes;
        EntityAvatar entity;

        @Override
        public void recalcStats() {
            this.recalcStats(false);
        }

        @Override
        public void recalcStats(boolean forceSendAbilityChange) {
            this.passes.add(forceSendAbilityChange);
            AbilityMaxHpRatioHelper.afterRecalc(this);
        }

        @Override
        public EntityAvatar getAsEntity() {
            return this.entity;
        }

        @Override
        public float getFightProperty(emu.grasscutter.game.props.FightProperty prop) {
            return 0f;
        }
    }

    private CountingAvatar avatar;
    private EntityAvatar entity;

    @BeforeEach
    void setUp() throws Exception {
        this.avatar = blank(CountingAvatar.class);
        this.avatar.passes = new ArrayList<>();
        this.entity = blank(EntityAvatar.class);
        set(EntityAvatar.class, this.entity, "avatar", this.avatar);
        set(GameEntity.class, this.entity, "id", 987654);
        this.avatar.entity = this.entity;
    }

    @AfterEach
    void tearDown() {
        AbilityMaxHpRatioHelper.clear(this.entity);
    }

    @Test
    void theSameBonusReportedAgainCostsNoFurtherPass() {
        var buff = bonus(0.2f);
        for (int i = 0; i < 10; i++) {
            AbilityMaxHpRatioHelper.onModifierAdded(null, BUFF, buff, this.entity);
        }
        assertEquals(1, this.avatar.passes.size());
        assertEquals(0.2f, AbilityMaxHpRatioHelper.totalRatio(this.entity));
    }

    @Test
    void theClientIsNotToldToRebuildItsAbilities() {
        AbilityMaxHpRatioHelper.onModifierAdded(null, BUFF, bonus(0.2f), this.entity, 5);
        AbilityMaxHpRatioHelper.onModifierRemoved(BUFF, bonus(0.2f), this.entity, 5);
        assertEquals(List.of(false, false), this.avatar.passes);
    }

    @Test
    void aChangedOrEndedBonusStillCounts() {
        AbilityMaxHpRatioHelper.onModifierAdded(null, BUFF, bonus(0.2f), this.entity, 5);
        AbilityMaxHpRatioHelper.onModifierAdded(null, BUFF, bonus(0.4f), this.entity, 5);
        assertEquals(2, this.avatar.passes.size());
        AbilityMaxHpRatioHelper.onModifierRemoved(BUFF, bonus(0.2f), this.entity, 5);
        assertEquals(3, this.avatar.passes.size());
        assertEquals(0f, AbilityMaxHpRatioHelper.totalRatio(this.entity));
        AbilityMaxHpRatioHelper.onModifierAdded(null, BUFF, bonus(0.2f), this.entity, 5);
        assertEquals(4, this.avatar.passes.size());
    }

    @Test
    void theHydroResonanceIsNotCountedASecondTime() {
        AbilityMaxHpRatioHelper.onModifierAdded(
                null, "UNIQUE_TeamResonance_Water_Lv2", bonus(0.25f), this.entity);
        assertEquals(0f, AbilityMaxHpRatioHelper.totalRatio(this.entity));
        assertEquals(0, this.avatar.passes.size());
    }

    @Test
    void everyStackCountsAndEndsOnItsOwn() {
        var buff = bonus(0.2f);
        buff.stacking = "MultipleRefreshNoRemove";
        for (int id : new int[] {67, 49, 35, 67}) {
            AbilityMaxHpRatioHelper.onModifierAdded(null, BUFF, buff, this.entity, id);
            // The entity's own hook sees the same report without the id.
            AbilityMaxHpRatioHelper.onModifierAdded(null, BUFF, buff, this.entity);
        }
        assertEquals(0.6f, AbilityMaxHpRatioHelper.totalRatio(this.entity), 1e-6f);
        AbilityMaxHpRatioHelper.onModifierRemoved(BUFF, buff, this.entity, 49);
        assertEquals(0.4f, AbilityMaxHpRatioHelper.totalRatio(this.entity), 1e-6f);
        AbilityMaxHpRatioHelper.onModifierRemoved(BUFF, buff, this.entity, 35);
        AbilityMaxHpRatioHelper.onModifierRemoved(BUFF, buff, this.entity, 67);
        assertEquals(0f, AbilityMaxHpRatioHelper.totalRatio(this.entity));
    }

    private static AbilityModifier bonus(float ratio) {
        var data = new AbilityModifier();
        data.properties = new AbilityModifier.AbilityModifierProperty();
        data.properties.Actor_MaxHPRatio = new DynamicFloat(ratio);
        return data;
    }

    private static void set(Class<?> type, Object target, String name, Object value)
            throws Exception {
        var field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    /** The constructors want a running scene. */
    @SuppressWarnings("unchecked")
    private static <T> T blank(Class<T> type) throws Exception {
        var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return (T) ((sun.misc.Unsafe) field.get(null)).allocateInstance(type);
    }
}
