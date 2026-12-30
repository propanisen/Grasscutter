package emu.grasscutter.game.beyond;

import dev.morphia.annotations.Entity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;

/** Embedded in the player document. Cosmetic values are their first acquisition time. */
@Entity(useDiscriminator = false)
@Getter
public final class BeyondInventoryState {
    private Map<Integer, Integer> materials = new HashMap<>();
    private Map<Integer, Integer> costumes = new HashMap<>();
    private Map<Integer, Integer> suits = new HashMap<>();
    private Map<Integer, Integer> drawings = new HashMap<>();
    /** Outfit catalogues owned more than once: each one lets the player make one of its outfits. */
    private Map<Integer, Integer> drawingCopies = new HashMap<>();
    private Map<Integer, Integer> poses = new HashMap<>();
    private Map<Integer, Integer> emojis = new HashMap<>();
    private Map<Integer, Integer> transferEffects = new HashMap<>();
    private Set<Integer> hallThemes = new HashSet<>();
    /** Outfit plans, quick bar and voice of each figure, by avatar id. */
    private Map<Integer, BeyondFigureState> figures = new HashMap<>();
    /** Wishes since the last good prize, by kind of wish. */
    private Map<String, Integer> wishCounters = new HashMap<>();
    /** The outfit catalogue chosen as the next one of the standard wish, 0 for none. */
    @Setter private int wishedCatalogue;
    /** Whether the mail with the start currencies was sent, see WonderlandGift. */
    @Setter private boolean giftMailSent;
    /** Which version of that mail it was. */
    @Setter private int giftMailVersion;
    /** A random outfit plan when a Wonderland is entered. */
    @Setter private boolean randomOutfit;
}
