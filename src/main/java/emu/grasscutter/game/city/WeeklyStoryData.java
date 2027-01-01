package emu.grasscutter.game.city;

import dev.morphia.annotations.Entity;
import java.util.*;
import lombok.*;

/** How far a player is in one of the {@link WeeklyStories}. */
@Entity
@Getter
@Setter
public class WeeklyStoryData {
    /** When the last quest was handed out, in epoch seconds. */
    private long lastStart;

    /** The parts whose reward was paid. */
    private Set<Integer> paidParts = new TreeSet<>();

    /** When a repeatable quest was last handed out, by its task id. */
    private Map<Integer, Long> repeated = new HashMap<>();
}
