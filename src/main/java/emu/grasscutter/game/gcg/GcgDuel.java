package emu.grasscutter.game.gcg;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.protobuf.MessageLite;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.GCGDuelMessages.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * One card game between a player and the server, from the first card to the result.
 *
 * <p>The rules report on their own thread and the player's messages come in on another one, so
 * every method locks the duel. The rules never wait for the duel, so that cannot block.
 */
final class GcgDuel implements GcgRules.Listener {
    static final int NOT_RUNNING = 12002, NOT_ALLOWED = 12003;

    /** The moves the client can be asked for; the server makes all others. */
    private static final Set<String> ASKED =
            Set.of("switchHands", "chooseActive", "rerollDice", "action", "selectCard");

    private static final long HEARTBEAT = 10_000;

    /** The game begins this long after the client began to lay the table, at the latest. */
    private static final long LOADED = 1_000;

    /** How long a client may take to lay the table before the game is over. */
    private static final long LOST = 25_000;

    /** Where the messages of the duel go. */
    interface Client {
        void send(int opcode, MessageLite message);

        /** The game is over; {@code winner} is a controller or 0 for a draw. */
        void onEnd(int winner, GCGEndReason reason);

        /** The rules cannot go on with this game. */
        void onFailed(String error);
    }

    private static final int SIDE = 0;

    private final int gameId;
    private final GCGGameBusinessType business;
    private final List<GCGControllerShowInfo> players;
    private final Client client;
    private final GcgTable table = new GcgTable(SIDE);
    private final CompletableFuture<GcgMatch> match = new CompletableFuture<>();
    private final List<GCGMessagePack> held = new ArrayList<>();

    /** The table before the first card, and the step that follows once the client is prepared. */
    private GCGDuel opening;

    private GCGMessagePack seated;
    /** The player's turn begins; the client learns it together with what a move costs. */
    private GCGMessagePack turn;
    private boolean sitting;
    private GCGSkillPreviewNotify preview;
    private int serverSeq = 1;
    private int operationSeq;
    private long nextHeartbeat;
    /** When the client began to lay the table; 0 before and after that. */
    private long preparing;
    /** The client asked for the table before it was laid. */
    private boolean asked;
    /** The client shows the table and takes messages. */
    private boolean open;
    /** The rules wait for a move of the player. */
    private boolean waiting;
    /** The server plays the player's cards, one move at a time. */
    private boolean auto;
    /** Until when the client is busy showing what happened. */
    private long showing;
    private boolean gaveUp;
    private boolean ended;
    private Runnable result;

    /**
     * @param players how the two sides are shown
     */
    GcgDuel(
            int gameId,
            GCGGameBusinessType business,
            List<GCGControllerShowInfo> players,
            Client client) {
        this.gameId = gameId;
        this.business = business;
        this.players = players;
        this.client = client;
    }

    /** Deals the cards. The future fails if the rules do not know one of them. */
    CompletableFuture<GcgMatch> start(
            GcgRules.Deck own,
            GcgRules.Deck other,
            int seed,
            GcgRules.Skill skill,
            GcgRules.Mode mode) {
        this.table.first = mode.first();
        var started = GcgRules.start(own, other, seed, List.of(SIDE), skill, mode, this);
        started.whenComplete(
                (game, error) -> {
                    if (error == null) this.match.complete(game);
                    else this.match.completeExceptionally(error);
                });
        return started;
    }

    // --- the rules -------------------------------------------------------------------------

    @Override
    public synchronized void onNotify(int side, JsonObject data) {
        var packs = this.table.onNotify(data);
        if (this.opening == null) {
            this.opening = this.describe();
            this.seated = this.table.seated();
            this.held.addAll(this.table.deal());
            if (this.asked) this.sendTable(this.opening);
        }
        this.send(packs);
    }

    @Override
    public synchronized void onRequest(int side, JsonObject request) {
        if (!ASKED.contains(request.get("$case").getAsString())) {
            this.match.thenAccept(game -> game.answer(SIDE, null));
            return;
        }
        var packs = this.table.onRequest(request);
        var first = this.table.chooseFirst();
        if (first != null) {
            this.send(packs);
            this.match.thenAccept(game -> game.answer(SIDE, first));
            return;
        }
        this.thinking = request.get("$case").getAsString().equals("action") ? THINKING : GLANCE;
        this.waiting = true;
        this.preview = this.table.preview();
        if (this.turn != null) {
            // A lesson may point at a skill the moment the turn begins, so its costs come first.
            var turn = this.turn;
            this.turn = null;
            var all = new ArrayList<>(packs);
            all.add(turn);
            all.addAll(this.table.comeBack());
            all.addAll(packs);
            packs = all;
            this.sendPreview();
        }
        this.send(packs);
        this.sendPreview();
    }

    @Override
    public synchronized void onIntention(JsonArray plan) {
        this.send(this.table.onIntention(plan));
    }

    @Override
    public synchronized void onIntentionDone(JsonArray used) {
        this.send(this.table.onIntentionDone(used));
    }

    @Override
    public synchronized void onEnd(int winner) {
        this.ended = true;
        this.waiting = false;
        int controller = winner + 1;
        var reason =
                this.gaveUp
                        ? GCGEndReason.GCG_END_REASON_SURRENDER
                        : winner < 0
                                ? GCGEndReason.GCG_END_REASON_ROUND_LIMIT
                                : GCGEndReason.GCG_END_REASON_DIE;
        this.send(
                List.of(
                        GCGMessagePack.newBuilder()
                                .setActionType(GCGActionType.GCG_ACTION_TYPE_GAME_OVER)
                                .addMsgList(
                                        GCGMessage.newBuilder()
                                                .setGameOver(
                                                        GCGMsgGameOver.newBuilder()
                                                                .setWinControllerId(controller)
                                                                .setEndReason(reason)))
                                .build()));
        this.result = () -> this.client.onEnd(controller, reason);
        this.report();
    }

    @Override
    public synchronized void onFailed(String error) {
        this.ended = true;
        this.waiting = false;
        this.client.onFailed(error);
    }

    // --- the client ------------------------------------------------------------------------

    /** The client wants to see the table. It may ask again when it had to load it anew. */
    synchronized void ask() {
        this.asked = true;
        if (this.opening == null) return;
        if (!this.open) {
            // What happened since is still held back and follows when the client is ready.
            this.sendTable(this.opening);
            return;
        }
        this.held.clear();
        this.turn = null;
        this.open = false;
        this.opening = this.describe();
        this.sendTable(this.opening);
    }

    /** The client begins to lay the table. */
    synchronized void prepare(long now) {
        this.client.send(
                PacketOpcodes.GCGDuelPrepareRsp, GCGDuelPrepareRsp.getDefaultInstance());
        if (this.preparing == 0) this.preparing = now;
        this.sit();
        // It repeats this request for as long as it loads.
        if (now > this.preparing + LOST && !this.ended) {
            this.giveUp();
            this.client.onFailed("the client never showed the table");
        }
    }

    /** The client loads until both sides are done with the start, and opens the table then. */
    private void sit() {
        if (this.sitting || this.opening == null) return;
        this.sitting = true;
        this.client.send(
                PacketOpcodes.GCGMessagePackNotify,
                GCGMessagePackNotify.newBuilder()
                        .setServerSeq(++this.serverSeq)
                        .addMsgPackList(this.seated)
                        .build());
        this.opening =
                this.opening.toBuilder()
                        .setServerSeq(this.serverSeq)
                        .setPhase(
                                this.opening.getPhase().toBuilder()
                                        .putAllowControllerMap(1, 0)
                                        .putAllowControllerMap(2, 0))
                        .build();
    }

    /** The client shows the table: everything that happened in the meantime can follow. */
    synchronized void ready() {
        this.client.send(
                PacketOpcodes.GCGInitFinishRsp, GCGInitFinishRsp.getDefaultInstance());
        this.begin();
    }

    private void begin() {
        if (this.open) return;
        this.sit();
        this.open = true;
        var packs = List.copyOf(this.held);
        this.held.clear();
        this.send(packs);
        this.sendPreview();
        this.report();
    }

    synchronized void operate(GCGOperationReq request) {
        int error = this.move(request.getOp());
        this.client.send(
                PacketOpcodes.GCGOperationRsp,
                GCGOperationRsp.newBuilder()
                        .setOpSeq(request.getOpSeq())
                        .setRetcode(error)
                        .build());
        if (error == 0) this.operationSeq = request.getOpSeq();
    }

    private int move(GCGOperation operation) {
        if (this.ended) return NOT_RUNNING;
        if (operation.hasOpSurrender()) {
            this.giveUp();
            return 0;
        }
        if (!this.waiting) return NOT_ALLOWED;
        var move = this.table.answer(operation);
        if (move.answer() == null) return move.error();
        this.waiting = false;
        this.preview = null;
        this.match.thenAccept(game -> game.answer(SIDE, move.answer()));
        return 0;
    }

    synchronized void giveUp() {
        if (this.ended || this.gaveUp) return;
        this.gaveUp = true;
        this.waiting = false;
        this.match.thenAccept(game -> game.giveUp(SIDE));
    }

    /** The other side gives up. */
    synchronized void win() {
        if (this.ended || this.gaveUp) return;
        this.match.thenAccept(game -> game.giveUp(1 - SIDE));
    }

    /** Lets the server play the player's cards, or gives them back. */
    synchronized void setAuto(boolean on) {
        this.auto = on;
    }

    /** What a player needs to look at a move and decide on the next one. */
    private static final long THINKING = 1500;

    /** The same for swapping cards and throwing dice again, where nothing happened on the table. */
    private static final long GLANCE = 300;

    private long thinking = THINKING;

    /** About how long the client shows a step, measured in the game. */
    private static long shown(GCGMessagePack pack) {
        long time = 0;
        for (var message : pack.getMsgListList()) {
            time +=
                    switch (message.getMessageCase()) {
                        case USE_SKILL -> 3500;
                        case DICE_ROLL, DICE_REROLL -> 3500;
                        case PHASE_CHANGE -> 2000;
                        case MOVE_CARD, SELECT_ON_STAGE -> 1200;
                        default -> 0;
                    };
        }
        return time;
    }

    /** Makes the player's move when the client has shown everything before it. */
    private void playOn(long now) {
        if (!this.auto || !this.open || !this.waiting || this.ended) return;
        if (now < this.showing + this.thinking) return;
        this.waiting = false;
        this.preview = null;
        this.match.thenAccept(game -> game.answer(SIDE, null));
    }

    synchronized GcgScore score() {
        return this.table.score;
    }

    synchronized boolean isEnded() {
        return this.ended;
    }

    synchronized void onTick(long now) {
        this.playOn(now);
        if (this.preparing != 0 && now > this.preparing + LOADED) this.begin();
        if (!this.open || this.ended || now < this.nextHeartbeat) return;
        this.nextHeartbeat = now + HEARTBEAT;
        this.client.send(
                PacketOpcodes.GCGHeartBeatNotify,
                GCGHeartBeatNotify.newBuilder().setServerSeq(this.serverSeq).build());
    }

    // --- messages --------------------------------------------------------------------------

    private GCGDuel describe() {
        return this.table
                .duel()
                .setGameId(this.gameId)
                .setBusinessType(this.business)
                .setServerSeq(this.serverSeq)
                .setOperationSeq(this.operationSeq)
                .addAllShowInfoList(this.players)
                .build();
    }

    private void sendTable(GCGDuel duel) {
        this.client.send(
                PacketOpcodes.GCGAskDuelRsp, GCGAskDuelRsp.newBuilder().setDuel(duel).build());
    }

    private void send(List<GCGMessagePack> packs) {
        if (packs.isEmpty()) return;
        if (!this.open) {
            this.held.addAll(packs);
            return;
        }
        if (this.turn != null) {
            // Nobody asked the player: the rules went on by themselves.
            packs = new ArrayList<>(packs);
            packs.add(0, this.turn);
            this.turn = null;
        }
        if (!this.waiting && beginsTurn(packs.get(packs.size() - 1))) {
            this.turn = packs.get(packs.size() - 1);
            packs = packs.subList(0, packs.size() - 1);
            if (packs.isEmpty()) return;
        }
        this.push(packs);
    }

    private static boolean beginsTurn(GCGMessagePack pack) {
        if (pack.getMsgListList().stream().anyMatch(GCGMessage::hasPhaseContinue)) return true;
        return pack.getMsgListList().stream()
                .map(GCGMessage::getPhaseChange)
                .anyMatch(
                        change ->
                                change.getAfterPhase() == GCGPhaseType.GCG_PHASE_TYPE_MAIN
                                        && change.getAllowControllerListList().stream()
                                                .anyMatch(
                                                        pair ->
                                                                pair.getKey() == SIDE + 1
                                                                        && pair.getValue() == 1));
    }

    private void push(List<GCGMessagePack> packs) {
        this.showing = Math.max(this.showing, System.currentTimeMillis());
        for (var pack : packs) this.showing += shown(pack);
        this.client.send(
                PacketOpcodes.GCGMessagePackNotify,
                GCGMessagePackNotify.newBuilder()
                        .setServerSeq(++this.serverSeq)
                        .addAllMsgPackList(GcgTable.together(packs))
                        .build());
    }

    private void sendPreview() {
        if (!this.open || !this.waiting || this.preview == null) return;
        this.client.send(PacketOpcodes.GCGSkillPreviewNotify, this.preview);
    }

    /** The result comes after the last card, so it waits for a client that is still loading. */
    private void report() {
        if (!this.open || this.result == null) return;
        var report = this.result;
        this.result = null;
        report.run();
    }
}
