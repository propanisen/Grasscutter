package emu.grasscutter.game.city;

import dev.morphia.annotations.Entity;
import java.util.*;
import lombok.*;

/** The bounties of a player: this week's offers and the one being hunted. */
@Entity
@Getter
@Setter
public class BountyData {
    @Entity
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Offer {
        private int city;
        private int refreshId;
        private int monsterConfigId;
        private boolean finished;
        private boolean paid;
    }

    /** A place in Natlan; the tribe is 0 until it is accepted. */
    @Entity
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TribalOffer {
        private int region;
        private int bundle;
        private int tribe;
        private boolean finished;
    }

    private List<TribalOffer> tribalOffers = new ArrayList<>();

    /** The start of the week of these offers in epoch seconds. */
    private long week;

    private List<Offer> offers = new ArrayList<>();
    private int finishedThisWeek;

    /** The refresh id of the accepted bounty, 0 for none. */
    private int ongoing;

    private int finalGroup;
    private List<Integer> clueGroups = new ArrayList<>();
    private int finishedClues;
}
