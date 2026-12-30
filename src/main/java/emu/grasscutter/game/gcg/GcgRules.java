package emu.grasscutter.game.gcg;

import com.caoccao.javet.enums.V8AwaitMode;
import com.caoccao.javet.exceptions.JavetException;
import com.caoccao.javet.interop.*;
import com.caoccao.javet.values.reference.V8ValueObject;
import com.google.gson.*;
import emu.grasscutter.Grasscutter;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/**
 * The rules of the card game. They are written in JavaScript (resource {@code gcg/rules.js}, built
 * in {@code tools/card-game-rules}) and run in a script engine inside the server.
 *
 * <p>The engine starts with the first game, so a server without card games does not pay for it. It
 * may only be used by one thread: all games share one worker thread, and every method of {@link
 * Listener} is called on it.
 */
public final class GcgRules {
    /** How well the server plays its side. */
    public enum Skill {
        EASY,
        NORMAL,
        HARD
    }

    /** A deck: the characters and the cards; {@code noShuffle} keeps the cards in this order. */
    public record Deck(List<Integer> characters, List<Integer> cards, boolean noShuffle) {}

    /**
     * How a game differs from a normal duel.
     *
     * @param adventure the opponent has no dice; it announces its skills before every round
     * @param fixedHand nobody swaps cards at the start
     * @param dice what the player throws in turn, in the numbers of the rules; then it is random
     * @param extra what lies on the table at the start, for the player and the opponent; or empty
     * @param first the character that already stands in front for the player, or 0 for a free choice
     */
    public record Mode(boolean adventure, boolean fixedHand, List<List<Integer>> dice, List<Extra> extra, int first) {
        public static final Mode DUEL = new Mode(false, false, List.of(), List.of(), 0);
    }

    /**
     * What a special rule gives one side at the start.
     *
     * @param support cards in the support zone
     * @param status what every character carries
     * @param energy for every character
     * @param charged energy for single characters: [character, energy]
     * @param equip cards for single characters: [character, card]
     * @param immune characters that cannot be frozen or stunned
     */
    public record Extra(
            List<Integer> support,
            List<Integer> status,
            int energy,
            List<List<Integer>> charged,
            List<List<Integer>> equip,
            List<Integer> immune) {}

    /** What a game tells the server. Every method runs on the rules' own thread. */
    public interface Listener {
        /** The table changed; {@code data} holds the changes and the table as this side sees it. */
        void onNotify(int side, JsonObject data);

        /** This side has to decide, see {@link GcgMatch#answer}. */
        void onRequest(int side, JsonObject request);

        /** The opponent announces its skills: a list of [character, [skills]]. */
        default void onIntention(JsonArray plan) {}

        /** The opponent does what it announced: [character, skill]. */
        default void onIntentionDone(JsonArray used) {}

        /** The game is over; {@code winner} is 0, 1 or -1 for a draw. */
        void onEnd(int winner);

        /** The rules stopped with an error; the game cannot go on. */
        void onFailed(String error);
    }

    private interface Call<T> {
        T run(V8ValueObject api) throws Exception;
    }

    private static final Gson GSON = new Gson();
    private static final ExecutorService WORKER =
            Executors.newSingleThreadExecutor(
                    task -> {
                        var thread = new Thread(task, "Card game rules");
                        thread.setDaemon(true);
                        return thread;
                    });

    // Only touched by the worker thread.
    private static V8Runtime runtime;
    private static V8ValueObject api;
    private static int lastId;
    private static final Map<Integer, Listener> LISTENERS = new HashMap<>();

    private GcgRules() {}

    private static V8ValueObject api() throws IOException, JavetException {
        if (api != null) return api;
        try (var in = GcgRules.class.getResourceAsStream("/gcg/rules.js")) {
            if (in == null) throw new FileNotFoundException("gcg/rules.js is not in the jar");
            var code = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            var created = V8Host.getV8Instance().createV8Runtime();
            try {
                created.getExecutor(code).setResourceName("rules.js").executeVoid();
                api = created.getGlobalObject().get("gcg");
                runtime = created;
            } finally {
                if (runtime == null) created.close();
            }
            return api;
        }
    }

    /** The game version the rules are for, e.g. {@code v7.3.0}. */
    public static CompletableFuture<String> version() {
        return run(api -> api.invokeString("version"));
    }

    /**
     * Starts a game.
     *
     * @param watched the sides that players sit on; the server plays the others
     */
    public static CompletableFuture<GcgMatch> start(
            Deck first,
            Deck second,
            int seed,
            List<Integer> watched,
            Skill skill,
            Mode mode,
            Listener listener) {
        return run(
                api -> {
                    int id = ++lastId;
                    LISTENERS.put(id, listener);
                    try {
                        api.invokeVoid(
                                "start",
                                id,
                                GSON.toJson(List.of(first, second)),
                                seed,
                                GSON.toJson(watched),
                                skill.name().toLowerCase(Locale.ROOT),
                                GSON.toJson(mode));
                    } catch (JavetException error) {
                        LISTENERS.remove(id);
                        throw error;
                    }
                    return new GcgMatch(id);
                });
    }

    static CompletableFuture<Void> call(String method, Object... arguments) {
        return run(
                api -> {
                    api.invokeVoid(method, arguments);
                    return null;
                });
    }

    private static <T> CompletableFuture<T> run(Call<T> call) {
        var result = new CompletableFuture<T>();
        WORKER.execute(
                () -> {
                    try {
                        result.complete(call.run(api()));
                        runtime.await(V8AwaitMode.RunTillNoMoreTasks);
                        deliver();
                    } catch (Throwable error) {
                        // Also a missing native library: the server itself has to keep running.
                        if (!result.completeExceptionally(error)) {
                            Grasscutter.getLogger().error("Card game rules", error);
                        }
                    }
                });
        return result;
    }

    /** Hands everything the last call caused to the listeners. */
    private static void deliver() throws JavetException {
        for (var element : JsonParser.parseString(api.invokeString("take")).getAsJsonArray()) {
            var event = element.getAsJsonArray();
            int id = event.get(0).getAsInt();
            var listener = LISTENERS.get(id);
            if (listener == null) continue;
            int side = event.get(2).getAsInt();
            try {
                switch (event.get(1).getAsString()) {
                    case "notify" -> listener.onNotify(side, event.get(3).getAsJsonObject());
                    case "request" -> listener.onRequest(side, event.get(3).getAsJsonObject());
                    case "intention" -> listener.onIntention(event.get(3).getAsJsonArray());
                    case "intentionDone" ->
                            listener.onIntentionDone(event.get(3).getAsJsonArray());
                    case "end" -> {
                        LISTENERS.remove(id);
                        listener.onEnd(side);
                    }
                    default -> {
                        LISTENERS.remove(id);
                        listener.onFailed(event.get(3).getAsString());
                    }
                }
            } catch (RuntimeException error) {
                Grasscutter.getLogger().error("Card game {}", id, error);
            }
        }
    }
}
