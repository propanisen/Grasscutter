package emu.grasscutter.game.systems;

import com.google.protobuf.Descriptors.FieldDescriptor.JavaType;
import com.google.protobuf.Message;
import emu.grasscutter.data.GameData;
import emu.grasscutter.net.proto.BatchGetGameplayRecommendationReqOuterClass.BatchGetGameplayRecommendationReq;
import emu.grasscutter.net.proto.BatchGetGameplayRecommendationRspOuterClass.BatchGetGameplayRecommendationRsp;
import emu.grasscutter.net.proto.GameplayRecommendationSkillResponseOuterClass.GameplayRecommendationSkillResponse;
import emu.grasscutter.net.proto.GetGameplayRecommendationReqOuterClass.GetGameplayRecommendationReq;
import emu.grasscutter.net.proto.GetGameplayRecommendationRspOuterClass.GetGameplayRecommendationRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;

/**
 * Answers what the client asks about a character's usual talents, weapons and artifacts: one
 * question from the character screen, or one per team member from the Training Guide.
 *
 * <p>The game's own answers are statistics over all players, which this server does not have. The
 * talents of the character are known, everything else is answered with an empty list.
 */
public final class GameplayRecommendation {
    private GameplayRecommendation() {}

    public static BatchGetGameplayRecommendationRsp answer(BatchGetGameplayRecommendationReq req) {
        var rsp =
                BatchGetGameplayRecommendationRsp.newBuilder()
                        .setAvatarId(req.getAvatarId())
                        .setSourcePage(req.getSourcePage())
                        .setReason(req.getReason())
                        .setOptionFlag(req.getOptionFlag());
        req.getReqListList().forEach(single -> rsp.addRspList(answer(single)));
        return rsp.build();
    }

    public static GetGameplayRecommendationRsp answer(GetGameplayRecommendationReq req) {
        var rsp =
                GetGameplayRecommendationRsp.newBuilder()
                        .setAvatarId(req.getAvatarId())
                        .setType(req.getType());
        if (req.hasSkillRequest())
            return rsp.setSkillResponse(skills(req.getSkillRequest().getSkillDepotId())).build();

        // Every other question gets the matching empty answer, with the slot or element it was for.
        boolean matched = false;
        for (var entry : req.getAllFields().entrySet()) {
            if (entry.getKey().getContainingOneof() == null
                    || !(entry.getValue() instanceof Message request)) continue;
            var field =
                    rsp.getDescriptorForType()
                            .findFieldByName(
                                    entry.getKey().getName().replace("Request", "Response"));
            if (field == null) continue;
            var child = rsp.newBuilderForField(field);
            for (var value : request.getAllFields().entrySet()) {
                var target = child.getDescriptorForType().findFieldByName(value.getKey().getName());
                if (target != null
                        && target.getType() == value.getKey().getType()
                        && target.isRepeated() == value.getKey().isRepeated()
                        && target.getJavaType() != JavaType.MESSAGE
                        && target.getJavaType() != JavaType.ENUM)
                    child.setField(target, value.getValue());
            }
            rsp.setField(field, child.build());
            matched = true;
        }
        if (!matched) rsp.setRetcode(Retcode.RET_FAIL_VALUE);
        return rsp.build();
    }

    /** Normal attack, elemental skill and burst, in the order the character's own data has them. */
    private static GameplayRecommendationSkillResponse skills(int depotId) {
        var rsp = GameplayRecommendationSkillResponse.newBuilder().setSkillDepotId(depotId);
        var depot = GameData.getAvatarSkillDepotDataMap().get(depotId);
        if (depot != null)
            depot.getSkillsAndEnergySkill()
                    .filter(
                            id -> {
                                // Only talents that can be levelled; others are helper skills.
                                var skill = GameData.getAvatarSkillDataMap().get(id);
                                return skill != null && skill.getProudSkillGroupId() > 0;
                            })
                    .distinct()
                    .forEach(rsp::addSkillIdList);
        return rsp.build();
    }
}
