package emu.grasscutter.game.beyond;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.inventory.GameItem;
import emu.grasscutter.game.world.Position;
import java.util.List;
import lombok.With;

/**
 * A Wonderland made for this server: one JSON file in "Server/Wonderlands" of the resources. The
 * objects are gadgets, and the way leads from the start over the checkpoints in their order. The
 * last checkpoint is the finish. Treasures and enemies come on top: the finish only counts when all
 * of them are done, and without checkpoints the last one ends the game. With "survive" the waves of
 * enemies start again and again, and who holds out until the end of the time wins. Intro, category,
 * tags and the day of publishing are only shown on its page and may be left out. Rewards are given
 * once to every player who reaches the finish. A picture (jpg or png) with the name of the file is
 * its cover.
 *
 * <p>With "editor" the Wonderland was made in the game's own editor. Everything in it stands in the
 * files with the endings "level" (to play) and "project" (to go on building) next to this one.
 */
@With
public record WonderlandLevel(
        long guid,
        int version,
        String name,
        String author,
        String description,
        String intro,
        String category,
        List<String> tags,
        String published,
        Point start,
        float fallHeight,
        List<Placed> objects,
        List<Point> checkpoints,
        List<Reward> rewards,
        List<Treasure> treasures,
        List<Enemy> enemies,
        int timeLimit,
        boolean team,
        boolean survive,
        boolean editor) {
    private static final float DEFAULT_RADIUS = 3;

    /**
     * An object with the id of its gadget. One that vanishes is gone so many seconds after somebody
     * has stepped on it, and comes back later. Touching a dangerous one within the given distance
     * ends like a fall.
     */
    @With
    public record Placed(int id, float[] pos, float[] rot, Float vanish, Float danger) {
        public Placed(int id, float[] pos, float[] rot) {
            this(id, pos, rot, null, null);
        }

        boolean isDangerousAt(Position feet) {
            return this.danger != null && feet.computeDistance(position(this.pos)) <= this.danger;
        }
    }

    /** Something to collect, a coin when there is no id. */
    public record Treasure(float[] pos, Integer id) {
        private static final int COIN = 70350344;
        private static final float REACH = 1.7f;

        int gadget() {
            return this.id == null ? COIN : this.id;
        }

        boolean isReachedFrom(Position feet) {
            var place = position(this.pos);
            // The coin floats above the ground.
            place.setY(Math.max(place.getY() - 1, Math.min(place.getY() + 1, feet.getY())));
            return feet.computeDistance(place) <= REACH;
        }
    }

    /** A monster. The next wave comes when the one before is defeated. */
    public record Enemy(int id, int level, float[] pos, float[] rot, int wave) {}

    /** An item for the first time a player reaches the finish. */
    public record Reward(int id, int count) {}

    /** A place on the way. It counts as reached within the radius. */
    public record Point(float[] pos, float[] rot, float radius) {
        boolean contains(Position position) {
            float reach = this.radius > 0 ? this.radius : DEFAULT_RADIUS;
            return position.computeDistance(position(this.pos)) <= reach;
        }

        Position place() {
            return position(this.pos);
        }

        Position rotation() {
            return position(this.rot);
        }
    }

    static Position position(float[] values) {
        return values == null || values.length < 3
                ? new Position()
                : new Position(values[0], values[1], values[2]);
    }

    /** What is wrong with a file somebody wrote by hand, or null. */
    String problem() {
        if (this.guid <= 0) return "guid is missing";
        if (this.version <= 0) return "version is missing";
        if (this.name == null || this.name.isBlank()) return "name is missing";
        if (this.start == null || this.start.pos == null || this.start.pos.length != 3)
            return "start needs a pos with three numbers";
        if (this.objects == null || this.objects.isEmpty() && !this.editor)
            return "there are no objects";
        for (var object : this.objects)
            if (object == null || object.pos == null || object.pos.length != 3)
                return "every object needs a pos with three numbers";
        if (this.checkpoints != null)
            for (var point : this.checkpoints)
                if (point == null || point.pos == null || point.pos.length != 3)
                    return "every checkpoint needs a pos with three numbers";
        if (this.treasures != null)
            for (var treasure : this.treasures)
                if (treasure == null || treasure.pos == null || treasure.pos.length != 3)
                    return "every treasure needs a pos with three numbers";
        if (this.enemies != null)
            for (var enemy : this.enemies)
                if (enemy == null || enemy.pos == null || enemy.pos.length != 3 || enemy.level < 1)
                    return "every enemy needs a level and a pos with three numbers";
        if (this.rewards != null)
            for (var reward : this.rewards)
                if (reward == null || reward.id <= 0 || reward.count <= 0)
                    return "every reward needs an id and a count";
        if (this.survive && this.timeLimit <= 0) return "survive needs a timeLimit";
        if (this.published != null && this.publishTime() == 0)
            return "published needs a day like 2026-12-31";
        if (this.start.pos[1] <= this.fallHeight) return "the start lies below fallHeight";
        return null;
    }

    /** The day of publishing in seconds, 0 when it is not known. */
    public long publishTime() {
        if (this.published == null) return 0;
        try {
            return java.time.LocalDate.parse(this.published)
                    .atStartOfDay(java.time.ZoneOffset.UTC)
                    .toEpochSecond();
        } catch (java.time.format.DateTimeParseException e) {
            return 0;
        }
    }

    /** The items for the first time, without the ones this server does not know. */
    List<GameItem> firstRewards() {
        if (this.rewards == null) return List.of();
        return this.rewards.stream()
                .filter(reward -> GameData.getItemDataMap().containsKey(reward.id))
                .map(
                        reward ->
                                new GameItem(
                                        GameData.getItemDataMap().get(reward.id), reward.count))
                .toList();
    }

    /** Whether there is something that can end the game. */
    public boolean hasFinish() {
        return this.survive
                || !this.way().isEmpty()
                || !this.coins().isEmpty()
                || !this.foes().isEmpty();
    }

    public List<Treasure> coins() {
        return this.treasures == null ? List.of() : this.treasures;
    }

    public List<Enemy> foes() {
        return this.enemies == null ? List.of() : this.enemies;
    }

    int waves() {
        return (int) this.foes().stream().map(Enemy::wave).distinct().count();
    }

    /** The enemies of a wave, counted from 1. Empty after the last one. */
    List<Enemy> wave(int number) {
        var waves = this.foes().stream().map(Enemy::wave).sorted().distinct().toList();
        if (number > waves.size()) return List.of();
        return this.foes().stream()
                .filter(enemy -> enemy.wave == waves.get(number - 1))
                .toList();
    }

    public List<Point> way() {
        return this.checkpoints == null ? List.of() : this.checkpoints;
    }
}
