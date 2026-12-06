package emu.grasscutter.server.packet.recv;

import static emu.grasscutter.config.Configuration.*;

import emu.grasscutter.*;
import emu.grasscutter.data.GameData;
import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.mail.Mail;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.SetPlayerBornDataReqOuterClass.SetPlayerBornDataReq;
import emu.grasscutter.server.born.BornIntroGate;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.game.GameSession.SessionState;
import emu.grasscutter.server.packet.send.*;
import java.util.Arrays;

@Opcodes(PacketOpcodes.SetPlayerBornDataReq)
public class HandlerSetPlayerBornDataReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        SetPlayerBornDataReq req = SetPlayerBornDataReq.parseFrom(payload);

        int avatarId = req.getAvatarId();
        int startingSkillDepot;
        if (avatarId == GameConstants.MAIN_CHARACTER_MALE) {
            startingSkillDepot = 504;
        } else if (avatarId == GameConstants.MAIN_CHARACTER_FEMALE) {
            startingSkillDepot = 704;
        } else {
            session.send(new PacketSetPlayerBornDataRsp(-1));
            return;
        }

        if (!GameData.getAvatarDataMap().containsKey(avatarId)) {
            Grasscutter.getLogger()
                    .error("No avatar data found! Please check your ExcelBinOutput folder.");
            session.send(new PacketSetPlayerBornDataRsp(-1));
            session.close();
            return;
        }

        Player player = session.getPlayer();
        player.setNickname(req.getNickName());

        if (player.getAvatars().getAvatarCount() == 0) {
            Avatar mainCharacter = new Avatar(avatarId);

            if (!GAME_OPTIONS.questing.enabled) {
                mainCharacter.setSkillDepotData(
                        GameData.getAvatarSkillDepotDataMap().get(startingSkillDepot));
            }

            player.addAvatar(mainCharacter, false);
            player.setMainCharacterId(avatarId);
            player.setHeadImage(avatarId);
            var team = player.getTeamManager().getCurrentSinglePlayerTeamInfo().getAvatars();
            team.clear();
            team.add(mainCharacter.getAvatarId());
            player.save();
        } else {
            return;
        }

        // 7.1 accepts the chosen Traveler first, then runs a second native intro client-side. Do
        // not create the World yet: sending scene-entry here cuts that intro off and eventually
        // makes the client reconnect.
        int configuredRsp = GAME_OPTIONS.newAccountIntro.setPlayerBornDataRsp;
        if (configuredRsp > 0 && configuredRsp != PacketSetPlayerBornDataRsp.CMD_ID) {
            session.send(new BasePacket(configuredRsp));
        } else {
            session.send(new PacketSetPlayerBornDataRsp());
        }
        session.send(new PacketPlayerNicknameNotify(req.getNickName()));

        // Normal packets (including the pause-cycle signal below) arrive after 26105, so leave the
        // character-picking router state before returning from this handler.
        session.setState(SessionState.ACTIVE);
        BornIntroGate.arm(session);

        Grasscutter.getLogger()
                .info(
                        "[intro] character creation finished: {} picked avatar {}; waiting for native intro handoff.",
                        req.getNickName(),
                        avatarId);

        for (Mail mail : welcomeMails(GAME_INFO.joinOptions)) player.sendMail(mail);
    }

    /** The welcome mail, with a GitHub link, then each extra welcome mail. */
    static java.util.List<Mail> welcomeMails(
            emu.grasscutter.config.ConfigContainer.JoinOptions options) {
        var mails = new java.util.ArrayList<Mail>();
        var welcome = toMail(options.welcomeMail);
        welcome.mailContent.content +=
                "\n<type=\"browser\" text=\"GitHub\" href=\"https://github.com/propanisen/Grasscutter\"/>";
        mails.add(welcome);
        if (options.extraWelcomeMails != null) {
            for (var extra : options.extraWelcomeMails) {
                if (extra != null) mails.add(toMail(extra));
            }
        }
        return mails;
    }

    private static Mail toMail(emu.grasscutter.config.ConfigContainer.JoinOptions.Mail config) {
        Mail mail = new Mail();
        mail.mailContent.title = config.title;
        mail.mailContent.sender = config.sender;
        mail.mailContent.content = config.content;
        if (config.items != null) mail.itemList.addAll(Arrays.asList(config.items));
        mail.importance = 1;
        return mail;
    }
}
