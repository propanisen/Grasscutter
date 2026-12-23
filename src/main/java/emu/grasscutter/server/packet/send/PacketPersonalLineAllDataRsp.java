package emu.grasscutter.server.packet.send;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.PersonalLineData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.StoryQuestLines;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.LockedPersonallineDataOuterClass.LockedPersonallineData;
import emu.grasscutter.net.proto.PersonalLineAllDataRspOuterClass.PersonalLineAllDataRsp;
import java.util.Comparator;

/** The Story Quests in the quest menu: which can be opened, and what the others still need. */
public class PacketPersonalLineAllDataRsp extends BasePacket {

    public PacketPersonalLineAllDataRsp(Player player) {
        super(PacketOpcodes.PersonalLineAllDataRsp);

        var proto = PersonalLineAllDataRsp.newBuilder();
        GameData.getPersonalLineDataMap().values().stream()
                .sorted(Comparator.comparingInt(PersonalLineData::getId))
                .forEach(line -> {
                    switch (StoryQuestLines.stateOf(player, line)) {
                        case CAN_UNLOCK -> proto.addCanBeUnlockedPersonalLineList(line.getId());
                        case ONGOING -> proto.addOngoingPersonalLineList(line.getId());
                        case LOCKED_LEVEL -> proto.addLockedPersonalLineList(
                                LockedPersonallineData.newBuilder()
                                        .setPersonalLineId(line.getId())
                                        .setLockReason(
                                                LockedPersonallineData.LockReason.LockReason_LEVEL)
                                        .setLevel(StoryQuestLines.neededLevel(line)));
                        case LOCKED_QUEST -> proto.addLockedPersonalLineList(
                                LockedPersonallineData.newBuilder()
                                        .setPersonalLineId(line.getId())
                                        .setLockReason(
                                                LockedPersonallineData.LockReason.LockReason_QUEST)
                                        .setQuestParam(missing(player, line)));
                        case FINISHED -> {}
                    }
                });

        this.setData(proto);
    }

    private static LockedPersonallineData._QuestParam missing(
            Player player, PersonalLineData line) {
        int step = StoryQuestLines.missingQuest(player.getQuestManager(), line);
        var param = LockedPersonallineData._QuestParam.newBuilder().setQuestId(step);
        var data = GameData.getQuestDataMap().get(step);
        var main = data == null ? null : GameData.getMainQuestDataMap().get(data.getMainId());
        if (main != null) param.setChapterId(main.getChapterId());
        return param.build();
    }
}
