package emu.grasscutter.game.beyond;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Transient;
import emu.grasscutter.net.proto.BeyondHallAuthMode._BeyondHallAuthMode;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.Getter;

/** What a player chose for their own hall. It is saved until they create the next hall. */
@Getter
@Entity(useDiscriminator = false)
public final class PrivateHall {
    public static final int MAX_DESCRIPTION = 200;
    public static final int MAX_TAGS = 2;
    /** The first piece of hall music; the others follow in the order of the hall ids. */
    private static final int FIRST_MUSIC = 10000;

    private int template;
    /** The remaining time of the hall starts again with every login. */
    @Transient private final int createTime = (int) (System.currentTimeMillis() / 1000);
    private String description;
    private List<Integer> tags;
    private _BeyondHallAuthMode.Value authMode;
    private long passcode;
    private int music;
    /** Invited players may come in once, whatever the door says. */
    @Transient private final Set<Integer> invited = ConcurrentHashMap.newKeySet();

    /** For the database. */
    private PrivateHall() {}

    public PrivateHall(
            int template,
            String description,
            List<Integer> tags,
            _BeyondHallAuthMode.Value authMode,
            long passcode) {
        this.template = template;
        this.music = musicOf(template);
        setDescription(description);
        setTags(tags);
        setAuth(authMode, passcode);
    }

    static PrivateHall withDefaults(int template) {
        return new PrivateHall(
                template, "", List.of(), _BeyondHallAuthMode.Value.HallAuthModeFreedom, 0);
    }

    /** The music written for a hall. Public ones have the id of the private one plus 1000. */
    public static int musicOf(int template) {
        return FIRST_MUSIC + template % 1000;
    }

    void setDescription(String text) {
        description = text.length() > MAX_DESCRIPTION ? text.substring(0, MAX_DESCRIPTION) : text;
    }

    void setTags(List<Integer> wanted) {
        tags = wanted.stream().distinct().limit(MAX_TAGS).toList();
    }

    void setMusic(int id) {
        music = id;
    }

    void setAuth(_BeyondHallAuthMode.Value mode, long newPasscode) {
        boolean known =
                mode != _BeyondHallAuthMode.Value.HallAuthModeNone
                        && mode != _BeyondHallAuthMode.Value.UNRECOGNIZED;
        authMode = known ? mode : _BeyondHallAuthMode.Value.HallAuthModeFreedom;
        passcode = newPasscode;
    }
}
