package emu.grasscutter.game.gcg;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import emu.grasscutter.data.GameData;
import emu.grasscutter.net.proto.GCGDuelMessages.*;
import emu.grasscutter.net.proto.Uint32PairOuterClass.Uint32Pair;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.StreamSupport;

/**
 * The card table as one player sees it. It turns what the rules report into the messages of the
 * client, and what the client wants to do into an answer for the rules.
 *
 * <p>The rules number everything on the table themselves; the client gets its own numbers (guids).
 * The controllers of the client are 1 and 2, the sides of the rules 0 and 1.
 */
final class GcgTable {
    // Kinds of numbers on a card.
    static final int HP = 1, MAX_HP = 2, ENERGY = 4, MAX_ENERGY = 5, ROUNDS = 6, SHIELD = 7, LIFE = 8;
    static final int AURA = 8; // the aura of element n is number AURA + n
    static final int COUNTER = 16, NIGHTSOUL = 27, SPECIAL_ENERGY = 28, MAX_SPECIAL_ENERGY = 29;

    // The client counts the elements differently: cryo, hydro, pyro, electro, geo, dendro, anemo.
    private static final int[] ELEMENT = {0, 1, 2, 3, 4, 7, 5, 6, 8};
    // Index: cost of the rules (any, seven elements, same, energy, legend, special energy).
    private static final int[] COST = {10, 11, 12, 13, 14, 17, 15, 16, 3, 1, 19, 20};

    /** Where a card lies; the order is the one of the rules. */
    private enum Area {
        NONE(GCGZoneType.GCG_ZONE_TYPE_INVALID),
        CHARACTER(GCGZoneType.GCG_ZONE_TYPE_MODIFY),
        STATUS(GCGZoneType.GCG_ZONE_TYPE_ONSTAGE),
        SUMMON(GCGZoneType.GCG_ZONE_TYPE_SUMMON),
        SUPPORT(GCGZoneType.GCG_ZONE_TYPE_ASSIST),
        HAND(GCGZoneType.GCG_ZONE_TYPE_HAND),
        DECK(GCGZoneType.GCG_ZONE_TYPE_DECK);

        final GCGZoneType zone;

        Area(GCGZoneType zone) {
            this.zone = zone;
        }

        static Area of(JsonObject data, String name) {
            return values()[number(data, name)];
        }
    }

    private static final class Card {
        final int guid;
        final int controller;
        int id;
        String variable = "";
        final SortedMap<Integer, Integer> tokens = new TreeMap<>();

        Card(int guid, int controller) {
            this.guid = guid;
            this.controller = controller;
        }
    }

    private static final class Field {
        final List<Integer> characters = new ArrayList<>();
        final Map<Area, List<Integer>> areas = new EnumMap<>(Area.class);
        final Map<Integer, List<Integer>> attached = new LinkedHashMap<>();
        /** Every die keeps its place until the next roll; 0 is an empty place. */
        final List<Integer> dice = new ArrayList<>();

        int active;
        boolean passed;
        boolean legendUsed;

        Field() {
            for (var area : Area.values()) this.areas.put(area, new ArrayList<>());
        }

        List<Integer> area(Area area) {
            return this.areas.get(area);
        }
    }

    /** What a move of the client became: an answer for the rules or the reason why not. */
    record Move(JsonObject answer, int error) {}

    /** What the player did so far. */
    final GcgScore score = new GcgScore();

    private final int side;
    private final Map<Integer, Integer> guids = new HashMap<>();
    private final Map<Integer, Integer> entities = new HashMap<>();
    private final Map<Integer, Card> cards = new LinkedHashMap<>();
    private final Field[] fields = {new Field(), new Field()};
    private GCGPhaseType phase = GCGPhaseType.GCG_PHASE_TYPE_START;
    /** Before the first card both sides still have to sit down. */
    private Set<Integer> allowed = Set.of(1, 2);
    /** What the characters of the other side are going to do, by their number for the client. */
    private final Map<Integer, List<Integer>> intentions = new LinkedHashMap<>();
    private int round;
    /** The controller whose turn it is; in front of a round the one who begins it. */
    private int turn;
    private JsonObject request;
    private GCGCostReviseInfo costs = GCGCostReviseInfo.getDefaultInstance();
    /** The places of the dice the player paid with last. */
    private List<Integer> paid = List.of();

    private List<Integer> offered = List.of();

    GcgTable(int side) {
        this.side = side;
    }

    int controller() {
        return this.side + 1;
    }

    // --- reading the rules -----------------------------------------------------------------

    private static int number(JsonObject data, String name) {
        var value = data.get(name);
        return value == null || value.isJsonNull() ? 0 : value.getAsInt();
    }

    private static boolean flag(JsonObject data, String name) {
        var value = data.get(name);
        return value != null && !value.isJsonNull() && value.getAsBoolean();
    }

    private static String text(JsonObject data, String name) {
        var value = data.get(name);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }

    private static List<JsonObject> list(JsonObject data, String name) {
        var value = data.get(name);
        if (value == null || value.isJsonNull()) return List.of();
        return StreamSupport.stream(value.getAsJsonArray().spliterator(), false)
                .map(JsonElement::getAsJsonObject)
                .toList();
    }

    private static List<Integer> numbers(JsonObject data, String name) {
        var value = data.get(name);
        if (value == null || value.isJsonNull()) return List.of();
        return StreamSupport.stream(value.getAsJsonArray().spliterator(), false)
                .map(JsonElement::getAsInt)
                .toList();
    }

    private int guid(int entity) {
        return this.guids.computeIfAbsent(
                entity,
                id -> {
                    int guid = this.guids.size() + 1;
                    this.entities.put(guid, id);
                    return guid;
                });
    }

    private int guid(JsonObject data, String name) {
        int entity = number(data, name);
        return entity == 0 ? 0 : this.guid(entity);
    }

    private static int tokenOf(int cardId, String variable) {
        var data = GameData.getGcgCardDataMap().get(cardId);
        var shown = data == null || data.getTokenToShow() == null ? "" : data.getTokenToShow();
        return switch (shown) {
            case "GCG_TOKEN_LIFE" -> LIFE;
            case "GCG_TOKEN_ROUND_COUNT" -> ROUNDS;
            case "GCG_TOKEN_SHIELD" -> SHIELD;
            case "GCG_TOKEN_COUNTER" -> COUNTER;
            case "GCG_TOKEN_NYX_VALUE" -> NIGHTSOUL;
            default ->
                    switch (variable) {
                        case "duration" -> ROUNDS;
                        case "shield" -> SHIELD;
                        case "usage" -> LIFE;
                        default -> COUNTER;
                    };
        };
    }

    /** Reads a card of the rules; a hidden one has the definition 0. */
    private Card read(int who, JsonObject entity) {
        int guid = this.guid(entity, "id");
        var card = this.cards.computeIfAbsent(guid, id -> new Card(id, who + 1));
        if (card.controller != who + 1) {
            // Stolen: the client keeps the owner on the card.
            var moved = new Card(guid, who + 1);
            moved.id = card.id;
            moved.tokens.putAll(card.tokens);
            this.cards.put(guid, moved);
            card = moved;
        }
        int id = number(entity, "definitionId");
        card.id = id;
        card.variable = text(entity, "variableName");
        card.tokens.clear();
        if (id != 0 && !card.variable.isEmpty()) {
            card.tokens.put(tokenOf(id, card.variable), number(entity, "variableValue"));
        }
        return card;
    }

    private static void aura(Map<Integer, Integer> tokens, int aura) {
        for (int element = 1; element <= 7; element++) tokens.remove(AURA + element);
        for (int part = aura; part > 0; part >>= 4) tokens.put(AURA + ELEMENT[part & 15], 1);
    }

    private Card readCharacter(int who, JsonObject character) {
        int guid = this.guid(character, "id");
        var card = this.cards.computeIfAbsent(guid, id -> new Card(id, who + 1));
        card.id = number(character, "definitionId");
        card.tokens.clear();
        card.tokens.put(HP, number(character, "health"));
        card.tokens.put(MAX_HP, number(character, "maxHealth"));
        card.tokens.put(ENERGY, number(character, "energy"));
        // Two characters collect something of their own instead of energy.
        card.variable = text(character, "specialEnergyName");
        card.tokens.put(MAX_ENERGY, number(character, "maxEnergy"));
        aura(card.tokens, number(character, "aura"));
        return card;
    }

    /** Takes over the whole table, at the start of a game. */
    private void readState(JsonObject state) {
        this.round = number(state, "roundNumber");
        this.score.round = this.round;
        this.turn = number(state, "currentTurn") + 1;
        var players = list(state, "player");
        for (int who = 0; who < 2; who++) {
            var player = players.get(who);
            var field = this.fields[who];
            field.characters.clear();
            field.attached.clear();
            for (var character : list(player, "character")) {
                int guid = this.readCharacter(who, character).guid;
                field.characters.add(guid);
                field.attached.put(guid, this.readAll(who, list(character, "entity")));
            }
            field.areas.put(Area.HAND, this.readAll(who, list(player, "handCard")));
            field.areas.put(Area.DECK, this.readAll(who, list(player, "pileCard")));
            field.areas.put(Area.STATUS, this.readAll(who, list(player, "combatStatus")));
            field.areas.put(Area.SUMMON, this.readAll(who, list(player, "summon")));
            field.areas.put(Area.SUPPORT, this.readAll(who, list(player, "support")));
            field.active = this.guid(player, "activeCharacterId");
        }
    }

    private List<Integer> readAll(int who, List<JsonObject> entities) {
        var result = new ArrayList<Integer>();
        for (var entity : entities) result.add(this.read(who, entity).guid);
        return result;
    }

    /**
     * Compares the table with the one of the rules.
     *
     * @return what differs, empty if nothing does
     */
    List<String> differences(JsonObject state) {
        var result = new ArrayList<String>();
        var players = list(state, "player");
        for (int who = 0; who < 2; who++) {
            var player = players.get(who);
            var field = this.fields[who];
            compare(result, who + " active", this.guid(player, "activeCharacterId"), field.active);
            var characters = list(player, "character");
            compare(result, who + " characters", this.all(characters), field.characters);
            for (var character : characters) {
                int guid = this.guid(character, "id");
                compare(
                        result,
                        who + " attached to " + guid,
                        this.all(list(character, "entity")),
                        field.attached.get(guid));
                var card = this.cards.get(guid);
                var wanted = new TreeMap<Integer, Integer>();
                wanted.put(HP, number(character, "health"));
                wanted.put(MAX_HP, number(character, "maxHealth"));
                wanted.put(ENERGY, number(character, "energy"));
                wanted.put(MAX_ENERGY, number(character, "maxEnergy"));
                aura(wanted, number(character, "aura"));
                compare(result, who + " numbers of " + card.id, wanted, card.tokens);
                for (var entity : list(character, "entity")) this.compareCard(result, entity);
            }
            var areas = Map.of(
                    Area.HAND, "handCard",
                    Area.DECK, "pileCard",
                    Area.STATUS, "combatStatus",
                    Area.SUMMON, "summon",
                    Area.SUPPORT, "support");
            for (var area : areas.entrySet()) {
                var wanted = list(player, area.getValue());
                var have = field.area(area.getKey());
                if (area.getKey() == Area.DECK) {
                    // The client only shows how many there are.
                    compare(result, who + " deck", wanted.size(), have.size());
                    continue;
                }
                compare(result, who + " " + area.getKey(), this.all(wanted), have);
                for (var entity : wanted) this.compareCard(result, entity);
            }
            var dice = numbers(player, "dice").stream().map(die -> ELEMENT[die]).sorted().toList();
            var have = field.dice.stream().filter(die -> die != 0);
            if (who == this.side) compare(result, who + " dice", dice, have.sorted().toList());
        }
        return result;
    }

    private List<Integer> all(List<JsonObject> entities) {
        return entities.stream().map(entity -> this.guid(entity, "id")).toList();
    }

    private void compareCard(List<String> result, JsonObject entity) {
        int id = number(entity, "definitionId");
        if (id == 0) return;
        var card = this.cards.get(this.guid(entity, "id"));
        compare(result, "card " + this.guid(entity, "id"), id, card == null ? 0 : card.id);
        if (card == null || text(entity, "variableName").isEmpty()) return;
        int token = tokenOf(id, text(entity, "variableName"));
        compare(result, "number on " + id, number(entity, "variableValue"), card.tokens.get(token));
    }

    private static void compare(List<String> result, String what, Object wanted, Object have) {
        if (!wanted.equals(have)) result.add(what + ": " + have + " instead of " + wanted);
    }

    // --- the table for the client -----------------------------------------------------------

    /**
     * What a character is, in the numbers of the client. It looks for the target of a card by these: a
     * claymore needs a character with the tag of a claymore.
     */
    private static final Map<String, Integer> TAGS = new HashMap<>();

    static {
        tags(200, "WEAPON", "NONE", "SWORD", "CATALYST", "CLAYMORE", "BOW", "POLE");
        tags(300, "ELEMENT", "NONE", "CRYO", "HYDRO", "PYRO", "ELECTRO", "GEO", "DENDRO", "ANEMO");
        tags(401, "NATION", "MONDSTADT", "LIYUE", "INAZUMA", "SUMERU", "FONTAINE", "NATLAN");
        tags(501, "CAMP", "FATUI", "HILICHURL", "MONSTER", "KAIRAGI", "EREMITE", "SACREAD");
    }

    private static void tags(int first, String kind, String... names) {
        for (int i = 0; i < names.length; i++) {
            TAGS.put("GCG_TAG_" + kind + "_" + names[i], first + i);
        }
    }

    private GCGCard show(Card card) {
        var proto = GCGCard.newBuilder().setGuid(card.guid).setControllerId(card.controller);
        if (card.id == 0) return proto.build();
        var character = GameData.getGcgCharDataMap().get(card.id);
        var data = GameData.getGcgCardDataMap().get(card.id);
        var skills =
                character != null ? character.getSkillList() : data != null ? data.getSkillList() : null;
        if (skills != null) skills.stream().filter(id -> id > 0).forEach(proto::addSkillIdList);
        if (character != null && character.getTagList() != null) {
            character.getTagList().stream()
                    .map(TAGS::get)
                    .filter(Objects::nonNull)
                    .forEach(proto::addTagList);
        }
        card.tokens.forEach(
                (key, value) -> proto.addTokenList(GCGToken.newBuilder().setKey(key).setValue(value)));
        return proto.setId(card.id).setIsShow(true).build();
    }

    private GCGZone zone(Collection<Integer> cards) {
        return GCGZone.newBuilder().addAllCardList(cards).build();
    }

    /** The whole table, for a client that opens it. */
    GCGDuel.Builder duel() {
        var duel =
                GCGDuel.newBuilder()
                        .setControllerId(this.controller())
                        .setRound(this.round)
                        .setCurControllerId(this.turn)
                        .setCostRevise(this.costs)
                        .setPhase(
                                GCGPhase.newBuilder()
                                        .setPhaseType(this.phase)
                                        .putAllAllowControllerMap(this.allowedMap()));
        var ids = new LinkedHashSet<Integer>();
        for (var card : this.cards.values()) {
            duel.addCardList(this.show(card));
            if (card.id != 0) ids.add(card.id);
        }
        duel.addAllCardIdList(ids);
        this.intentions.forEach(
                (guid, skills) ->
                        duel.addIntentionList(
                                GCGPVEIntention.newBuilder()
                                        .setCardGuid(guid)
                                        .addAllSkillIdList(skills)));
        for (int who = 0; who < 2; who++) {
            var field = this.fields[who];
            var proto =
                    GCGPlayerField.newBuilder()
                            .setControllerId(who + 1)
                            .setCharacterZone(this.zone(field.characters))
                            .setHandZone(this.zone(field.area(Area.HAND)))
                            .setOnStageZone(this.zone(field.area(Area.STATUS)))
                            .setSummonZone(this.zone(field.area(Area.SUMMON)))
                            .setAssistZone(this.zone(field.area(Area.SUPPORT)))
                            .setDeckCardNum(field.area(Area.DECK).size())
                            .setOnStageCharacterGuid(
                                    field.active == 0 ? this.placed(who) : field.active)
                            .setIsPassed(field.passed)
                            .setIsLegendUsed(field.legendUsed)
                            .setDiceCount((int) field.dice.stream().filter(die -> die != 0).count());
            if (who == this.side) field.dice.forEach(proto::addDiceSideListValue);
            field.attached.forEach((guid, list) -> proto.putModifyZoneMap(guid, this.zone(list)));
            duel.addFieldList(proto);
        }
        return duel;
    }

    private Map<Integer, Integer> allowedMap() {
        var map = new TreeMap<Integer, Integer>();
        // The client wants to hear about both sides, also that one may not move.
        for (int controller = 1; controller <= 2; controller++) {
            map.put(controller, this.allowed.contains(controller) ? 1 : 0);
        }
        return map;
    }

    private List<Uint32Pair> allowedList() {
        return this.allowedMap().entrySet().stream()
                .map(
                        entry ->
                                Uint32Pair.newBuilder()
                                        .setKey(entry.getKey())
                                        .setValue(entry.getValue())
                                        .build())
                .toList();
    }

    // --- what happens on the table ----------------------------------------------------------

    /** Collects the messages of one step; a new kind of action starts a new pack. */
    private static final class Packs {
        final List<GCGMessagePack> done = new ArrayList<>();
        private GCGMessagePack.Builder open;

        /** Everything a skill does stays in one pack; the client loses the thread otherwise. */
        boolean skill;

        void begin(GCGActionType action, int controller) {
            if (this.skill) return;
            this.end();
            this.open =
                    GCGMessagePack.newBuilder().setActionType(action).setControllerId(controller);
        }

        void add(Consumer<GCGMessage.Builder> message) {
            if (this.open == null) this.begin(GCGActionType.GCG_ACTION_TYPE_SEND_MESSAGE, 0);
            var proto = GCGMessage.newBuilder();
            message.accept(proto);
            this.open.addMsgList(proto);
        }

        void end() {
            if (this.skill) return;
            if (this.open != null && this.open.getMsgListCount() > 0) this.done.add(this.open.build());
            this.open = null;
        }
    }

    /** Both sides sit at the table: the client ends its loading page and opens the game. */
    GCGMessagePack seated() {
        var packs = new Packs();
        this.phase(packs, this.phase, Set.of(), null);
        return packs.done.get(0);
    }

    /** The game goes from its start to dealing the cards. */
    List<GCGMessagePack> deal() {
        var packs = new Packs();
        this.phase(packs, GCGPhaseType.GCG_PHASE_TYPE_DRAW, Set.of(), null);
        return packs.done;
    }

    /** The side whose turn in the action phase the client was last told of. */
    private Set<Integer> acting = Set.of();

    private void phase(Packs packs, GCGPhaseType next, Set<Integer> allowed, GCGPhaseDetail detail) {
        var before = this.phase;
        var leaving = this.allowed;
        boolean same = leaving.equals(allowed);
        this.allowed = allowed;
        // The client takes over a changed controller at once, but shows whose turn it is only with the
        // phase, in order with the attacks before it.
        boolean passes =
                next == GCGPhaseType.GCG_PHASE_TYPE_MAIN
                        && !allowed.isEmpty()
                        && !allowed.equals(this.acting);
        if (passes) this.acting = allowed;
        if (before == next && detail == null && !passes) {
            if (same) return;
            packs.begin(GCGActionType.GCG_ACTION_TYPE_NONE, 0);
            packs.add(
                    m ->
                            m.setUpdateController(
                                    GCGMsgUpdateController.newBuilder()
                                            .addAllAllowControllerList(this.allowedList())));
            packs.end();
            if (next == GCGPhaseType.GCG_PHASE_TYPE_MAIN && !allowed.isEmpty()) {
                // A quick action: the same side goes on, which the teacher waits for, too.
                packs.begin(GCGActionType.GCG_ACTION_TYPE_NEXT_PHASE, 0);
                packs.add(m -> m.setPhaseContinue(GCGMsgPhaseContinue.getDefaultInstance()));
                packs.end();
            }
            return;
        }
        if (before == GCGPhaseType.GCG_PHASE_TYPE_DICE && !leaving.isEmpty()) {
            // The client only leaves this phase once the player's turn in it is over.
            this.allowed = Set.of();
            this.phaseChange(packs, before, before, null);
            this.allowed = allowed;
        }
        this.phase = next;
        this.phaseChange(packs, before, next, detail);
    }

    private void phaseChange(
            Packs packs, GCGPhaseType before, GCGPhaseType next, GCGPhaseDetail detail) {
        packs.begin(GCGActionType.GCG_ACTION_TYPE_NEXT_PHASE, 0);
        packs.add(
                m -> {
                    var change =
                            GCGMsgPhaseChange.newBuilder()
                                    .setBeforePhase(before)
                                    .setAfterPhase(next)
                                    .addAllAllowControllerList(this.allowedList());
                    if (detail != null) change.setDetail(detail);
                    m.setPhaseChange(change);
                });
        packs.end();
    }

    /**
     * Leads the client out of the player's first turn and back into it. In a lesson with a given first
     * character it shows the skill buttons, and the teacher's hint at them, only when it comes back.
     * With cards in hand the teacher speaks first, and nothing is missing.
     */
    List<GCGMessagePack> comeBack() {
        if (this.first == 0 || this.cameBack) return List.of();
        if (!this.fields[this.side].area(Area.HAND).isEmpty()) return List.of();
        this.cameBack = true;
        var packs = new Packs();
        var allowed = this.allowed;
        this.allowed = Set.of();
        this.phaseChange(
                packs, GCGPhaseType.GCG_PHASE_TYPE_MAIN, GCGPhaseType.GCG_PHASE_TYPE_MAIN, null);
        this.phaseChange(
                packs, GCGPhaseType.GCG_PHASE_TYPE_MAIN, GCGPhaseType.GCG_PHASE_TYPE_DIE, null);
        this.allowed = allowed;
        this.phaseChange(
                packs, GCGPhaseType.GCG_PHASE_TYPE_DIE, GCGPhaseType.GCG_PHASE_TYPE_MAIN, null);
        return packs.done;
    }

    private boolean cameBack;

    /** Cards drawn one after the other are drawn at once: only then the client shows the first hand. */
    static List<GCGMessagePack> together(List<GCGMessagePack> packs) {
        var result = new ArrayList<GCGMessagePack>();
        for (var pack : packs) {
            var last = result.isEmpty() ? null : result.get(result.size() - 1);
            if (last == null
                    || !isDraw(last)
                    || !isDraw(pack)
                    || last.getControllerId() != pack.getControllerId()) {
                result.add(pack);
                continue;
            }
            var both = last.toBuilder();
            int end = both.getMsgListCount() - 1;
            var move = both.getMsgList(end).getMoveCard().toBuilder();
            both.removeMsgList(end);
            for (var message : pack.getMsgListList()) {
                if (message.hasMoveCard()) {
                    move.addAllCardGuidList(message.getMoveCard().getCardGuidListList());
                } else both.addMsgList(message);
            }
            both.addMsgList(GCGMessage.newBuilder().setMoveCard(move));
            result.set(result.size() - 1, both.build());
        }
        return result;
    }

    /** Only new cards that come from the deck to the hand. */
    private static boolean isDraw(GCGMessagePack pack) {
        int count = pack.getMsgListCount();
        return pack.getActionType() == GCGActionType.GCG_ACTION_TYPE_DRAW
                && count > 0
                && pack.getMsgList(count - 1).hasMoveCard()
                && pack.getMsgListList().stream().filter(GCGMessage::hasMoveCard).count() == 1
                && pack.getMsgList(count - 1).getMoveCard().getFrom() == GCGZoneType.GCG_ZONE_TYPE_DECK
                && pack.getMsgList(count - 1).getMoveCard().getTo() == GCGZoneType.GCG_ZONE_TYPE_HAND;
    }

    private static JsonObject unwrap(JsonObject mutation) {
        return mutation.has("mutation") ? mutation.getAsJsonObject("mutation") : mutation;
    }

    private static final Set<String> LEADS_ON =
            Set.of("changePhase", "stepRound", "playerStatusChange");

    /** Takes over a change of the table and returns the messages for it. */
    List<GCGMessagePack> onNotify(JsonObject data) {
        if (data.has("state") && this.cards.isEmpty()) {
            this.readState(data.getAsJsonObject("state"));
            return List.of();
        }
        var packs = new Packs();
        var changes = new ArrayList<>(list(data, "mutation").stream().map(GcgTable::unwrap).toList());
        // The rules report the numbers first and then who caused them, the client wants to see the
        // skill first.
        var used =
                changes.stream()
                        .filter(change -> "skillUsed".equals(text(change, "$case")))
                        .findFirst()
                        .orElse(null);
        if (used != null) {
            changes.remove(used);
            this.useSkill(packs, used.getAsJsonObject("value"));
            packs.skill = true;
        }
        // What a skill leads to, like the end of the game, follows when the skill is over.
        var after = new ArrayList<JsonObject>();
        if (used != null) {
            changes.stream()
                    .filter(change -> LEADS_ON.contains(text(change, "$case")))
                    .forEach(after::add);
            changes.removeAll(after);
        }
        for (var change : changes) {
            this.apply(packs, text(change, "$case"), change.getAsJsonObject("value"));
        }
        if (used != null) {
            var value = used.getAsJsonObject("value");
            int skill = skillOf(value);
            if (skill != 0) {
                packs.add(
                        m ->
                                m.setUseSkillEnd(
                                        GCGMsgUseSkillEnd.newBuilder()
                                                .setCardGuid(this.guid(value, "callerId"))
                                                .setSkillId(skill)));
            }
            packs.skill = false;
            packs.end();
        }
        for (var change : after) {
            this.apply(packs, text(change, "$case"), change.getAsJsonObject("value"));
        }
        packs.end();
        return packs.done;
    }

    /** The client's number of a skill; the rules name the effects of a card after the card. */
    private static int skillOf(JsonObject used) {
        int id = number(used, "skillDefinitionId");
        if (GameData.getGcgSkillDataMap().containsKey(id)) return id;
        var card = GameData.getGcgCardDataMap().get(number(used, "callerDefinitionId"));
        if (card == null || card.getSkillList() == null) {
            return GameData.getGcgSkillDataMap().isEmpty() ? id : 0;
        }
        return card.getSkillList().stream().filter(skill -> skill > 0).findFirst().orElse(0);
    }

    private void useSkill(Packs packs, JsonObject used) {
        boolean chosen = number(used, "skillType") >= 2 && number(used, "skillType") <= 5;
        packs.begin(
                chosen
                        ? GCGActionType.GCG_ACTION_TYPE_ATTACK
                        : GCGActionType.GCG_ACTION_TYPE_TRIGGER_SKILL,
                number(used, "who") + 1);
        int skill = skillOf(used);
        if (skill == 0) return;
        if (chosen && number(used, "who") == this.side) this.score.useSkill(skill);
        packs.add(
                m ->
                        m.setUseSkill(
                                GCGMsgUseSkill.newBuilder()
                                        .setCardGuid(this.guid(used, "callerId"))
                                        .setSkillId(skill)));
    }

    private void apply(Packs packs, String kind, JsonObject value) {
        int who = number(value, "who");
        switch (kind) {
            case "changePhase" -> this.changePhase(packs, value);
            case "stepRound" -> {
                this.round++;
                this.score.round = this.round;
                for (var field : this.fields) field.passed = false;
                packs.add(
                        m -> m.setDuelDataChange(GCGMsgDuelDataChange.newBuilder().setRound(this.round)));
            }
            case "playerStatusChange" -> this.changeStatus(packs, who, number(value, "status"));
            case "switchActive" -> this.switchActive(packs, value);
            case "createCharacter" -> {
                var character = value.getAsJsonObject("character");
                var card = this.readCharacter(who, character);
                this.fields[who].characters.add(card.guid);
                this.fields[who].attached.put(
                        card.guid, this.readAll(who, list(character, "entity")));
                packs.add(m -> m.setNewCard(GCGMsgNewCard.newBuilder().setCard(this.show(card))));
                this.add(packs, who, GCGZoneType.GCG_ZONE_TYPE_CHARACTER, card.guid);
            }
            case "createEntity" -> this.createEntity(packs, value);
            case "removeEntity" -> this.removeEntity(packs, value);
            case "moveEntity" -> this.moveEntity(packs, value);
            case "modifyEntityVar" -> this.modifyVariable(packs, value);
            case "transformDefinition" -> this.transform(packs, value);
            case "resetDice" -> this.resetDice(packs, value);
            case "damage" -> {
                this.countReaction(value);
                this.damage(packs, value);
            }
            case "applyAura" -> this.countReaction(value);
            case "swapCharacterPosition" -> {
                var characters = this.fields[who].characters;
                Collections.swap(
                        characters,
                        characters.indexOf(this.guid(value, "character0Id")),
                        characters.indexOf(this.guid(value, "character1Id")));
                packs.add(
                        m ->
                                m.setFieldUpdate(
                                        GCGMsgFieldUpdate.newBuilder()
                                                .setControllerId(who + 1)
                                                .setCharacterZone(this.zone(characters))
                                                .setDeckCardNum(
                                                        this.fields[who].area(Area.DECK).size())));
            }
            case "setPlayerFlag" -> this.setFlag(packs, who, value);
            case "selectCardDone" -> {
                if (who != this.side || this.offered.isEmpty()) break;
                int id = number(value, "selectedDefinitionId");
                int chosen =
                        this.offered.stream()
                                .filter(guid -> this.cards.get(guid).id == id)
                                .findFirst()
                                .orElse(this.offered.get(0));
                this.offered.forEach(this.cards::remove);
                this.offered = List.of();
                packs.add(
                        m ->
                                m.setDiscoverEnd(
                                        GCGMsgDiscoverEnd.newBuilder()
                                                .setControllerId(who + 1)
                                                .setCardGuid(chosen)));
            }
            default -> {
                // The rest changes nothing the client shows.
            }
        }
    }

    private void changePhase(Packs packs, JsonObject value) {
        if (!flag(value, "hasChange")) return;
        var next =
                switch (number(value, "newPhase")) {
                    case 1 -> GCGPhaseType.GCG_PHASE_TYPE_ON_STAGE;
                    case 2 -> GCGPhaseType.GCG_PHASE_TYPE_DICE;
                    case 3 -> GCGPhaseType.GCG_PHASE_TYPE_PRE_MAIN;
                    case 4 -> GCGPhaseType.GCG_PHASE_TYPE_END;
                    default -> GCGPhaseType.GCG_PHASE_TYPE_FIN;
                };
        // Both sides choose their first character at the same time. The client counts rolling the dice as
        // the player's turn, too; the teacher of the lessons only speaks when it is.
        Set<Integer> allowed =
                switch (next) {
                    case GCG_PHASE_TYPE_ON_STAGE -> this.first == 0 ? Set.of(1, 2) : Set.of();
                    case GCG_PHASE_TYPE_DICE -> Set.of(this.controller());
                    default -> Set.of();
                };
        this.phase(packs, next, allowed, null);
    }

    private static List<Integer> sorted(List<Integer> dice) {
        return dice.stream().filter(die -> die != 0).sorted().toList();
    }

    /** The rules say who may do what; the client knows a phase for each of these. */
    private void changeStatus(Packs packs, int who, int status) {
        if (this.first != 0 && this.phase == GCGPhaseType.GCG_PHASE_TYPE_ON_STAGE) return;
        var next =
                switch (status) {
                    case 1 ->
                            this.phase == GCGPhaseType.GCG_PHASE_TYPE_ON_STAGE
                                    ? GCGPhaseType.GCG_PHASE_TYPE_ON_STAGE
                                    : GCGPhaseType.GCG_PHASE_TYPE_DIE;
                    case 2 -> GCGPhaseType.GCG_PHASE_TYPE_REDRAW;
                    case 3 -> GCGPhaseType.GCG_PHASE_TYPE_REROLL;
                    case 4 -> GCGPhaseType.GCG_PHASE_TYPE_MAIN;
                    case 5 -> null; // follows with the cards to choose from
                    default -> this.phase;
                };
        if (next == null) return;
        boolean chooses =
                next == GCGPhaseType.GCG_PHASE_TYPE_REDRAW || next == GCGPhaseType.GCG_PHASE_TYPE_REROLL;
        boolean later =
                this.phase == GCGPhaseType.GCG_PHASE_TYPE_MAIN
                        || this.phase == GCGPhaseType.GCG_PHASE_TYPE_END;
        // A card lets only the opponent throw again. The client would open that for the player, too, and
        // never close it.
        if (chooses && later && who != this.side) return;
        var allowed = new TreeSet<>(this.allowed);
        if (status == 0) allowed.remove(who + 1);
        else {
            if (next != this.phase || next == GCGPhaseType.GCG_PHASE_TYPE_MAIN) allowed.clear();
            if (next == GCGPhaseType.GCG_PHASE_TYPE_MAIN) this.turn = who + 1;
            allowed.add(who + 1);
            // Both sides swap cards and dice at the same time, whoever the rules name first.
            if (next != this.phase && chooses && !later) {
                allowed.add(this.controller());
            }
        }
        this.phase(packs, next, Set.copyOf(allowed), null);
    }

    private void switchActive(Packs packs, JsonObject value) {
        int who = number(value, "who");
        int guid = this.guid(value, "characterId");
        this.fields[who].active = guid;
        if (this.phase == GCGPhaseType.GCG_PHASE_TYPE_ON_STAGE && this.placed(who) == guid) return;
        int skill = number(value, "viaSkillDefinitionId");
        if (skill != 0 && GameData.getGcgSkillDataMap().containsKey(skill)) {
            packs.add(
                    m ->
                            m.setSelectOnStageByEffect(
                                    GCGMsgSelectOnStageByEffect.newBuilder()
                                            .setControllerId(who + 1)
                                            .setCardGuid(guid)
                                            .setSkillId(skill)));
            return;
        }
        boolean chosen = number(value, "fromAction") != 0;
        if (chosen) packs.begin(GCGActionType.GCG_ACTION_TYPE_SELECT_ONSTAGE, who + 1);
        packs.add(
                m ->
                        m.setSelectOnStage(
                                GCGMsgSelectOnStage.newBuilder()
                                        .setControllerId(who + 1)
                                        .setCardGuid(guid)
                                        .setReason(
                                                chosen
                                                        ? GCGReason.GCG_REASON_SELECT_ONSTAGE
                                                        : GCGReason.GCG_REASON_DEFAULT)));
    }

    private void add(Packs packs, int who, GCGZoneType zone, int guid) {
        packs.add(
                m ->
                        m.setAddCards(
                                GCGMsgAddCards.newBuilder()
                                        .setControllerId(who + 1)
                                        .setZone(zone)
                                        .setReason(GCGReason.GCG_REASON_EFFECT)
                                        .addCardGuidList(guid)));
    }

    private void attach(Packs packs, int who, int owner, int guid, GCGReason reason) {
        var list = this.fields[who].attached.computeIfAbsent(owner, id -> new ArrayList<>());
        list.add(guid);
        packs.add(
                m ->
                        m.setModifyAdd(
                                GCGMsgModifyAdd.newBuilder()
                                        .setControllerId(who + 1)
                                        .setOwnerCardGuid(owner)
                                        .setPos(list.size() - 1)
                                        .setReason(reason)
                                        .addCardGuidList(guid)));
    }

    /** Takes a card off its character; 0 if it lay on none. */
    private int detach(int who, int guid) {
        for (var entry : this.fields[who].attached.entrySet()) {
            if (entry.getValue().remove((Integer) guid)) return entry.getKey();
        }
        return 0;
    }

    private void update(Packs packs, Card card) {
        packs.add(m -> m.setCardUpdate(GCGMsgCardUpdate.newBuilder().setCard(this.show(card))));
    }

    private void createEntity(Packs packs, JsonObject value) {
        int who = number(value, "who");
        var area = Area.of(value, "where");
        var card = this.read(who, value.getAsJsonObject("entity"));
        packs.add(m -> m.setNewCard(GCGMsgNewCard.newBuilder().setCard(this.show(card))));
        if (area == Area.CHARACTER) {
            int owner = this.guid(value, "masterCharacterId");
            this.attach(packs, who, owner, card.guid, GCGReason.GCG_REASON_EFFECT);
            return;
        }
        this.fields[who].area(area).add(card.guid);
        this.add(packs, who, area.zone, card.guid);
    }

    private void removeEntity(Packs packs, JsonObject value) {
        int who = number(value, "who");
        var area = Area.of(value, "where");
        int reasonId = number(value, "reason");
        var reason =
                switch (reasonId) {
                    case 1, 5 -> GCGReason.GCG_REASON_PLAY_CARD;
                    case 2 -> GCGReason.GCG_REASON_REBOOT;
                    default -> GCGReason.GCG_REASON_EFFECT;
                };
        int guid = this.guid(value.getAsJsonObject("entity"), "id");
        if (area == Area.HAND && (reasonId == 1 || reasonId == 2 || reasonId == 5)) {
            packs.begin(
                    reasonId == 2
                            ? GCGActionType.GCG_ACTION_TYPE_REBOOT
                            : GCGActionType.GCG_ACTION_TYPE_PLAY_CARD,
                    who + 1);
            if (who == this.side && reasonId != 2) {
                this.score.played.add(number(value.getAsJsonObject("entity"), "definitionId"));
            }
            if (who != this.side && reasonId != 2) {
                this.update(packs, this.read(who, value.getAsJsonObject("entity")));
            }
        }
        if (area == Area.CHARACTER) {
            int owner = this.detach(who, guid);
            packs.add(
                    m ->
                            m.setModifyRemove(
                                    GCGMsgModifyRemove.newBuilder()
                                            .setControllerId(who + 1)
                                            .setOwnerCardGuid(owner)
                                            .setReason(reason)
                                            .addCardGuidList(guid)));
        } else {
            this.fields[who].area(area).remove((Integer) guid);
            packs.add(
                    m ->
                            m.setRemoveCards(
                                    GCGMsgRemoveCards.newBuilder()
                                            .setControllerId(who + 1)
                                            .setZone(area.zone)
                                            .setReason(reason)
                                            .addCardGuidList(guid)));
        }
        this.cards.remove(guid);
    }

    private void moveEntity(Packs packs, JsonObject value) {
        int from = number(value, "fromWho");
        int to = number(value, "toWho");
        var source = Area.of(value, "fromWhere");
        var target = Area.of(value, "toWhere");
        int reasonId = number(value, "reason");
        int guid = this.guid(value.getAsJsonObject("entity"), "id");

        int owner = source == Area.CHARACTER ? this.detach(from, guid) : 0;
        if (source != Area.CHARACTER) this.fields[from].area(source).remove((Integer) guid);
        var card = this.read(to, value.getAsJsonObject("entity"));

        boolean played = source == Area.HAND && (reasonId == 6 || reasonId == 7);
        if (reasonId == 2) packs.begin(GCGActionType.GCG_ACTION_TYPE_DRAW, to + 1);
        else if (played) {
            packs.begin(GCGActionType.GCG_ACTION_TYPE_PLAY_CARD, to + 1);
            if (from == this.side) this.score.played.add(card.id);
        }
        this.update(packs, card);
        if (owner != 0) {
            packs.add(
                    m ->
                            m.setModifyRemove(
                                    GCGMsgModifyRemove.newBuilder()
                                            .setControllerId(from + 1)
                                            .setOwnerCardGuid(owner)
                                            .setReason(GCGReason.GCG_REASON_EFFECT)
                                            .addCardGuidList(guid)));
        }
        var reason = played ? GCGReason.GCG_REASON_PLAY_CARD : GCGReason.GCG_REASON_EFFECT;
        if (from != to) {
            packs.add(
                    m ->
                            m.setRemoveCards(
                                    GCGMsgRemoveCards.newBuilder()
                                            .setControllerId(from + 1)
                                            .setZone(source.zone)
                                            .setReason(GCGReason.GCG_REASON_TRANSFER_TO_OPPONENT)
                                            .addCardGuidList(guid)));
        } else {
            packs.add(
                    m ->
                            m.setMoveCard(
                                    GCGMsgMoveCard.newBuilder()
                                            .setControllerId(to + 1)
                                            .setFrom(source.zone)
                                            .setTo(target.zone)
                                            .setReason(reason)
                                            .addCardGuidList(guid)));
        }
        if (target == Area.CHARACTER) {
            this.attach(packs, to, this.guid(value, "toMasterCharacterId"), guid, reason);
            return;
        }
        var list = this.fields[to].area(target);
        var index = value.get("targetIndex");
        if (index != null && !index.isJsonNull() && index.getAsInt() < list.size()) {
            list.add(Math.max(0, index.getAsInt()), guid);
        } else {
            list.add(guid);
        }
        if (from != to) this.add(packs, to, target.zone, guid);
    }

    private void token(Packs packs, Card card, int type, int after, GCGReason reason) {
        int before = card.tokens.getOrDefault(type, 0);
        if (before == after) return;
        if (after == 0 && type > AURA && type <= AURA + 7) card.tokens.remove(type);
        else card.tokens.put(type, after);
        packs.add(
                m ->
                        m.setTokenChange(
                                GCGMsgTokenChange.newBuilder()
                                        .setCardGuid(card.guid)
                                        .setTokenType(type)
                                        .setBefore(before)
                                        .setAfter(after)
                                        .setReason(reason)));
    }

    private void modifyVariable(Packs packs, JsonObject value) {
        var card = this.cards.get(this.guid(value, "entityId"));
        if (card == null || card.id == 0) return;
        int number = number(value, "variableValue");
        var name = text(value, "variableName");
        boolean character = this.fields[card.controller - 1].characters.contains(card.guid);
        if (!character) {
            if (!name.equals(card.variable)) return;
            this.token(packs, card, tokenOf(card.id, name), number, GCGReason.GCG_REASON_EFFECT);
            return;
        }
        // These characters have the usual energy as well, but nothing ever uses it.
        if (!card.variable.isEmpty() && (name.equals("energy") || name.equals("maxEnergy"))) return;
        switch (name) {
            case "health" ->
                    this.token(
                            packs,
                            card,
                            HP,
                            number,
                            number < card.tokens.getOrDefault(HP, 0)
                                    ? GCGReason.GCG_REASON_EFFECT_DAMAGE
                                    : GCGReason.GCG_REASON_EFFECT_HEAL);
            case "maxHealth" ->
                    this.token(packs, card, MAX_HP, number, GCGReason.GCG_REASON_EFFECT);
            case "energy" -> this.token(packs, card, ENERGY, number, GCGReason.GCG_REASON_ATTACK);
            case "maxEnergy" ->
                    this.token(packs, card, MAX_ENERGY, number, GCGReason.GCG_REASON_EFFECT);
            case "aura" -> {
                var wanted = new HashMap<Integer, Integer>();
                aura(wanted, number);
                for (int type = AURA + 1; type <= AURA + 7; type++) {
                    int after = wanted.getOrDefault(type, 0);
                    this.token(packs, card, type, after, GCGReason.GCG_REASON_EFFECT);
                }
            }
            case "alive" -> {
                if (number != 0) return;
                if (card.controller == this.controller()) this.score.defeated++;
                packs.add(
                        m ->
                                m.setCharDie(
                                        GCGMsgCharDie.newBuilder()
                                                .setCardGuid(card.guid)
                                                .setControllerId(card.controller)));
            }
            default -> {
                // The others are counters the rules keep for themselves.
                if (!name.isEmpty() && name.equals(card.variable)) {
                    this.token(packs, card, ENERGY, number, GCGReason.GCG_REASON_ATTACK);
                }
            }
        }
    }

    private void transform(Packs packs, JsonObject value) {
        var card = this.cards.get(this.guid(value, "entityId"));
        if (card == null) return;
        card.id = number(value, "newEntityDefinitionId");
        if (this.fields[card.controller - 1].characters.contains(card.guid)) {
            packs.add(m -> m.setCardHenshin(GCGMsgCardHenshin.newBuilder().setCard(this.show(card))));
        } else {
            this.update(packs, card);
        }
    }

    /** A reaction on a character of the other side counts for the player, whoever set it off. */
    private void countReaction(JsonObject value) {
        if (number(value, "reactionType") == 0) return;
        var target = this.cards.get(this.guid(value, "targetId"));
        if (target != null && target.controller != this.controller()) this.score.reactions++;
    }

    private void damage(Packs packs, JsonObject value) {
        int type = number(value, "damageType");
        if (type == 9) return; // healing: the number on the card says it all
        packs.add(
                m ->
                        m.setSkillResult(
                                GCGMsgSkillResult.newBuilder()
                                        .setSkillId(number(value, "sourceDefinitionId"))
                                        .setSrcCardGuid(this.guid(value, "sourceId"))
                                        .setTargetCardGuid(this.guid(value, "targetId"))
                                        .setDamage(number(value, "value"))
                                        .setBeforeHp(number(value, "oldHealth"))
                                        .setLastHp(number(value, "newHealth"))
                                        .setEffectElement(type >= 1 && type <= 7 ? ELEMENT[type] : 0)));
    }

    private void setFlag(Packs packs, int who, JsonObject value) {
        boolean on = flag(value, "flagValue");
        if (number(value, "flagName") == 2) {
            this.fields[who].legendUsed = on;
            packs.add(
                    m ->
                            m.setUseLegend(
                                    GCGMsgUseLegend.newBuilder()
                                            .setControllerId(who + 1)
                                            .setIsLegendUsed(on)));
            return;
        }
        this.fields[who].passed = on;
        if (!on) return;
        packs.begin(GCGActionType.GCG_ACTION_TYPE_PASS, who + 1);
        packs.add(m -> m.setPass(GCGMsgPass.newBuilder().setControllerId(who + 1)));
        packs.end();
    }

    private void resetDice(Packs packs, JsonObject value) {
        int who = number(value, "who");
        int reason = number(value, "reason");
        var dice = this.fields[who].dice;
        // The dice of the other side are hidden; only their number is known.
        boolean own = who == this.side;
        var wanted =
                new ArrayList<>(
                        numbers(value, "dice").stream()
                                .map(die -> own ? ELEMENT[die] : (Integer) 9)
                                .toList());
        if (reason == 1) {
            boolean again = this.phase == GCGPhaseType.GCG_PHASE_TYPE_REROLL;
            if (own && again && wanted.stream().sorted().toList().equals(sorted(dice))) return;
            if (own && again && this.paid.isEmpty()) {
                // The server chose for the player: the dice that are no longer there.
                var left = new ArrayList<>(wanted);
                var chosen = new ArrayList<Integer>();
                for (int place = 0; place < dice.size(); place++) {
                    if (!left.remove(dice.get(place))) chosen.add(place);
                }
                this.paid = chosen;
            }
            dice.clear();
            dice.addAll(wanted);
            packs.begin(
                    again ? GCGActionType.GCG_ACTION_TYPE_REROLL : GCGActionType.GCG_ACTION_TYPE_ROLL,
                    who + 1);
            packs.add(
                    m -> {
                        if (again) {
                            var roll = GCGMsgDiceReroll.newBuilder().setControllerId(who + 1);
                            if (own) wanted.forEach(roll::addDiceSideListValue);
                            if (own) roll.addAllSelectDiceIndexList(this.paid);
                            m.setDiceReroll(roll);
                        } else {
                            var roll =
                                    GCGMsgDiceRoll.newBuilder()
                                            .setControllerId(who + 1)
                                            .setDiceNum(wanted.size());
                            if (own) wanted.forEach(roll::addDiceSideListValue);
                            m.setDiceRoll(roll);
                        }
                    });
            packs.end();
            this.paid = List.of();
            return;
        }

        // Which dice are gone? First those the player paid with, then any of the same kind.
        var gone = new ArrayList<Integer>();
        var left = new ArrayList<>(wanted);
        for (int place = 0; place < dice.size(); place++) {
            if (dice.get(place) == 0 || own && this.paid.contains(place)) continue;
            if (!left.remove(dice.get(place))) gone.add(place);
        }
        if (own) {
            for (int place : this.paid) {
                if (place < dice.size() && dice.get(place) != 0 && !left.remove(dice.get(place))) {
                    gone.add(place);
                }
            }
        }
        this.paid = List.of();
        var before = new TreeMap<Integer, Integer>();
        for (int place : gone) {
            before.put(place, dice.get(place));
            dice.set(place, 0);
        }
        if (reason == 2 && left.isEmpty()) {
            if (gone.isEmpty()) return;
            packs.begin(GCGActionType.GCG_ACTION_TYPE_NONE, who + 1);
            packs.add(
                    m ->
                            m.setCostDice(
                                    GCGMsgCostDice.newBuilder()
                                            .setControllerId(who + 1)
                                            .setReason(GCGReason.GCG_REASON_COST)
                                            .addAllSelectDiceIndexList(gone)));
            return;
        }
        // Changed dice stay where they were, new ones take the first empty places.
        var after = new TreeMap<Integer, Integer>();
        var places = new ArrayDeque<>(gone);
        for (int place = 0; place < dice.size(); place++) {
            if (dice.get(place) == 0 && !gone.contains(place)) places.add(place);
        }
        for (int die : left) {
            Integer place = places.poll();
            if (place == null) {
                place = dice.size();
                dice.add(0);
            }
            dice.set(place, die);
            after.put(place, die);
        }
        for (int place : gone) after.putIfAbsent(place, 0);
        int change = left.size() - gone.size();
        if (change == 0 && after.isEmpty()) return;
        packs.add(
                m -> {
                    var add =
                            GCGMsgAddDice.newBuilder()
                                    .setControllerId(who + 1)
                                    .setChangeCount(change)
                                    .setReason(
                                            reason == 3
                                                    ? GCGReason.GCG_REASON_REBOOT
                                                    : GCGReason.GCG_REASON_EFFECT);
                    if (own) {
                        after.forEach(
                                (place, die) -> {
                                    add.putBeforeDiceMapValue(place, before.getOrDefault(place, 0));
                                    add.putDiceMapValue(place, die);
                                });
                    }
                    m.setAddDice(add);
                });
    }

    // --- announced skills --------------------------------------------------------------------

    List<GCGMessagePack> onIntention(JsonArray plan) {
        this.intentions.clear();
        var info = GCGMsgPVEIntentionInfo.newBuilder();
        for (var element : plan) {
            var entry = element.getAsJsonArray();
            int guid = this.guid(entry.get(0).getAsInt());
            var skills = new ArrayList<Integer>();
            for (var skill : entry.get(1).getAsJsonArray()) skills.add(skill.getAsInt());
            this.intentions.put(guid, skills);
            info.putIntentionMap(guid, intention(guid, skills));
        }
        var packs = new Packs();
        packs.add(m -> m.setPveIntentionInfo(info));
        packs.end();
        return packs.done;
    }

    List<GCGMessagePack> onIntentionDone(JsonArray used) {
        int guid = this.guid(used.get(0).getAsInt());
        var skills = this.intentions.get(guid);
        Integer skill = used.get(1).getAsInt();
        if (skills == null) return List.of();
        // Skills that were not possible any more are gone as well.
        int place = skills.indexOf(skill);
        if (place < 0) return List.of();
        var gone = List.copyOf(skills.subList(0, place + 1));
        skills.subList(0, place + 1).clear();
        var packs = new Packs();
        packs.add(
                m ->
                        m.setPveIntentionChange(
                                GCGMsgPVEIntentionChange.newBuilder()
                                        .setChangeType(
                                                GCGIntentionChangeType.GCG_INTENTION_CHANGE_TYPE_RM)
                                        .addChangeIntentionList(intention(guid, gone))));
        packs.end();
        return packs.done;
    }

    private static GCGMsgPVEIntention intention(int guid, List<Integer> skills) {
        return GCGMsgPVEIntention.newBuilder().setCardGuid(guid).addAllSkillIdList(skills).build();
    }

    // --- the player's turn -------------------------------------------------------------------

    /** The rules wait for this player. */
    List<GCGMessagePack> onRequest(JsonObject request) {
        this.request = request;
        var packs = new Packs();
        var value = request.getAsJsonObject("value");
        switch (text(request, "$case")) {
            case "action" -> {
                this.costs = this.costs(list(value, "action"));
                packs.begin(GCGActionType.GCG_ACTION_TYPE_NOTIFY_COST, 0);
                packs.add(
                        m ->
                                m.setCostRevise(
                                        GCGMsgCostRevise.newBuilder()
                                                .setControllerId(this.controller())
                                                .setCostRevise(this.costs)));
            }
            case "selectCard" -> {
                var guids = new ArrayList<Integer>();
                int next = -1_000_000 - this.guids.size();
                for (int id : numbers(value, "candidateDefinitionIds")) {
                    var card = new Card(this.guid(next--), this.controller());
                    card.id = id;
                    this.cards.put(card.guid, card);
                    guids.add(card.guid);
                    packs.add(m -> m.setNewCard(GCGMsgNewCard.newBuilder().setCard(this.show(card))));
                }
                this.offered = List.copyOf(guids);
                this.phase(
                        packs,
                        GCGPhaseType.GCG_PHASE_TYPE_DISCOVER,
                        Set.of(this.controller()),
                        GCGPhaseDetail.newBuilder()
                                .setDiscover(GCGDiscover.newBuilder().addAllGuidList(guids))
                                .build());
            }
            default -> {
                // The phase already says it.
            }
        }
        packs.end();
        return packs.done;
    }

    private static List<Uint32Pair> pairs(List<JsonObject> cost) {
        return cost.stream()
                .filter(part -> number(part, "count") > 0)
                .map(
                        part ->
                                Uint32Pair.newBuilder()
                                        .setKey(COST[number(part, "type")])
                                        .setValue(number(part, "count"))
                                        .build())
                .toList();
    }

    private GCGCostReviseInfo costs(List<JsonObject> actions) {
        var costs = GCGCostReviseInfo.newBuilder();
        var seen = new HashSet<String>();
        for (var action : actions) {
            var what = action.getAsJsonObject("action");
            var value = what.getAsJsonObject("value");
            var cost = pairs(list(action, "requiredCost"));
            int validity = number(action, "validity");
            // Also without the dice for it: the client itself shows that they are missing.
            boolean usable = validity == 0 || validity == 3;
            switch (text(what, "$case")) {
                case "useSkill" -> {
                    int skill = number(value, "skillDefinitionId");
                    if (usable && seen.add("usable" + skill)) costs.addCanUseSkillIdList(skill);
                    if (usable) costs.setIsCanAttack(true);
                    if (!seen.add("skill" + skill)) continue;
                    if (this.isCharacterSkill(skill)) {
                        costs.addAttackCostList(
                                GCGAttackCostInfo.newBuilder().setSkillId(skill).addAllCostList(cost));
                    } else {
                        costs.addVehicleCostList(
                                GCGVehicleCostInfo.newBuilder().setSkillId(skill).addAllCostList(cost));
                    }
                }
                case "switchActive" ->
                        costs.addSelectOnStageCostList(
                                GCGSelectOnStageCostInfo.newBuilder()
                                        .setCardGuid(this.guid(value, "characterId"))
                                        .addAllCostList(cost));
                case "playCard" -> {
                    int guid = this.guid(value, "cardId");
                    // The client looks for the kind of the card here, not for the one card in the hand.
                    int id = number(value, "cardDefinitionId");
                    if (usable && seen.add("usable card" + id)) costs.addCanUseHandCardIdList(id);
                    if (!seen.add("card" + guid)) continue;
                    costs.addPlayCardCostList(
                            emu.grasscutter.net.proto.GCGPlayCardCostInfoOuterClass.GCGPlayCardCostInfo
                                    .newBuilder()
                                    .setCardGuid(guid)
                                    .setCardId(id)
                                    .addAllCostList(cost));
                }
                default -> {
                    // Tuning and ending the round cost nothing.
                }
            }
        }
        return costs.build();
    }

    private boolean isCharacterSkill(int skill) {
        var active = this.cards.get(this.fields[this.side].active);
        var data = active == null ? null : GameData.getGcgCharDataMap().get(active.id);
        return data == null || data.getSkillList() == null || data.getSkillList().contains(skill);
    }

    /** Checks a move of the client against what the rules allow right now. */
    Move answer(GCGOperation operation) {
        if (this.request == null) return refuse(12003);
        var kind = text(this.request, "$case");
        var value = this.request.getAsJsonObject("value");
        var move =
                switch (operation.getOpCase()) {
                    case OP_REDRAW ->
                            kind.equals("switchHands")
                                    ? this.redraw(operation.getOpRedraw().getCardListList())
                                    : refuse(12004);
                    case OP_REROLL ->
                            kind.equals("rerollDice")
                                    ? this.reroll(operation.getOpReroll().getDiceIndexListList())
                                    : refuse(12004);
                    case OP_DISCOVER ->
                            kind.equals("selectCard")
                                    ? this.discover(operation.getOpDiscover().getCardGuid())
                                    : refuse(12004);
                    case OP_SELECT_ON_STAGE -> {
                        var select = operation.getOpSelectOnStage();
                        yield kind.equals("chooseActive")
                                ? this.chooseActive(value, select.getCardGuid())
                                : this.act(
                                        kind,
                                        value,
                                        "switchActive",
                                        a ->
                                                this.guid(a, "characterId")
                                                        == select.getCardGuid(),
                                        select.getCostDiceIndexListList(),
                                        12007);
                    }
                    case OP_ATTACK -> {
                        var attack = operation.getOpAttack();
                        yield this.skill(
                                kind,
                                value,
                                attack.getSkillId(),
                                attack.getTargetCardGuidListList(),
                                attack.getCostDiceIndexListList());
                    }
                    case OP_VEHICLE -> {
                        var vehicle = operation.getOpVehicle();
                        yield this.skill(
                                kind,
                                value,
                                vehicle.getSkillId(),
                                vehicle.getTargetCardGuidListList(),
                                vehicle.getCostDiceIndexListList());
                    }
                    case OP_PLAY_CARD -> {
                        var play = operation.getOpPlayCard();
                        var targets = new ArrayList<>(play.getTargetCardGuidListList());
                        if (play.getReplaceCardGuid() != 0
                                && !targets.contains(play.getReplaceCardGuid())) {
                            targets.add(play.getReplaceCardGuid());
                        }
                        var exact =
                                this.act(
                                        kind,
                                        value,
                                        "playCard",
                                        a ->
                                                this.guid(a, "cardId") == play.getCardGuid()
                                                        && this.targets(a).equals(targets),
                                        play.getCostDiceIndexListList(),
                                        12015);
                        // The client also names the character of a card that leaves no choice, such as
                        // the active one; for the rules such a card has no target.
                        yield exact.error() != 12015 || targets.isEmpty()
                                ? exact
                                : this.act(
                                        kind,
                                        value,
                                        "playCard",
                                        a ->
                                                this.guid(a, "cardId") == play.getCardGuid()
                                                        && this.targets(a).isEmpty(),
                                        play.getCostDiceIndexListList(),
                                        12015);
                    }
                    case OP_REBOOT -> {
                        var tune = operation.getOpReboot();
                        yield tune.getDiceIndexListCount() != 1 || tune.getCostCardGuidListCount() != 1
                                ? refuse(12017)
                                : this.act(
                                        kind,
                                        value,
                                        "elementalTuning",
                                        a ->
                                                this.guid(a, "removedCardId")
                                                        == tune.getCostCardGuidList(0),
                                        tune.getDiceIndexListList(),
                                        12018);
                    }
                    case OP_PASS ->
                            this.act(kind, value, "declareEnd", a -> true, List.of(), 12003);
                    default -> refuse(12001);
                };
        if (move.answer() != null) this.request = null;
        return move;
    }

    private static Move refuse(int error) {
        return new Move(null, error);
    }

    private static Move accept(String kind, JsonObject value) {
        var response = new JsonObject();
        response.addProperty("$case", kind);
        response.add("value", value);
        var answer = new JsonObject();
        answer.add("response", response);
        return new Move(answer, 0);
    }

    private static JsonArray array(Collection<Integer> numbers) {
        var array = new JsonArray();
        numbers.forEach(array::add);
        return array;
    }

    private Move redraw(List<Integer> guids) {
        var hand = this.fields[this.side].area(Area.HAND);
        if (!hand.containsAll(guids) || new HashSet<>(guids).size() != guids.size()) {
            return refuse(12005);
        }
        var value = new JsonObject();
        value.add("removedHandIds", array(guids.stream().map(this.entities::get).toList()));
        return accept("switchHands", value);
    }

    /** The dice at these places as the rules count them, or null if one of them is not there. */
    private List<Integer> dice(List<Integer> places) {
        var dice = this.fields[this.side].dice;
        if (new HashSet<>(places).size() != places.size()) return null;
        var result = new ArrayList<Integer>();
        for (int place : places) {
            if (place < 0 || place >= dice.size() || dice.get(place) == 0) return null;
            for (int die = 1; die < ELEMENT.length; die++) {
                if (ELEMENT[die] == dice.get(place)) result.add(die);
            }
        }
        return result;
    }

    private Move reroll(List<Integer> places) {
        var dice = this.dice(places);
        if (dice == null) return refuse(12006);
        this.paid = List.copyOf(places);
        var value = new JsonObject();
        value.add("diceToReroll", array(dice));
        return accept("rerollDice", value);
    }

    private Move discover(int guid) {
        if (!this.offered.contains(guid)) return refuse(12005);
        var value = new JsonObject();
        value.addProperty("selectedDefinitionId", this.cards.get(guid).id);
        return accept("selectCard", value);
    }

    /** The character a lesson starts with; the client does not ask for it. */
    int first;

    /**
     * The character that stands in front when the client opens the table, or 0. The client builds the
     * skill buttons from it; one that is only pushed forward later has none.
     */
    private int placed(int who) {
        if (this.first == 0) return 0;
        var characters = this.fields[who].characters;
        if (who != this.side) return characters.isEmpty() ? 0 : characters.get(0);
        return characters.stream()
                .filter(guid -> this.cards.get(guid).id == this.first)
                .findFirst()
                .orElse(0);
    }

    /** Chooses the first character if it is given; null if the player has to decide. */
    JsonObject chooseFirst() {
        if (this.first == 0 || this.phase != GCGPhaseType.GCG_PHASE_TYPE_ON_STAGE) return null;
        for (int guid : this.fields[this.side].characters) {
            if (this.cards.get(guid).id != this.first) continue;
            return this.answer(
                            GCGOperation.newBuilder()
                                    .setOpSelectOnStage(
                                            GCGOperationOnStageSelect.newBuilder().setCardGuid(guid))
                                    .build())
                    .answer();
        }
        return null;
    }

    private Move chooseActive(JsonObject request, int guid) {
        var entity = this.entities.get(guid);
        if (entity == null || !numbers(request, "candidateIds").contains(entity)) return refuse(12007);
        var value = new JsonObject();
        value.addProperty("activeCharacterId", entity);
        return accept("chooseActive", value);
    }

    private List<Integer> targets(JsonObject action) {
        return numbers(action, "targetIds").stream().map(this::guid).toList();
    }

    private Move skill(
            String kind, JsonObject value, int skill, List<Integer> targets, List<Integer> dice) {
        return this.act(
                kind,
                value,
                "useSkill",
                a -> {
                    if (number(a, "skillDefinitionId") != skill) return false;
                    var wanted = this.targets(a);
                    // Without a choice the client may still name who is hit.
                    return wanted.isEmpty() || wanted.equals(targets);
                },
                dice,
                12012);
    }

    private Move act(
            String kind,
            JsonObject request,
            String wanted,
            java.util.function.Predicate<JsonObject> same,
            List<Integer> places,
            int notFound) {
        if (!kind.equals("action")) return refuse(12004);
        var actions = list(request, "action");
        for (int index = 0; index < actions.size(); index++) {
            var action = actions.get(index);
            var what = action.getAsJsonObject("action");
            if (!text(what, "$case").equals(wanted) || !same.test(what.getAsJsonObject("value"))) {
                continue;
            }
            var dice = this.dice(places);
            if (dice == null) return refuse(12006);
            switch (number(action, "validity")) {
                case 0 -> {}
                case 2 -> {
                    return refuse(12015);
                }
                case 3 -> {
                    return refuse(12011);
                }
                case 4 -> {
                    return refuse(12014);
                }
                case 6 -> {
                    return refuse(12024);
                }
                default -> {
                    return refuse(12019);
                }
            }
            boolean fits =
                    wanted.equals("elementalTuning")
                            ? fitsTuning(what.getAsJsonObject("value"), dice)
                            : pays(list(action, "requiredCost"), dice);
            if (!fits) return refuse(wanted.equals("elementalTuning") ? 12017 : 12011);
            this.paid = List.copyOf(places);
            var value = new JsonObject();
            value.addProperty("chosenActionIndex", index);
            value.add("usedDice", array(dice));
            return accept("action", value);
        }
        return refuse(notFound);
    }

    private static boolean fitsTuning(JsonObject tuning, List<Integer> dice) {
        int die = dice.get(0);
        return flag(tuning, "allowTuningAnyDice") || die != 8 && die != number(tuning, "targetDice");
    }

    /** Whether these dice pay the cost exactly; 8 is the die that counts as every element. */
    static boolean pays(List<JsonObject> cost, List<Integer> dice) {
        var left = new ArrayList<>(dice);
        int any = 0;
        int same = 0;
        for (var part : cost) {
            int type = number(part, "type");
            int count = number(part, "count");
            if (type == 0) any += count;
            else if (type == 8) same += count;
            else if (type <= 7) {
                for (int i = 0; i < count; i++) {
                    if (!left.remove((Integer) type) && !left.remove((Integer) 8)) return false;
                }
            }
        }
        if (left.size() != any + same) return false;
        if (same == 0) return true;
        // The rest: "same" dice need one element, wildcards help out.
        int wild = Collections.frequency(left, 8);
        for (int element = 1; element <= 7; element++) {
            if (Collections.frequency(left, element) + wild >= same) return true;
        }
        return false;
    }

    /** Previews what the open moves would do. */
    GCGSkillPreviewNotify preview() {
        if (this.request == null || !"action".equals(text(this.request, "$case"))) return null;
        var notify =
                GCGSkillPreviewNotify.newBuilder()
                        .setControllerId(this.controller())
                        .setOnstageCardGuid(this.fields[this.side].active);
        for (var action : list(this.request.getAsJsonObject("value"), "action")) {
            var what = action.getAsJsonObject("action");
            var value = what.getAsJsonObject("value");
            var info = this.preview(list(action, "preview"));
            switch (text(what, "$case")) {
                case "useSkill" -> {
                    if (!this.targets(value).isEmpty()) continue;
                    notify.addSkillPreviewList(info.setSkillId(number(value, "skillDefinitionId")));
                }
                case "switchActive" ->
                        notify.addChangeOnstagePreviewList(
                                GCGChangeOnstageInfo.newBuilder()
                                        .setCardGuid(this.guid(value, "characterId"))
                                        .setIsQuick(flag(action, "isFast"))
                                        .setChangeOnstagePreviewInfo(info));
                case "playCard" -> {
                    var targets = this.targets(value);
                    notify.addPlayCardList(
                            GCGSkillPreviewPlayCardInfo.newBuilder()
                                    .setHandCardGuid(this.guid(value, "cardId"))
                                    .setTargetCardGuid(targets.isEmpty() ? 0 : targets.get(0))
                                    .setInfo(info));
                }
                default -> {
                    // Nothing to show.
                }
            }
        }
        return notify.build();
    }

    private GCGSkillPreviewInfo.Builder preview(List<JsonObject> changes) {
        var info = GCGSkillPreviewInfo.newBuilder();
        var tokens = new LinkedHashMap<Integer, GCGSkillPreviewTokenChangeInfo.Builder>();
        for (var entry : changes) {
            var change = unwrap(entry);
            var value = change.getAsJsonObject("value");
            if (!"modifyEntityVar".equals(text(change, "$case"))) continue;
            int guid = this.guid(value, "entityId");
            int before = number(value, "oldValue");
            int after = number(value, "variableValue");
            switch (text(value, "variableName")) {
                case "health" -> {
                    if (before == after) continue;
                    info.putHpInfoMap(
                            guid,
                            GCGSkillPreviewHpInfo.newBuilder()
                                    .setChangeType(
                                            after < before
                                                    ? GCGSkillHpChangeType.GCG_SKILL_HP_CHANGE_TYPE_DAMAGE
                                                    : GCGSkillHpChangeType.GCG_SKILL_HP_CHANGE_TYPE_HEAL)
                                    .setHpChangeValue(Math.abs(after - before))
                                    .build());
                }
                case "energy" -> {
                    if (before == after) continue;
                    tokens.computeIfAbsent(
                                    guid, id -> GCGSkillPreviewTokenChangeInfo.newBuilder())
                            .addTokenChangeList(
                                    GCGSkillPreviewTokenInfo.newBuilder()
                                            .setTokenType(ENERGY)
                                            .setBeforeValue(before)
                                            .setAfterValue(after));
                }
                default -> {
                    // Not shown.
                }
            }
        }
        tokens.forEach((guid, list) -> info.putCardTokenChangeMap(guid, list.build()));
        return info;
    }
}
