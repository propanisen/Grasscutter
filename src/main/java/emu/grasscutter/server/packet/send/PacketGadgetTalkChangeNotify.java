package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GadgetTalkChangeNotifyOuterClass.GadgetTalkChangeNotify;

/** Which talk a device offers now. */
public final class PacketGadgetTalkChangeNotify extends BasePacket {
    public PacketGadgetTalkChangeNotify(EntityGadget gadget) {
        super(PacketOpcodes.GadgetTalkChangeNotify);
        this.setData(
                GadgetTalkChangeNotify.newBuilder()
                        .setGadgetEntityId(gadget.getId())
                        .setCurGadgetTalkState(gadget.getTalkState()));
    }
}
