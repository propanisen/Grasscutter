package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import emu.grasscutter.game.talk.TalkExec;
import java.util.*;
import lombok.*;

@ResourceType(name = "TalkExcelConfigData.json")
@EqualsAndHashCode(callSuper = false)
@Data
public final class TalkConfigData extends GameResource {
    @SerializedName(
            value = "id",
            alternate = {"_id"})
    private int id;

    @SerializedName(
            value = "finishExec",
            alternate = {"_finishExec"})
    private List<TalkExecParam> finishExec;

    @SerializedName(
            value = "questId",
            alternate = {"_questId"})
    private int questId;

    @SerializedName(
            value = "npcId",
            alternate = {"_npcId"})
    private List<Integer> npcId;

    @SerializedName(
            value = "nextTalks",
            alternate = {"_nextTalks"})
    private List<Integer> nextTalks;

    private List<Condition> beginCond;

    private String loadType;

    /** Marks in groups that the client waits for, as pairs of the mark and its group. */
    private List<Integer> extraLoadMarkId;

    /** The quest steps this talk waits for. */
    private transient List<Integer> steps = List.of();

    @Override
    public void onLoad() {
        if (this.beginCond != null) {
            this.steps =
                    this.beginCond.stream()
                            .filter(cond -> "QUEST_COND_STATE_EQUAL".equals(cond.type))
                            .map(cond -> cond.param[0])
                            .filter(step -> step.matches("\\d{1,9}"))
                            .map(Integer::parseInt)
                            .toList();
            this.beginCond = null;
        }
        this.finishExec =
                this.finishExec == null
                        ? List.of()
                        : this.finishExec.stream().filter(x -> x.getType() != null).toList();

        if (this.questId <= 0) {
            var id = String.valueOf(this.getId());
            this.questId =
                    Integer.parseInt(id.length() < 5 ? "0" : id.substring(0, id.length() - 2));
        }
    }

    public boolean needsGadget() {
        return "TALK_GADGET".equals(this.loadType);
    }

    public boolean marksAny(Collection<Integer> groups) {
        return this.extraLoadMarkId != null
                && this.extraLoadMarkId.stream().anyMatch(groups::contains);
    }

    private static class Condition {
        private String type;
        private String[] param;
    }

    @Data
    public static class TalkExecParam {
        @SerializedName(
                value = "type",
                alternate = {"_type"})
        private TalkExec type;

        @SerializedName(
                value = "param",
                alternate = {"_param"})
        private String[] param;
    }
}
