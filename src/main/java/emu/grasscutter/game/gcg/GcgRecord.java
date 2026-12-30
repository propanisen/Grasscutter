package emu.grasscutter.game.gcg;

import dev.morphia.annotations.Entity;
import java.util.*;

/**
 * What a player owns in the card game. {@link GcgCollection} never changes a record in place: it
 * changes a copy and puts that in, so a save running at the same time reads a whole one.
 */
@Entity
public class GcgRecord {
    int level = 1;

    /** Towards the next level. */
    int exp;

    /** Card -> how many. */
    Map<Integer, Integer> cards = new HashMap<>();

    /** Card -> the look it has now; cards that look as usual are missing. */
    Map<Integer, Integer> looks = new HashMap<>();

    /** The items of the looks the player owns. */
    List<Integer> faces = new ArrayList<>();

    List<Integer> backs = new ArrayList<>();
    List<Integer> fields = new ArrayList<>();
    List<Integer> takenLevels = new ArrayList<>();

    /** Goals that brought their reward, see {@link #goal}. */
    List<Integer> goals = new ArrayList<>();

    List<CardDeck> decks = new ArrayList<>();
    int currentDeck = 1;

    /** The Monday (days since 1970) the guests came for. */
    long week;

    /** The level when that week began. */
    int weekLevel;

    List<Guest> guests = new ArrayList<>();

    /** Item -> how much the guests of this week brought. */
    Map<Integer, Integer> weekRewards = new HashMap<>();

    /** How many guests were beaten in all weeks. */
    int guestsBeaten;

    /** All coins ever received. */
    long coins;

    /** Character card -> how many duels were won with it. */
    Map<Integer, Integer> proficiency = new HashMap<>();

    /** Rewards for {@link #proficiency} that were taken: ten times the card plus which one. */
    List<Integer> proficiencyTaken = new ArrayList<>();

    /** The characters whose first invitation is paid. */
    List<Integer> invitable = new ArrayList<>();

    public GcgRecord() {}

    GcgRecord copy() {
        var copy = new GcgRecord();
        copy.level = Math.max(1, level);
        copy.exp = exp;
        // An empty list is not saved and comes back as null.
        if (cards != null) copy.cards.putAll(cards);
        if (looks != null) copy.looks.putAll(looks);
        if (faces != null) copy.faces.addAll(faces);
        if (backs != null) copy.backs.addAll(backs);
        if (fields != null) copy.fields.addAll(fields);
        if (takenLevels != null) copy.takenLevels.addAll(takenLevels);
        if (goals != null) copy.goals.addAll(goals);
        if (decks != null) decks.forEach(deck -> copy.decks.add(deck.copy()));
        copy.currentDeck = currentDeck;
        copy.week = week;
        copy.weekLevel = weekLevel;
        if (guests != null) guests.forEach(guest -> copy.guests.add(guest.copy()));
        if (weekRewards != null) copy.weekRewards.putAll(weekRewards);
        copy.guestsBeaten = guestsBeaten;
        copy.coins = coins;
        if (proficiency != null) copy.proficiency.putAll(proficiency);
        if (proficiencyTaken != null) copy.proficiencyTaken.addAll(proficiencyTaken);
        if (invitable != null) copy.invitable.addAll(invitable);
        return copy;
    }

    /** One number for a goal of a game: goals have three digits. */
    static int goal(int level, int challenge) {
        return level * 1000 + challenge;
    }

    CardDeck deck(int id) {
        for (var deck : decks) if (deck.id == id) return deck;
        return null;
    }

    @Entity
    public static class Guest {
        int id;

        /** When the guest comes, in seconds. */
        int since;

        boolean beaten;

        public Guest() {}

        Guest copy() {
            var copy = new Guest();
            copy.id = id;
            copy.since = since;
            copy.beaten = beaten;
            return copy;
        }
    }

    @Entity
    public static class CardDeck {
        int id;
        String name = "";
        List<Integer> characters = new ArrayList<>();
        List<Integer> cards = new ArrayList<>();
        int back;
        int field;
        int createTime;

        public CardDeck() {}

        CardDeck copy() {
            var copy = new CardDeck();
            copy.id = id;
            copy.name = name == null ? "" : name;
            if (characters != null) copy.characters.addAll(characters);
            if (cards != null) copy.cards.addAll(cards);
            copy.back = back;
            copy.field = field;
            copy.createTime = createTime;
            return copy;
        }
    }
}
