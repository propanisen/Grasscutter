package emu.grasscutter.game.gcg;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.gcg.*;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import java.util.*;
import org.junit.jupiter.api.*;

/** What makes a deck of the card game playable, and how a player's level grows. */
final class GcgCollectionTest {
    private static final Gson GSON = new Gson();
    private static final int PYRO_A = 91301, PYRO_B = 91303, CRYO = 91101;
    private static final int TALENT = 9213011, RESONANCE = 9331301, LEGEND = 9330001, PLAIN = 9400000;
    private static final List<Integer> TEAM = List.of(PYRO_A, PYRO_B, CRYO);
    private static final Map<Integer, Integer> OWNED = new HashMap<>();

    @BeforeAll
    static void cards() {
        character(PYRO_A, "GCG_TAG_ELEMENT_PYRO");
        character(PYRO_B, "GCG_TAG_ELEMENT_PYRO");
        character(CRYO, "GCG_TAG_ELEMENT_CRYO");
        character(CRYO + 1, "GCG_TAG_ELEMENT_CRYO");
        card(TALENT, "\"relatedCharacterId\": " + PYRO_A, "");
        card(
                RESONANCE,
                "\"relatedCharacterTagList\": [\"GCG_TAG_ELEMENT_PYRO\", \"GCG_TAG_ELEMENT_PYRO\"]",
                "");
        card(LEGEND, "\"relatedCharacterTagList\": [\"GCG_TAG_NONE\", \"GCG_TAG_NONE\"]", "GCG_TAG_LEGEND");
        for (int i = 0; i < 15; i++) card(PLAIN + i, "\"relatedCharacterId\": 0", "GCG_TAG_NONE");
        for (int level = 1; level <= 3; level++) {
            GameData.getGcgLevelDataMap()
                    .put(
                            level,
                            GSON.fromJson(
                                    "{\"level\": %d, \"exp\": %d}".formatted(level, level < 3 ? level * 100 : 0),
                                    GcgLevelData.class));
        }
        GameData.getGcgLevelLockDataMap()
                .put(
                        1,
                        GSON.fromJson(
                                "{\"levelId\": 1, \"unlockLevel\": 2, \"unlockMainQuestId\": 7}",
                                GcgLevelLockData.class));
    }

    @AfterAll
    static void clean() {
        OWNED.keySet().forEach(id -> {
            GameData.getGcgCharDataMap().remove((int) id);
            GameData.getGcgCardDataMap().remove((int) id);
            GameData.getGcgDeckCardDataMap().remove((int) id);
        });
        GameData.getGcgLevelDataMap().clear();
        GameData.getGcgLevelLockDataMap().clear();
    }

    private static void character(int id, String tag) {
        GameData.getGcgCharDataMap()
                .put(
                        id,
                        GSON.fromJson(
                                "{\"id\": %d, \"tagList\": [\"%s\"]}".formatted(id, tag), GcgCharData.class));
        GameData.getGcgDeckCardDataMap()
                .put(id, GSON.fromJson("{\"id\": %d}".formatted(id), GcgDeckCardData.class));
        OWNED.put(id, 1);
    }

    private static void card(int id, String needs, String tag) {
        GameData.getGcgCardDataMap()
                .put(
                        id,
                        GSON.fromJson(
                                "{\"id\": %d, \"tagList\": [\"%s\"]}".formatted(id, tag), GcgCardData.class));
        GameData.getGcgDeckCardDataMap()
                .put(id, GSON.fromJson("{\"id\": %d, %s}".formatted(id, needs), GcgDeckCardData.class));
        OWNED.put(id, 2);
    }

    /** Thirty cards: the given ones, filled up with plain ones. */
    private static List<Integer> deck(Integer... first) {
        var cards = new ArrayList<>(List.of(first));
        for (int i = 0; cards.size() < 30; i++) cards.add(PLAIN + i / 2);
        return cards;
    }

    @Test
    void aCompleteDeckCanBePlayed() {
        assertTrue(GcgCollection.isValid(OWNED, TEAM, deck()));
        assertTrue(GcgCollection.isValid(OWNED, TEAM, deck(TALENT, RESONANCE, LEGEND)));
        assertFalse(GcgCollection.isValid(OWNED, TEAM, deck().subList(0, 29)));
        assertFalse(GcgCollection.isValid(OWNED, TEAM.subList(0, 2), deck()));
    }

    @Test
    void cardsNeedTheirCharacters() {
        var other = List.of(CRYO, CRYO + 1, PYRO_B);
        assertTrue(GcgCollection.isValid(OWNED, other, deck()));
        assertFalse(GcgCollection.isValid(OWNED, other, deck(TALENT)));
        assertFalse(GcgCollection.isValid(OWNED, other, deck(RESONANCE)));
    }

    @Test
    void whatIsNotOwnedCannotBePlayedButSaved() {
        var fewer = new HashMap<>(OWNED);
        fewer.put(PLAIN, 1);
        assertEquals(0, GcgCollection.check(TEAM, deck()));
        assertFalse(GcgCollection.isValid(fewer, TEAM, deck()));
    }

    @Test
    void anUnfinishedDeckCanBeSaved() {
        var characters = GcgCollection.withoutGaps(List.of(CRYO, 0, 0));
        assertEquals(List.of(CRYO), characters);
        assertEquals(0, GcgCollection.check(characters, List.of()));
        assertFalse(GcgCollection.isValid(OWNED, characters, List.of()));
    }

    @Test
    void wrongCardsAreRefused() {
        assertEquals(
                Retcode.RET_GCG_DS_CARD_NUM_EXCEED_LIMIT_VALUE,
                GcgCollection.check(TEAM, List.of(LEGEND, LEGEND)));
        assertEquals(
                Retcode.RET_GCG_DS_CARD_NUM_EXCEED_LIMIT_VALUE,
                GcgCollection.check(List.of(CRYO, CRYO), List.of()));
        assertEquals(
                Retcode.RET_GCG_DS_CARD_ID_INVALID_VALUE, GcgCollection.check(TEAM, List.of(PYRO_A)));
        assertEquals(Retcode.RET_GCG_DS_CARD_ID_INVALID_VALUE, GcgCollection.check(TEAM, List.of(5)));
        assertEquals(
                Retcode.RET_GCG_DS_DECK_CARD_NUM_INVALID_VALUE,
                GcgCollection.check(TEAM, Collections.nCopies(31, PLAIN)));
    }

    @Test
    void theLevelWaitsForThePromotion() {
        assertEquals(2, GcgCollection.highestLevel(quest -> false));
        assertEquals(3, GcgCollection.highestLevel(quest -> quest == 7));
        var record = new GcgRecord();
        GcgCollection.grow(record, 1000, 2);
        assertEquals(2, record.level);
        assertEquals(200, record.exp);
        GcgCollection.grow(record, 10, 3);
        assertEquals(3, record.level);
        assertEquals(0, record.exp);
    }

    private static GcgChallengeData goal(int id, String type, int progress, String... names) {
        var goal =
                GSON.fromJson(
                        "{\"id\": %d, \"type\": \"GCG_CHALLENGE_%s\", \"progress\": %d, \"paramList\": %s}"
                                .formatted(id, type, progress, GSON.toJson(names)),
                        GcgChallengeData.class);
        GameData.getGcgChallengeDataMap().put(id, goal);
        return goal;
    }

    @Test
    void goalsCountWhatThePlayerDid() {
        var score = new GcgScore();
        score.round = 5;
        score.defeated = 1;
        score.played.addAll(List.of(LEGEND, PLAIN));
        assertTrue(score.reached(goal(1, "WIN", 1)));
        assertTrue(score.reached(goal(3, "DEAD_CHARACTER_NUM", 2)));
        assertFalse(score.reached(goal(2, "DEAD_CHARACTER_NUM", 1)));
        assertTrue(score.reached(goal(15, "ROUND_NUM", 6)));
        assertFalse(score.reached(goal(14, "ROUND_NUM", 5)));
        assertTrue(score.reached(goal(901, "PLAY_CARD_TIMES", 2)));
        assertFalse(score.reached(goal(211, "ELEMENT_REACTION_TIMES", 1)));
        assertTrue(
                score.reached(goal(101, "PLAY_CARD_WITH_TAG_AND_TYPE_TIMES", 1, "GCG_TAG_LEGEND", "")));
        assertFalse(
                score.reached(goal(102, "PLAY_CARD_WITH_TAG_AND_TYPE_TIMES", 2, "GCG_TAG_LEGEND", "")));
    }

    @Test
    void everyGoalBringsItsRewardOnce() {
        goal(1, "WIN", 1);
        goal(3, "DEAD_CHARACTER_NUM", 2);
        goal(16, "ROUND_NUM", 7);
        GameData.getGcgGameRewardDataMap()
                .put(
                        11302,
                        GSON.fromJson(
                                "{\"levelId\": 11302, \"challengeRewardList\": ["
                                        + "{\"challengeId\": 1, \"rewardId\": 7}, {\"challengeId\": 16, \"rewardId\": 8},"
                                        + "{\"challengeId\": 3, \"rewardId\": 9}, {}]}",
                                GcgGameRewardData.class));
        var score = new GcgScore();
        score.round = 9;
        var before = List.of(GcgRecord.goal(11302, 1), GcgRecord.goal(11303, 3));
        var goals = GcgCollection.newGoals(11302, score, before);
        assertEquals(List.of(9), goals.stream().map(goal -> goal.getRewardId()).toList());
        GameData.getGcgGameRewardDataMap().remove(11302);
        GameData.getGcgChallengeDataMap().clear();
    }

    @Test
    void aCopyKeepsEverythingAndIsItsOwn() {
        var record = new GcgRecord();
        var deck = new GcgRecord.CardDeck();
        deck.id = 4;
        deck.name = "Four";
        deck.cards.add(PLAIN);
        record.decks.add(deck);
        record.cards.put(PLAIN, 2);
        record.currentDeck = 4;
        var copy = record.copy();
        copy.deck(4).cards.clear();
        copy.cards.clear();
        assertEquals("Four", copy.deck(4).name);
        assertEquals(4, copy.currentDeck);
        assertEquals(List.of(PLAIN), record.deck(4).cards);
        assertEquals(2, record.cards.get(PLAIN));
    }
}
