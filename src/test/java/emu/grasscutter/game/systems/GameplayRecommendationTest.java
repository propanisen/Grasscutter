package emu.grasscutter.game.systems;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.net.proto.BatchGetGameplayRecommendationReqOuterClass.BatchGetGameplayRecommendationReq;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

final class GameplayRecommendationTest {
    /** Sent by the 7.3 client when the Training Guide opened with a team of four. */
    private static final String TRAINING_GUIDE_REQUEST =
            "5a0d20033887ade2048a1e0370c005"
                    + "5a0d2003389dade2048a1e0370d516"
                    + "5a0d20033896ade2048a1e03709911"
                    + "5a0d200338a0ade2048a1e0370811960"
                    + "02";

    @Test
    void trainingGuideGetsOneAnswerPerTeamMember() throws Exception {
        var req =
                BatchGetGameplayRecommendationReq.parseFrom(
                        HexFormat.of().parseHex(TRAINING_GUIDE_REQUEST));
        assertEquals(4, req.getReqListCount());
        assertEquals(2, req.getSourcePage());

        var rsp = GameplayRecommendation.answer(req);

        assertEquals(0, rsp.getRetcode());
        assertEquals(2, rsp.getSourcePage());
        assertEquals(4, rsp.getRspListCount());
        for (int i = 0; i < 4; i++) {
            var question = req.getReqList(i);
            var answer = rsp.getRspList(i);
            assertEquals(0, answer.getRetcode());
            assertEquals(question.getAvatarId(), answer.getAvatarId());
            assertEquals(question.getType(), answer.getType());
            assertEquals(
                    question.getSkillRequest().getSkillDepotId(),
                    answer.getSkillResponse().getSkillDepotId());
        }
    }
}
