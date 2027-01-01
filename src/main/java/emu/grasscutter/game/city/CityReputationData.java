package emu.grasscutter.game.city;

import dev.morphia.annotations.Entity;
import java.util.*;
import lombok.*;

/** What a player has reached in the reputation of one city. */
@Entity
@Getter
@Setter
public class CityReputationData {
    private int level = 1;
    /** Points since the last level. */
    private int exp;

    private Set<Integer> takenLevels = new TreeSet<>();
    private Set<Integer> takenQuests = new TreeSet<>();
    private Set<Integer> takenExplores = new TreeSet<>();

    /** Tribes only: their levels start at 0. Older saves counted them from 1. */
    private boolean countedFromZero;

    /** When the requests below were offered: the start of that week in epoch seconds. */
    private long requestWeek;

    private List<Integer> requests = new ArrayList<>();
    private Set<Integer> acceptedRequests = new TreeSet<>();
    private Set<Integer> finishedRequests = new TreeSet<>();
}
