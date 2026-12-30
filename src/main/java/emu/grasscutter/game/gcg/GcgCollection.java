package emu.grasscutter.game.gcg;

import com.google.protobuf.MessageLite;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.ItemData;
import emu.grasscutter.data.excels.gcg.*;
import emu.grasscutter.game.gcg.GcgRecord.CardDeck;
import emu.grasscutter.game.inventory.GameItem;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.*;
import emu.grasscutter.game.props.ItemUseAction.ItemUseGainGcg;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GCGDuelMessages.*;
import emu.grasscutter.net.proto.ItemParamOuterClass.ItemParam;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.Uint32PairOuterClass.Uint32Pair;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

/** The cards, decks and levels of the players of the card game. */
public final class GcgCollection {
    /** The deck every player starts with. */
    static final int STARTING_DECK = 1;

    static final int CHARACTERS = 3, CARDS = 30;

    /** The look every card, card back and table has from the start. */
    private static final int USUAL = 0;

    /** Conditions of goods up to this number are card levels, others the numbers of quest steps. */
    private static final int MAX_LEVEL_CONDITION = 100;

    private static final String ONCE_PER_DECK = "GCG_TAG_LEGEND";
    private static final int NAME_LENGTH = 50;

    private GcgCollection() {}

    // --- the record ------------------------------------------------------------------------

    /** What the player owns; the returned record is a copy. */
    static GcgRecord of(Player player) {
        var saved = player.getGcgRecord();
        return saved == null ? starter() : saved.copy();
    }

    static GcgRecord starter() {
        var record = new GcgRecord();
        var start = GameData.getGcgDeckDataMap().get(STARTING_DECK);
        if (start == null) return record;
        var deck = new CardDeck();
        deck.id = 1;
        deck.characters.addAll(start.getCharacterList());
        deck.cards.addAll(start.getCardList());
        deck.characters.forEach(card -> record.cards.merge(card, 1, Integer::sum));
        deck.cards.forEach(card -> record.cards.merge(card, 1, Integer::sum));
        record.decks.add(deck);
        return record;
    }

    static void change(Player player, Consumer<GcgRecord> change) {
        synchronized (player) {
            var record = of(player);
            change.accept(record);
            player.setGcgRecord(record);
        }
    }

    // --- cards -----------------------------------------------------------------------------

    static boolean isCharacter(int card) {
        return GameData.getGcgCharDataMap().containsKey(card);
    }

    /** How often a card may be in one deck, which is also how many of it can be owned. */
    static int limit(int card) {
        if (isCharacter(card)) return 1;
        var data = GameData.getGcgCardDataMap().get(card);
        return data != null && data.getTagList() != null && data.getTagList().contains(ONCE_PER_DECK)
                ? 1
                : 2;
    }

    /** The card an item stands for, or 0. */
    public static int cardOf(ItemData item) {
        if (item.getItemUseActions() == null) return 0;
        for (var action : item.getItemUseActions()) {
            if (action instanceof ItemUseGainGcg gain
                    && gain.getItemUseOp() == ItemUseOp.ITEM_USE_GAIN_GCG_CARD) return gain.getI();
        }
        return 0;
    }

    /** Gives a card; more than fit into a deck are not kept. */
    public static void addCard(Player player, int card, int count) {
        if (!GameData.getGcgDeckCardDataMap().containsKey(card)) return;
        int before = of(player).cards.getOrDefault(card, 0);
        int now = Math.min(limit(card), before + count);
        if (now <= before) return;
        change(player, record -> record.cards.put(card, now));
        send(
                player,
                PacketOpcodes.GCGDSCardNumChangeNotify,
                GCGDSCardNumChangeNotify.newBuilder().setCardId(card).setNum(now).build());
        tellValidity(player);
    }

    /** Gives every card that can be in a deck, as often as it can be. */
    public static void addAllCards(Player player) {
        change(
                player,
                record ->
                        GameData.getGcgDeckCardDataMap()
                                .keySet()
                                .forEach(card -> record.cards.put((int) card, limit(card))));
        sendAll(player);
    }

    /** Gives another look for a card; it is known by its item. */
    public static void addFace(Player player, int item) {
        var face = faceOf(item);
        if (face == null || of(player).faces.contains(item)) return;
        change(player, record -> record.faces.add(item));
        send(
                player,
                PacketOpcodes.GCGDSCardFaceUnlockNotify,
                GCGDSCardFaceUnlockNotify.newBuilder()
                        .setCardId(face.getCardId())
                        .setFaceType(typeOf(face))
                        .build());
    }

    private static GcgCardFaceData faceOf(int item) {
        return GameData.getGcgCardFaceDataMap().values().stream()
                .filter(face -> face.getItemId() == item)
                .findFirst()
                .orElse(null);
    }

    private static int typeOf(GcgCardFaceData face) {
        return "GCG_CARD_FACE_GOLD".equals(face.getCardFaceType()) ? 1 : 2;
    }

    /** The looks a player owns: card -> their numbers. */
    private static Map<Integer, List<Integer>> looksOf(GcgRecord record) {
        var looks = new HashMap<Integer, List<Integer>>();
        if (record.faces.isEmpty()) return looks;
        for (var face : GameData.getGcgCardFaceDataMap().values()) {
            if (!record.faces.contains(face.getItemId())) continue;
            looks.computeIfAbsent(face.getCardId(), card -> new ArrayList<>(List.of(USUAL)))
                    .add(typeOf(face));
        }
        return looks;
    }

    public static void changeFace(Player player, int card, int type) {
        int error = 0;
        if (type != USUAL && !looksOf(of(player)).getOrDefault(card, List.of()).contains(type)) {
            error = Retcode.RET_GCG_DS_CARD_FACE_IS_LOCK_VALUE;
        } else {
            change(
                    player,
                    record -> {
                        if (type == USUAL) record.looks.remove(card);
                        else record.looks.put(card, type);
                    });
        }
        send(
                player,
                PacketOpcodes.GCGDSChangeCardFaceRsp,
                GCGDSChangeCardFaceRsp.newBuilder()
                        .setCardId(card)
                        .setFaceType(type)
                        .setRetcode(error)
                        .build());
    }

    public static void addBack(Player player, int back) {
        if (back == USUAL || of(player).backs.contains(back)) return;
        change(player, record -> record.backs.add(back));
        send(
                player,
                PacketOpcodes.GCGDSCardBackUnlockNotify,
                GCGDSCardBackUnlockNotify.newBuilder().setCardBackId(back).build());
    }

    public static void addField(Player player, int field) {
        if (field == USUAL || of(player).fields.contains(field)) return;
        change(player, record -> record.fields.add(field));
        send(
                player,
                PacketOpcodes.GCGDSFieldUnlockNotify,
                GCGDSFieldUnlockNotify.newBuilder().setFieldId(field).build());
    }

    // --- decks -----------------------------------------------------------------------------

    /** Whether a player of this level has the place for this deck. */
    static boolean hasPlace(int level, int deck) {
        var place = GameData.getGcgDeckStorageDataMap().get(deck);
        return place != null && level >= place.getUnlockParam();
    }

    /** The places a player of this level has. */
    static List<Integer> places(int level) {
        return GameData.getGcgDeckStorageDataMap().values().stream()
                .filter(place -> level >= place.getUnlockParam())
                .map(GcgDeckStorageData::getId)
                .sorted()
                .toList();
    }

    /** What is wrong with the cards themselves, so that not even an unfinished deck has them. */
    static int check(List<Integer> characters, List<Integer> cards) {
        if (characters.size() > CHARACTERS) {
            return Retcode.RET_GCG_DS_DECK_CHAR_CARD_NUM_INVALID_VALUE;
        }
        if (cards.size() > CARDS) return Retcode.RET_GCG_DS_DECK_CARD_NUM_INVALID_VALUE;
        for (int card : characters) if (!isCharacter(card)) return badCard();
        for (int card : cards) if (isCharacter(card)) return badCard();
        var all = count(characters, cards);
        for (var entry : all.entrySet()) {
            if (!GameData.getGcgDeckCardDataMap().containsKey((int) entry.getKey())) return badCard();
            if (entry.getValue() > limit(entry.getKey())) {
                return Retcode.RET_GCG_DS_CARD_NUM_EXCEED_LIMIT_VALUE;
            }
        }
        return 0;
    }

    private static int badCard() {
        return Retcode.RET_GCG_DS_CARD_ID_INVALID_VALUE;
    }

    private static Map<Integer, Integer> count(List<Integer> characters, List<Integer> cards) {
        var all = new HashMap<Integer, Integer>();
        characters.forEach(card -> all.merge(card, 1, Integer::sum));
        cards.forEach(card -> all.merge(card, 1, Integer::sum));
        return all;
    }

    /** Whether a deck can be played: complete, owned, and every card has the characters it needs. */
    static boolean isValid(Map<Integer, Integer> owned, List<Integer> characters, List<Integer> cards) {
        if (characters.size() != CHARACTERS || cards.size() != CARDS) return false;
        if (check(characters, cards) != 0) return false;
        for (var entry : count(characters, cards).entrySet()) {
            if (entry.getValue() > owned.getOrDefault(entry.getKey(), 0)) return false;
        }
        return cards.stream().distinct().allMatch(card -> fits(card, characters));
    }

    private static boolean fits(int card, List<Integer> characters) {
        var data = GameData.getGcgDeckCardDataMap().get(card);
        if (data.getRelatedCharacterId() != 0 && !characters.contains(data.getRelatedCharacterId())) {
            return false;
        }
        if (data.getRelatedCharacterTagList() == null) return true;
        var wanted = new HashMap<String, Integer>();
        for (var tag : data.getRelatedCharacterTagList()) {
            if (tag != null && !tag.equals("GCG_TAG_NONE")) wanted.merge(tag, 1, Integer::sum);
        }
        for (var entry : wanted.entrySet()) {
            long having =
                    characters.stream()
                            .map(id -> GameData.getGcgCharDataMap().get((int) id))
                            .filter(
                                    character ->
                                            character.getTagList() != null
                                                    && character.getTagList().contains(entry.getKey()))
                            .count();
            if (having < entry.getValue()) return false;
        }
        return true;
    }

    static boolean isValid(GcgRecord record, CardDeck deck) {
        return isValid(record.cards, deck.characters, deck.cards);
    }

    /** The deck the player plays with, or null if it cannot be played. */
    static GcgRules.Deck current(Player player) {
        var record = of(player);
        var deck = record.deck(record.currentDeck);
        return deck == null || !isValid(record, deck)
                ? null
                : new GcgRules.Deck(List.copyOf(deck.characters), List.copyOf(deck.cards), false);
    }

    public static void save(Player player, GCGDSDeckSaveReq request) {
        var answer = GCGDSDeckSaveRsp.newBuilder().setDeckId(request.getDeckId());
        var characters = withoutGaps(request.getCharacterCardListList());
        var cards = withoutGaps(request.getCardListList());
        int error = check(characters, cards);
        if (error == 0 && !hasPlace(of(player).level, request.getDeckId())) {
            error = Retcode.RET_GCG_DS_DECK_LOCKED_VALUE;
        }
        if (error == 0 && !isName(request.getName())) {
            error = Retcode.RET_GCG_DS_DECK_NAME_INVALID_VALUE;
        }
        if (error == 0) {
            int now = (int) (System.currentTimeMillis() / 1000);
            change(
                    player,
                    record -> {
                        var deck = record.deck(request.getDeckId());
                        if (deck == null) {
                            deck = new CardDeck();
                            deck.id = request.getDeckId();
                            record.decks.add(deck);
                        }
                        deck.name = request.getName();
                        deck.characters = new ArrayList<>(characters);
                        deck.cards = new ArrayList<>(cards);
                        deck.createTime = now;
                        answer.setIsValid(isValid(record, deck)).setCreateTime(now);
                    });
        }
        send(player, PacketOpcodes.GCGDSDeckSaveRsp, answer.setRetcode(error).build());
    }

    /** The empty places of an unfinished deck arrive as 0. */
    static List<Integer> withoutGaps(List<Integer> cards) {
        return cards.stream().filter(card -> card != 0).toList();
    }

    /** A code to share holds three characters and thirty cards in 51 bytes. */
    static boolean isCode(String code) {
        try {
            return Base64.getDecoder().decode(code).length == 51;
        } catch (IllegalArgumentException broken) {
            return false;
        }
    }

    public static void shareCode(Player player, String code) {
        send(
                player,
                PacketOpcodes.GCGDSDeckCodeRsp,
                GCGDSDeckCodeRsp.newBuilder().setDeckCode(code).setRetcode(checkCode(code)).build());
    }

    public static void importCode(Player player, String code) {
        send(
                player,
                PacketOpcodes.GCGDSImportDeckCodeRsp,
                GCGDSImportDeckCodeRsp.newBuilder()
                        .setDeckCode(code)
                        .setRetcode(checkCode(code))
                        .build());
    }

    private static int checkCode(String code) {
        return isCode(code) ? 0 : Retcode.RET_GCG_DS_DECK_CODE_ILLEGAL_VALUE;
    }

    public static void delete(Player player, int id) {
        var record = of(player);
        int error = 0;
        if (record.deck(id) == null) error = Retcode.RET_GCG_DS_DECK_INVALID_VALUE;
        else if (record.decks.size() == 1) error = Retcode.RET_GCG_DS_AT_LEAST_ONE_DECK_VALUE;
        else {
            change(
                    player,
                    changed -> {
                        changed.decks.removeIf(deck -> deck.id == id);
                        if (changed.currentDeck == id) changed.currentDeck = changed.decks.get(0).id;
                    });
        }
        send(
                player,
                PacketOpcodes.GCGDSDeleteDeckRsp,
                GCGDSDeleteDeckRsp.newBuilder().setDeckId(id).setRetcode(error).build());
        int current = of(player).currentDeck;
        if (error == 0 && current != record.currentDeck) {
            send(
                    player,
                    PacketOpcodes.GCGDSCurDeckChangeNotify,
                    GCGDSCurDeckChangeNotify.newBuilder().setDeckId(current).build());
        }
    }

    public static void choose(Player player, int id) {
        boolean known = of(player).deck(id) != null;
        if (known) change(player, record -> record.currentDeck = id);
        sendCurrent(player, id, known ? 0 : Retcode.RET_GCG_DS_DECK_INVALID_VALUE);
    }

    private static void sendCurrent(Player player, int id, int error) {
        send(
                player,
                PacketOpcodes.GCGDSChangeCurDeckRsp,
                GCGDSChangeCurDeckRsp.newBuilder().setDeckId(id).setRetcode(error).build());
    }

    public static void rename(Player player, GCGDSChangeDeckNameReq request) {
        int error = 0;
        // A name can also be asked about before there is a deck to give it to.
        if (!isName(request.getName())) error = Retcode.RET_GCG_DS_DECK_NAME_INVALID_VALUE;
        else if (!request.getIsOnlyCheck()) {
            if (of(player).deck(request.getDeckId()) == null) {
                error = Retcode.RET_GCG_DS_DECK_INVALID_VALUE;
            } else {
                change(player, record -> record.deck(request.getDeckId()).name = request.getName());
            }
        }
        send(
                player,
                PacketOpcodes.GCGDSChangeDeckNameRsp,
                GCGDSChangeDeckNameRsp.newBuilder()
                        .setName(request.getName())
                        .setDeckId(request.getDeckId())
                        .setIsOnlyCheck(request.getIsOnlyCheck())
                        .setRetcode(error)
                        .build());
    }

    private static boolean isName(String name) {
        return name.length() <= NAME_LENGTH && name.chars().noneMatch(Character::isISOControl);
    }

    public static void changeBack(Player player, GCGDSChangeCardBackReq request) {
        int back = request.getCardBackId();
        var record = of(player);
        int error = 0;
        if (record.deck(request.getDeckId()) == null && !request.getIsAllDecks()) {
            error = Retcode.RET_GCG_DS_DECK_INVALID_VALUE;
        } else if (back != USUAL && !record.backs.contains(back)) {
            error = Retcode.RET_GCG_DS_CARD_BACK_LOCKED_VALUE;
        } else {
            change(
                    player,
                    changed ->
                            changed.decks.stream()
                                    .filter(
                                            deck ->
                                                    request.getIsAllDecks()
                                                            || deck.id == request.getDeckId())
                                    .forEach(deck -> deck.back = back));
        }
        send(
                player,
                PacketOpcodes.GCGDSChangeCardBackRsp,
                GCGDSChangeCardBackRsp.newBuilder()
                        .setIsAllDecks(request.getIsAllDecks())
                        .setDeckId(request.getDeckId())
                        .setCardBackId(back)
                        .setRetcode(error)
                        .build());
        // The client only changes the deck it shows.
        if (error == 0 && request.getIsAllDecks()) sendAll(player);
    }

    public static void changeField(Player player, GCGDSChangeFieldReq request) {
        int field = request.getFieldId();
        var record = of(player);
        int error = 0;
        if (record.deck(request.getDeckId()) == null && !request.getIsAllDecks()) {
            error = Retcode.RET_GCG_DS_DECK_INVALID_VALUE;
        } else if (field != USUAL && !record.fields.contains(field)) {
            error = Retcode.RET_GCG_DS_FIELD_LOCK_VALUE;
        } else {
            change(
                    player,
                    changed ->
                            changed.decks.stream()
                                    .filter(
                                            deck ->
                                                    request.getIsAllDecks()
                                                            || deck.id == request.getDeckId())
                                    .forEach(deck -> deck.field = field));
        }
        send(
                player,
                PacketOpcodes.GCGDSChangeFieldRsp,
                GCGDSChangeFieldRsp.newBuilder()
                        .setIsAllDecks(request.getIsAllDecks())
                        .setDeckId(request.getDeckId())
                        .setFieldId(field)
                        .setRetcode(error)
                        .build());
        // The client only changes the deck it shows.
        if (error == 0 && request.getIsAllDecks()) sendAll(player);
    }

    // --- levels ----------------------------------------------------------------------------

    /** The highest level that can be reached before the next duel for the promotion. */
    static int highestLevel(IntPredicate finished) {
        int last = GameData.getGcgLevelDataMap().keySet().intStream().max().orElse(1);
        return GameData.getGcgLevelLockDataMap().values().stream()
                .filter(lock -> !finished.test(lock.getUnlockMainQuestId()))
                .mapToInt(GcgLevelLockData::getUnlockLevel)
                .min()
                .orElse(last);
    }

    /** Adds experience up to the end of the level that waits for a promotion. */
    static void grow(GcgRecord record, int exp, int highest) {
        record.exp += exp;
        while (true) {
            var level = GameData.getGcgLevelDataMap().get(record.level);
            int needed = level == null ? 0 : level.getExp();
            if (needed == 0) {
                record.exp = 0;
                return;
            }
            if (record.level >= highest) {
                record.exp = Math.min(record.exp, needed);
                return;
            }
            if (record.exp < needed) return;
            record.exp -= needed;
            record.level++;
        }
    }

    public static void addExp(Player player, int exp) {
        var before = of(player);
        var places = places(before.level);
        int highest = highestLevel(id -> hasFinished(player, id));
        change(player, record -> grow(record, exp, highest));
        var record = of(player);
        for (int place : places(record.level)) {
            if (places.contains(place)) continue;
            send(
                    player,
                    PacketOpcodes.GCGDSDeckUnlockNotify,
                    GCGDSDeckUnlockNotify.newBuilder().setDeckId(place).build());
        }
        if (record.level != before.level || record.exp != before.exp) {
            send(
                    player,
                    PacketOpcodes.GCGGrowthLevelNotify,
                    GCGGrowthLevelNotify.newBuilder()
                            .setLevel(record.level)
                            .setExp(record.exp)
                            .build());
        }
        if (record.level != before.level) player.getProgressManager().tryUnlockOpenStates();
        invite(player);
    }

    /** Whether goods of the card shops are open: the condition is a card level or a quest step. */
    public static boolean canBuy(Player player, int condition) {
        if (condition <= MAX_LEVEL_CONDITION) return GcgSystem.levelOf(player) >= condition;
        var quest = player.getQuestManager().getQuestById(condition);
        return quest != null && quest.getState() == QuestState.QUEST_STATE_FINISHED;
    }

    private static boolean hasFinished(Player player, int mainQuest) {
        var quest = player.getQuestManager().getMainQuestById(mainQuest);
        return quest != null && quest.isFinished();
    }

    static boolean isPromotion(int mainQuest) {
        return GameData.getGcgLevelLockDataMap().values().stream()
                .anyMatch(lock -> lock.getUnlockMainQuestId() == mainQuest);
    }

    /** Starts the quest for the promotion once the player's level needs it. */
    static void invite(Player player) {
        int level = of(player).level;
        for (var lock : GameData.getGcgLevelLockDataMap().values()) {
            int quest = lock.getUnlockMainQuestId();
            if (level < lock.getUnlockLevel()
                    || player.getQuestManager().getMainQuestById(quest) != null) continue;
            int step = GcgSystem.stepBefore(lock.getLevelId());
            if (step != 0) player.getQuestManager().addQuest(step);
        }
    }

    /** The experience that waited for the promotion counts now. */
    public static void onQuestFinished(Player player, int mainQuest) {
        if (isPromotion(mainQuest)) addExp(player, 0);
    }

    public static void takeLevelReward(Player player, int level) {
        var record = of(player);
        var data = GameData.getGcgLevelDataMap().get(level);
        int error = 0;
        if (data == null || level > record.level) {
            error = Retcode.RET_GCG_LEVEL_REWARD_LEVEL_ERROR_VALUE;
        } else if (record.takenLevels.contains(level)) {
            error = Retcode.RET_GCG_LEVEL_REWARD_ALREADY_TAKEN_VALUE;
        } else {
            var reward = GameData.getRewardDataMap().get(data.getRewardId());
            if (reward == null) error = Retcode.RET_GCG_LEVEL_REWARD_NO_REWARD_VALUE;
            else {
                change(player, changed -> changed.takenLevels.add(level));
                player.getInventory()
                        .addItems(
                                reward.getRewardItemList().stream()
                                        .filter(item -> item.getItemId() > 0)
                                        .map(item -> new GameItem(item.getItemId(), item.getItemCount()))
                                        .toList(),
                                ActionReason.PlayerUpgradeReward);
            }
        }
        send(
                player,
                PacketOpcodes.GCGGrowthLevelTakeRewardRsp,
                GCGGrowthLevelTakeRewardRsp.newBuilder().setLevel(level).setRetcode(error).build());
        if (error == 0) {
            send(
                    player,
                    PacketOpcodes.GCGGrowthLevelRewardNotify,
                    GCGGrowthLevelRewardNotify.newBuilder()
                            .addAllLevelRewardTakenList(of(player).takenLevels)
                            .build());
        }
    }

    /** Every won duel makes the player better with the characters of the deck. */
    static void improve(Player player, List<Integer> characters) {
        change(player, record -> characters.forEach(card -> record.proficiency.merge(card, 1, Integer::sum)));
        var record = of(player);
        for (int card : characters) {
            send(
                    player,
                    PacketOpcodes.GCGDSCardProficiencyNotify,
                    GCGDSCardProficiencyNotify.newBuilder()
                            .setCardId(card)
                            .setProficiency(record.proficiency.get(card))
                            .build());
        }
    }

    private static List<Integer> takenOf(GcgRecord record, int card) {
        return record.proficiencyTaken.stream()
                .filter(taken -> taken / 10 == card)
                .map(taken -> taken % 10)
                .toList();
    }

    /** The reward for a card's proficiency, or 0 if it is not reached or already taken. */
    static int proficiencyReward(GcgRecord record, int card, int number) {
        var data = GameData.getGcgProficiencyRewardDataMap().get(card);
        if (data == null || number < 1 || number > data.getProficiencyRewardList().size()) return 0;
        var step = data.getProficiencyRewardList().get(number - 1);
        if (step.getRewardId() == 0
                || record.proficiency.getOrDefault(card, 0) < step.getProficiency()
                || takenOf(record, card).contains(number)) return 0;
        return step.getRewardId();
    }

    public static void takeProficiencyRewards(Player player, List<Uint32Pair> wanted) {
        var answer = GCGDSTakeCardProficiencyRewardRsp.newBuilder();
        for (var pair : wanted) {
            int card = pair.getKey(), number = pair.getValue();
            var reward =
                    GameData.getRewardDataMap()
                            .get(proficiencyReward(of(player), card, number));
            if (reward == null) {
                answer.addFailedList(pair);
                continue;
            }
            change(player, record -> record.proficiencyTaken.add(card * 10 + number));
            player.getInventory()
                    .addItems(
                            reward.getRewardItemList().stream()
                                    .filter(item -> item.getItemId() > 0)
                                    .map(item -> new GameItem(item.getItemId(), item.getItemCount()))
                                    .toList(),
                            ActionReason.PlayerUpgradeReward);
            answer.addTakenList(pair);
        }
        if (answer.getTakenListCount() == 0)
            answer.setRetcode(Retcode.RET_GCG_OPERATION_PARAM_ERROR_VALUE);
        send(player, PacketOpcodes.GCGDSTakeCardProficiencyRewardRsp, answer.build());
    }

    // --- goals -----------------------------------------------------------------------------

    /** The goals of a game that are reached for the first time and bring something. */
    static List<GcgGameRewardData.Goal> newGoals(int level, GcgScore score, List<Integer> before) {
        var game = GameData.getGcgGameRewardDataMap().get(level);
        if (game == null || game.getChallengeRewardList() == null) return List.of();
        return game.getChallengeRewardList().stream()
                .filter(goal -> goal.getChallengeId() > 0 && goal.getRewardId() > 0)
                .filter(goal -> !before.contains(GcgRecord.goal(level, goal.getChallengeId())))
                .filter(
                        goal -> {
                            var data = GameData.getGcgChallengeDataMap().get(goal.getChallengeId());
                            return data != null && score.reached(data);
                        })
                .toList();
    }

    /** Hands out what a won game brings and fills it into the message about the result. */
    static void reward(Player player, int level, GcgScore score, GCGSettleNotify.Builder result) {
        var goals = newGoals(level, score, of(player).goals);
        if (goals.isEmpty()) return;
        change(
                player,
                record ->
                        goals.forEach(
                                goal ->
                                        record.goals.add(
                                                GcgRecord.goal(level, goal.getChallengeId()))));
        var items = new ArrayList<GameItem>();
        for (var goal : goals) {
            result.addFinishedChallengeIdList(goal.getChallengeId());
            var reward = GameData.getRewardDataMap().get(goal.getRewardId());
            if (reward == null) continue;
            for (var item : reward.getRewardItemList()) {
                if (item.getItemId() <= 0) continue;
                items.add(new GameItem(item.getItemId(), item.getItemCount()));
                result.addRewardItemList(
                        ItemParam.newBuilder()
                                .setItemId(item.getItemId())
                                .setCount(item.getItemCount()));
            }
        }
        player.getInventory().addItems(items, ActionReason.PlayerUpgradeReward);
        send(
                player,
                PacketOpcodes.GCGLevelChallengeFinishNotify,
                GCGLevelChallengeFinishNotify.newBuilder()
                        .setLevelId(level)
                        .addAllFinishedChallengeIdList(finished(of(player), level))
                        .build());
    }

    private static List<Integer> finished(GcgRecord record, int level) {
        return record.goals.stream()
                .filter(goal -> goal / 1000 == level)
                .map(goal -> goal % 1000)
                .toList();
    }

    /** Every game of which a goal is reached. */
    static List<GCGLevelData> finishedLevels(Player player) {
        var record = of(player);
        return record.goals.stream()
                .map(goal -> goal / 1000)
                .distinct()
                .map(
                        level ->
                                GCGLevelData.newBuilder()
                                        .setLevelId(level)
                                        .addAllFinishedChallengeIdList(finished(record, level))
                                        .build())
                .toList();
    }

    // --- telling the client ----------------------------------------------------------------

    /** Everything about the collection, as the client wants it after the login. */
    static void sendAll(Player player) {
        var record = of(player);
        send(
                player,
                PacketOpcodes.GCGBasicDataNotify,
                GCGBasicDataNotify.newBuilder()
                        .setLevel(record.level)
                        .setExp(record.exp)
                        .addAllLevelRewardTakenList(record.takenLevels)
                        .build());
        if (record.decks.isEmpty()) return;
        send(player, PacketOpcodes.GCGDSDataNotify, toProto(record));
    }

    static GCGDSDataNotify toProto(GcgRecord record) {
        var data =
                GCGDSDataNotify.newBuilder()
                        .setCurDeckId(record.currentDeck)
                        .addUnlockCardBackIdList(USUAL)
                        .addAllUnlockCardBackIdList(record.backs)
                        .addUnlockFieldIdList(USUAL)
                        .addAllUnlockFieldIdList(record.fields)
                        .addAllUnlockDeckIdList(places(record.level));
        var looks = looksOf(record);
        new TreeMap<>(record.cards)
                .forEach(
                        (card, count) ->
                                data.addCardList(
                                        GCGDSCardData.newBuilder()
                                                .setCardId(card)
                                                .setNum(count)
                                                .setProficiency(record.proficiency.getOrDefault(card, 0))
                                                .addAllProficiencyRewardTakenList(takenOf(record, card))
                                                .setFaceType(record.looks.getOrDefault(card, USUAL))
                                                .addAllFaceTypeList(
                                                        looks.getOrDefault(card, List.of()))));
        for (var deck : record.decks) {
            data.addDeckList(
                    GCGDSDeckData.newBuilder()
                            .setId(deck.id)
                            .setName(deck.name)
                            .addAllCharacterCardList(deck.characters)
                            .addAllCardList(deck.cards)
                            .setCardBackId(deck.back)
                            .setFieldId(deck.field)
                            .setCreateTime(deck.createTime)
                            .setIsValid(isValid(record, deck)));
        }
        return data.build();
    }

    /** A new card can complete a deck that was saved without owning it. */
    private static void tellValidity(Player player) {
        var record = of(player);
        for (var deck : record.decks) {
            send(
                    player,
                    PacketOpcodes.GCGDSDeckUpdateNotify,
                    GCGDSDeckUpdateNotify.newBuilder()
                            .setDeckId(deck.id)
                            .setIsValid(isValid(record, deck))
                            .build());
        }
    }

    private static void send(Player player, int opcode, MessageLite message) {
        GcgSystem.send(player, opcode, message);
    }
}
