package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.dungeons.DomainDungeonHelper;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.PlayerEnterDungeonReqOuterClass.PlayerEnterDungeonReq;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketPlayerEnterDungeonRsp;

@Opcodes(PacketOpcodes.PlayerEnterDungeonReq)
public class HandlerPlayerEnterDungeonReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        // Auto template
        PlayerEnterDungeonReq req = PlayerEnterDungeonReq.parseFrom(payload);

        // Co-op domain team: the creator waits until every member is ready.
        if (DomainDungeonHelper.canEnterDungeonFromOpenWorld(
                        session.getPlayer(), req.getPointId(), req.getDungeonId())
                && emu.grasscutter.game.dungeons.DungeonCandidateTeams.of(session.getServer())
                        .holdCreatorEnter(
                                session.getPlayer(), req.getPointId(), req.getDungeonId())) {
            return;
        }

        var success =
                DomainDungeonHelper.canEnterDungeonFromOpenWorld(
                                session.getPlayer(), req.getPointId(), req.getDungeonId())
                        && session.getServer()
                                .getDungeonSystem()
                                .enterDungeon(
                                        session.getPlayer(),
                                        req.getPointId(),
                                        req.getDungeonId(),
                                        true);
        session.getPlayer()
                .sendPacket(
                        new PacketPlayerEnterDungeonRsp(
                                req.getPointId(), req.getDungeonId(), success));

    }
}
