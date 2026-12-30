package emu.grasscutter.server.packet.send;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.beyond.BeyondInventorySystem;
import emu.grasscutter.game.inventory.GameItem;
import emu.grasscutter.game.inventory.InventoryGrantBuilder;
import emu.grasscutter.game.mail.Mail;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.EquipParamOuterClass;
import emu.grasscutter.net.proto.GetMailItemRspOuterClass.GetMailItemRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import java.util.*;

public class PacketGetMailItemRsp extends BasePacket {

    public PacketGetMailItemRsp(Player player, List<Integer> mailList) {
        super(PacketOpcodes.GetMailItemRsp);
        List<Mail> claimedMessages = new ArrayList<>();
        GetMailItemRsp.Builder proto = GetMailItemRsp.newBuilder();

        synchronized (player) {
            int refusal = Retcode.RET_SUCC_VALUE;
            for (int mailId : mailList) {
                Mail message = player.getMail(mailId);
                if (message == null
                        || message.isAttachmentGot
                        || message.itemList == null
                        || message.itemList.isEmpty()) continue;

                // Validate the whole message before inventory can admit any of its attachments.
                List<GameItem> attachments = new ArrayList<>();
                // The Miliastra items have their own inventory.
                List<Mail.MailItem> wonderland = new ArrayList<>();
                try {
                    for (Mail.MailItem mailItem : message.itemList) {
                        if (mailItem == null)
                            throw new IllegalArgumentException("Missing attachment");
                        if (BeyondInventorySystem.isMiliastraItem(mailItem.itemId)) {
                            wonderland.add(mailItem);
                            continue;
                        }
                        attachments.addAll(
                                InventoryGrantBuilder.create(
                                        GameData.getItemDataMap().get(mailItem.itemId),
                                        mailItem.itemCount,
                                        mailItem.itemLevel));
                    }
                } catch (IllegalArgumentException invalidAttachment) {
                    refusal = Retcode.RET_MAIL_MATERIAL_ID_INVALID_VALUE;
                    continue;
                }

                var received =
                        attachments.isEmpty()
                                ? null
                                : player.getInventory()
                                        .addItems(attachments, ActionReason.MailAttachment);
                if (received != null && !received.allAccepted()) {
                    refusal =
                            received.entries().isEmpty()
                                    ? Retcode.RET_FAIL_VALUE
                                    : switch (received.entries().getFirst().status()) {
                                        case CAPACITY_FULL ->
                                                Retcode.RET_PACK_EXCEED_MAX_WEIGHT_VALUE;
                                        case STACK_LIMIT -> Retcode.RET_ITEM_EXCEED_LIMIT_VALUE;
                                        default -> Retcode.RET_FAIL_VALUE;
                                    };
                    continue;
                }

                if (!wonderland.isEmpty()) {
                    var amounts = new LinkedHashMap<Integer, Integer>();
                    for (var item : wonderland)
                        amounts.merge(item.itemId, item.itemCount, Integer::sum);
                    BeyondInventorySystem.grant(player, amounts);
                }
                message.isAttachmentGot = true;
                player.replaceMailByIndex(mailId, message);
                claimedMessages.add(message);
                proto.addMailIdList(player.getMailHandler().toClientMailId(mailId));
                for (Mail.MailItem mailItem : message.itemList) {
                    proto.addItemList(
                            EquipParamOuterClass.EquipParam.newBuilder()
                                    .setItemId(mailItem.itemId)
                                    .setItemNum(mailItem.itemCount)
                                    .setItemLevel(mailItem.itemLevel)
                                    .setPromoteLevel(
                                            GameItem.getMinPromoteLevel(mailItem.itemLevel)));
                }
            }
            if (claimedMessages.isEmpty()) {
                proto.setRetcode(refusal);
            } else {
                player.save();
            }
        }

        this.setData(proto.build());
        if (!claimedMessages.isEmpty()) {
            player.getSession().send(new PacketMailChangeNotify(player, claimedMessages));
        }
    }
}
