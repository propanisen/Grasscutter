package emu.grasscutter.game.gcg;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.gcg.GcgChallengeData;
import java.util.*;

/** What the player did in one game, for the goals that bring rewards. */
final class GcgScore {
    private static final String BURST = "GCG_SKILL_TAG_Q";

    int round;
    int defeated;
    int bursts;
    int reactions;
    final List<Integer> played = new ArrayList<>();

    void useSkill(int skill) {
        var data = GameData.getGcgSkillDataMap().get(skill);
        if (data != null && data.getSkillTagList() != null && data.getSkillTagList().contains(BURST)) {
            this.bursts++;
        }
    }

    /** Whether a goal is reached in a game the player won. */
    boolean reached(GcgChallengeData goal) {
        int wanted = goal.getProgress();
        return switch (String.valueOf(goal.getType())) {
            case "GCG_CHALLENGE_WIN" -> true;
            // These two name the number that is already too many.
            case "GCG_CHALLENGE_DEAD_CHARACTER_NUM" -> this.defeated < wanted;
            case "GCG_CHALLENGE_ROUND_NUM" -> this.round < wanted;
            case "GCG_CHALLENGE_SKILL_TAG_Q_TIMES" -> this.bursts >= wanted;
            case "GCG_CHALLENGE_ELEMENT_REACTION_TIMES" -> this.reactions >= wanted;
            case "GCG_CHALLENGE_PLAY_CARD_TIMES" -> this.played.size() >= wanted;
            case "GCG_CHALLENGE_PLAY_CARD_WITH_TAG_AND_TYPE_TIMES" ->
                    this.played.stream().filter(card -> fits(card, goal.getParamList())).count()
                            >= wanted;
            default -> false;
        };
    }

    private static boolean fits(int card, List<String> wanted) {
        var data = GameData.getGcgCardDataMap().get(card);
        if (data == null) return false;
        for (var name : wanted) {
            if (name.isEmpty() || name.equals(data.getCardType())) continue;
            if (data.getTagList() == null || !data.getTagList().contains(name)) return false;
        }
        return true;
    }
}
