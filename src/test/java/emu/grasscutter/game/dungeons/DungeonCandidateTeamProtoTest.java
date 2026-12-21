package emu.grasscutter.game.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.protobuf.CodedInputStream;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.DungeonCandidateTeamCreateReqOuterClass.DungeonCandidateTeamCreateReq;
import emu.grasscutter.net.proto.DungeonCandidateTeamInfoNotifyOuterClass.DungeonCandidateTeamInfoNotify;
import emu.grasscutter.net.proto.DungeonCandidateTeamPlayerStateOuterClass.DungeonCandidateTeamPlayerState;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Field and command numbers of the co-op domain team as the 7.3 client dump defines them. */
class DungeonCandidateTeamProtoTest {
    private static List<Integer> tags(byte[] bytes) throws Exception {
        var in = CodedInputStream.newInstance(bytes);
        var out = new ArrayList<Integer>();
        int tag;
        while ((tag = in.readTag()) != 0) {
            out.add(tag >>> 3);
            in.skipField(tag);
        }
        return out;
    }

    @Test
    void createRequestUsesDumpFields() throws Exception {
        // point_id = 8, dungeon_id = 7
        byte[] wire = {0x40, 0x05, 0x38, (byte) 0xE9, 0x07};
        var req = DungeonCandidateTeamCreateReq.parseFrom(wire);
        assertEquals(5, req.getPointId());
        assertEquals(1001, req.getDungeonId());
    }

    @Test
    void infoNotifyUsesDumpFields() throws Exception {
        var info =
                DungeonCandidateTeamInfoNotify.newBuilder()
                        .setDungeonId(1)
                        .setMatchType(1)
                        .addReadyPlayerUid(2)
                        .putPlayerStateMap(
                                2, DungeonCandidateTeamPlayerState.DungeonCandidateTeamPlayerState_READY)
                        .build();
        assertEquals(List.of(1, 2, 8, 11), tags(info.toByteArray()).stream().sorted().toList());
    }

    @Test
    void commandIds() {
        assertEquals(24170, PacketOpcodes.DungeonCandidateTeamCreateReq);
        assertEquals(6350, PacketOpcodes.DungeonCandidateTeamInfoNotify);
        assertEquals(29236, PacketOpcodes.DungeonCandidateTeamInviteReq);
        assertEquals(4385, PacketOpcodes.DungeonCandidateTeamReplyInviteReq);
        assertEquals(20785, PacketOpcodes.DungeonCandidateTeamSetReadyReq);
        assertEquals(2066, PacketOpcodes.DungeonCandidateTeamLeaveReq);
        assertEquals(26157, PacketOpcodes.ChangeWorldToSingleModeReq);
        assertEquals(24156, PacketOpcodes.GetUgcBriefInfoReq);
        assertEquals(26485, PacketOpcodes.SceneEntityUpdateNotify);
    }
}
