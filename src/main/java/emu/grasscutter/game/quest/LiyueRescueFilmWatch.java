package emu.grasscutter.game.quest;

/**
 * Notices the end of MQ1000's rescue film (100012) by where it puts the player.
 *
 * <p>Right after the escape (100010) the 7.2 client plays the film but never reports it finished;
 * it only sends a late "not finished" for the escape. After a login it does report it. In both
 * cases the film moves the player about 80 m, to a spot next to the stranger of the next step, so
 * that move is the evidence that it was played. A player who logs in is there already: the film then runs
 * again and the client reports it, so being there from the start does not count.
 */
final class LiyueRescueFilmWatch {
    static final double AWAY = 20;
    static final double NEAR = 5;

    /** Walking this far from the spot means the player has control again: the film is over. */
    static final double WALKED = 1;

    /**
     * The film still runs for about four seconds after the move; the longest wait without walking. The
     * client creates the stranger only when the next step starts, so a longer wait shows an empty spot.
     */
    static final long SETTLE_MS = 4_000;

    private boolean away;
    private long arrivedAt;

    /**
     * @param waiting whether the film step runs after a successful escape
     * @param distance from the player to the spot where the film leaves them, in metres
     * @return true when the film has ended; again on later calls if the step still waits
     */
    boolean ended(boolean waiting, double distance, long now) {
        if (!waiting) {
            this.away = false;
            this.arrivedAt = 0;
            return false;
        }
        if (this.arrivedAt == 0) {
            if (distance > AWAY) this.away = true;
            if (this.away && distance <= NEAR) this.arrivedAt = now;
            return false;
        }
        if (distance <= WALKED && now - this.arrivedAt < SETTLE_MS) return false;
        this.arrivedAt = now;
        return true;
    }
}
