package emu.grasscutter.utils.logging;

import java.util.List;
import java.util.Locale;

/** Parts of the server whose development messages can be switched on their own. */
public enum LogArea {
    QUEST(List.of("game.quest."), List.of("Quest", "Talk")),
    COOP(List.of(), List.of("Multiplayer", "CandidateTeam", "Coop", "Mp")),
    TEAPOT(List.of("game.home."), List.of("Home", "Furniture", "Teapot")),
    COMBAT(
            List.of("game.ability.", "game.dps.", "game.entity.", "game.managers.energy."),
            List.of("Combat", "Ability", "EvtBeing")),
    DUNGEON(List.of("game.dungeons.", "game.tower."), List.of("Dungeon", "Tower")),
    WORLD(List.of("game.world."), List.of("Scene")),
    SCRIPTS(List.of("scripts."), List.of()),
    ITEMS(
            List.of("game.inventory.", "game.shop.", "game.gacha.", "game.drop.", "game.systems."),
            List.of("Item", "Shop", "Gacha", "Mail")),
    BATTLEPASS(List.of("game.battlepass."), List.of("BattlePass")),
    LOGIN(List.of("auth.", "server.http.", "server.dispatch."), List.of("Login", "Token")),
    DATABASE(List.of("database."), List.of()),
    /** Network packets; handled by the packet logger, not by class. */
    PACKETS(List.of(), List.of());

    private static final String ROOT = "emu.grasscutter.";

    private final List<String> packages;
    private final List<String> words;

    LogArea(List<String> packages, List<String> words) {
        this.packages = packages;
        this.words = words;
    }

    public String label() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Whether a class belongs to this area, by its package or, for packets, by its name. */
    public boolean covers(String className) {
        if (!className.startsWith(ROOT)) return false;
        String path = className.substring(ROOT.length());
        for (String prefix : packages) {
            if (path.startsWith(prefix)) return true;
        }
        String simple = path.substring(path.lastIndexOf('.') + 1);
        for (String word : words) {
            if (simple.contains(word)) return true;
        }
        return false;
    }

    /** The area with this name, or null. */
    public static LogArea byName(String name) {
        if (name == null) return null;
        for (var area : values()) {
            if (area.label().equals(name.strip().toLowerCase(Locale.ROOT))) return area;
        }
        return null;
    }
}
