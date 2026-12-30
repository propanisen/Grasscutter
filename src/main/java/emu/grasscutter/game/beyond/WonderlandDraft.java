package emu.grasscutter.game.beyond;

import emu.grasscutter.game.beyond.WonderlandBlocks.Block;
import emu.grasscutter.game.beyond.WonderlandLevel.*;
import emu.grasscutter.game.world.Position;
import java.util.*;
import lombok.*;

/**
 * A Wonderland under construction. Every change makes a new level, so that it can be undone. All
 * distances are seen from the player, whose view counts as one of the four directions.
 */
@Getter
public final class WonderlandDraft {
    public static final int MAX_OBJECTS = 1000;
    private static final int MAX_UNDO = 50;
    /** How far below the lowest object a fall ends. */
    private static final float FALL_DEPTH = 12;

    private WonderlandLevel level;
    /** The object that move, turn, copy and remove are about. */
    private Placed selected;

    /** The player is trying the way out. */
    @Setter private boolean testing;
    /** Where the player stood when the last command came. A fall ends there. */
    @Setter private Point safe;

    @Setter private long lastFall;

    @Getter(AccessLevel.NONE)
    private final Deque<WonderlandLevel> before = new ArrayDeque<>();

    public WonderlandDraft(WonderlandLevel level) {
        this.level = level;
        this.safe = level.start();
    }

    public void change(WonderlandLevel next) {
        this.before.push(this.level);
        if (this.before.size() > MAX_UNDO) this.before.removeLast();
        this.use(next);
    }

    public boolean undo() {
        if (this.before.isEmpty()) return false;
        this.use(this.before.pop());
        return true;
    }

    private void use(WonderlandLevel next) {
        var lowest =
                next.objects().stream()
                        .map(object -> object.pos()[1])
                        .min(Float::compare)
                        .orElse(next.start().pos()[1]);
        this.level = next.withFallHeight(Math.min(lowest, next.start().pos()[1]) - FALL_DEPTH);
        if (next.objects().stream().noneMatch(object -> object == this.selected))
            this.selected = null;
    }

    /**
     * Puts a block in front of the player: its near side is "ahead" metres away. A floor ends at
     * the player's feet, everything else stands there.
     */
    public void put(Block block, Position feet, float yaw, float[] offset, boolean floor) {
        int turned = quarter(yaw);
        var middle = block.middle();
        var place = ahead(turned, offset[0] + block.size()[2] / 2 - middle[2], offset[2] - middle[0]);
        float height = floor ? block.top() : block.bottom();
        this.add(
                new Placed(
                        block.id(),
                        round(
                                feet.getX() + place[0],
                                feet.getY() + offset[1] - height,
                                feet.getZ() + place[1]),
                        round(0, turned, 0)));
    }

    /** Repeats the selected object, every time one more step away. */
    public void copy(int count, float yaw, float[] step) {
        var place = ahead(quarter(yaw), step[0], step[2]);
        var objects = new ArrayList<>(this.level.objects());
        var last = this.selected;
        for (int i = 0; i < count; i++) {
            last = moved(last, place, step[1]);
            objects.add(last);
        }
        this.change(this.level.withObjects(objects));
        this.selected = last;
    }

    public void move(float yaw, float[] step) {
        this.replace(moved(this.selected, ahead(quarter(yaw), step[0], step[2]), step[1]));
    }

    public void turn(float degrees) {
        var rot = this.selected.rot() == null ? new float[3] : this.selected.rot().clone();
        rot[1] = ((rot[1] + degrees) % 360 + 360) % 360;
        this.replace(this.selected.withRot(rot));
    }

    public void remove() {
        var gone = this.selected;
        var objects = new ArrayList<>(this.level.objects());
        objects.removeIf(object -> object == gone);
        this.change(this.level.withObjects(objects));
    }

    /** Selects the object whose middle is next to the player, or to a place ahead. */
    public Optional<Placed> pick(Position player, float yaw, float metres) {
        var place = ahead(quarter(yaw), metres, 0);
        var feet =
                new Position(
                        player.getX() + place[0], player.getY(), player.getZ() + place[1]);
        this.level.objects().stream()
                .min(Comparator.comparingDouble(object -> distance(object, feet)))
                .ifPresent(object -> this.selected = object);
        return Optional.ofNullable(this.selected);
    }

    public void checkpoint(Point point) {
        var way = new ArrayList<>(this.level.way());
        way.add(point);
        this.change(this.level.withCheckpoints(way));
    }

    public boolean removeCheckpoint() {
        var way = new ArrayList<>(this.level.way());
        if (way.isEmpty()) return false;
        way.remove(way.size() - 1);
        this.change(this.level.withCheckpoints(way));
        return true;
    }

    private void add(Placed object) {
        var objects = new ArrayList<>(this.level.objects());
        objects.add(object);
        this.change(this.level.withObjects(objects));
        this.selected = object;
    }

    /** Seconds until the selected object vanishes under somebody, null for never. */
    public void vanish(Float seconds) {
        this.replace(this.selected.withVanish(seconds));
    }

    /** How close to the selected object is too close, null for harmless. */
    public void danger(Float distance) {
        this.replace(this.selected.withDanger(distance));
    }

    public void treasure(Treasure treasure) {
        var treasures = new ArrayList<>(this.level.coins());
        treasures.add(treasure);
        this.change(this.level.withTreasures(treasures));
    }

    public void enemy(Enemy enemy) {
        var enemies = new ArrayList<>(this.level.foes());
        enemies.add(enemy);
        this.change(this.level.withEnemies(enemies));
    }

    /** Takes back the last treasure or enemy. */
    public boolean removeLast(boolean enemy) {
        if (enemy) {
            if (this.level.foes().isEmpty()) return false;
            var rest = this.level.foes().subList(0, this.level.foes().size() - 1);
            this.change(this.level.withEnemies(List.copyOf(rest)));
        } else {
            if (this.level.coins().isEmpty()) return false;
            var rest = this.level.coins().subList(0, this.level.coins().size() - 1);
            this.change(this.level.withTreasures(List.copyOf(rest)));
        }
        return true;
    }

    private void replace(Placed next) {
        var old = this.selected;
        var objects = new ArrayList<>(this.level.objects());
        objects.replaceAll(object -> object == old ? next : object);
        this.change(this.level.withObjects(objects));
        this.selected = next;
    }

    private static Placed moved(Placed object, float[] place, float up) {
        var pos = object.pos();
        return object.withPos(round(pos[0] + place[0], pos[1] + up, pos[2] + place[1]));
    }

    private static double distance(Placed object, Position feet) {
        var middle =
                WonderlandBlocks.get(object.id()).map(Block::middle).orElseGet(() -> new float[3]);
        double yaw = Math.toRadians(object.rot() == null ? 0 : object.rot()[1]);
        double x = object.pos()[0] + middle[0] * Math.cos(yaw) + middle[2] * Math.sin(yaw);
        double z = object.pos()[2] - middle[0] * Math.sin(yaw) + middle[2] * Math.cos(yaw);
        double y = object.pos()[1] + middle[1];
        return Math.sqrt(
                Math.pow(x - feet.getX(), 2)
                        + Math.pow(y - feet.getY(), 2)
                        + Math.pow(z - feet.getZ(), 2));
    }

    /** Moves a place by a step ahead, up and to the right. */
    public static void shift(float[] pos, float yaw, float[] step) {
        var place = ahead(quarter(yaw), step[0], step[2]);
        pos[0] += place[0];
        pos[1] += step[1];
        pos[2] += place[1];
        round(pos);
    }

    static int quarter(float yaw) {
        return Math.floorMod(Math.round(yaw / 90), 4) * 90;
    }

    /** X and Z of a step forward and to the right for a view in one of the four directions. */
    private static float[] ahead(int yaw, float forward, float right) {
        return switch (yaw) {
            case 90 -> new float[] {forward, -right};
            case 180 -> new float[] {-right, -forward};
            case 270 -> new float[] {-forward, right};
            default -> new float[] {right, forward};
        };
    }

    public static float[] round(float... values) {
        for (int i = 0; i < values.length; i++) values[i] = Math.round(values[i] * 100) / 100f;
        return values;
    }
}
