package emu.grasscutter.game.beyond;

import dev.morphia.annotations.Entity;
import java.util.HashMap;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/** What a player saved for one Miliastra figure besides the outfit it wears. */
@Entity(useDiscriminator = false)
@Getter
public final class BeyondFigureState {
    /** Outfit plans by number: the client's outfit message, Base64. */
    private Map<Integer, String> plans = new HashMap<>();
    /** Names the player gave to plans. */
    private Map<Integer, String> planNames = new HashMap<>();
    /** Row in the plan list to plan number. */
    private Map<Integer, Integer> planOrder = new HashMap<>();
    /** Slot of the quick bar to the emote or pose in it. */
    private Map<Integer, Integer> quickBarIds = new HashMap<>();
    private Map<Integer, Integer> quickBarTypes = new HashMap<>();
    @Setter private int currentPlan;
    @Setter private int voice;
}
