package emu.grasscutter.game.city;

import dev.morphia.annotations.Entity;
import java.util.*;
import lombok.*;

/** The deliveries Natlan asks for this week, and the rewards for all tribes together. */
@Entity
@Getter
@Setter
public class TribalDonationData {
    /** The start of the week of these deliveries in epoch seconds. */
    private long week;

    /** The tribe each delivery went to, 0 while it is open. */
    private Map<Integer, Integer> deliveries = new TreeMap<>();

    /** The rewards for tribes at their last level that were collected. */
    private Set<Integer> takenTotals = new TreeSet<>();

    int finished() {
        return (int) deliveries.values().stream().filter(tribe -> tribe != 0).count();
    }
}
