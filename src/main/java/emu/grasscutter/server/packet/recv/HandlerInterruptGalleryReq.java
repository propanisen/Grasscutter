package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.activity.leylinechallenge.StygianProtocol;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.server.game.GameSession;

/** The number of the answer is not known for 7.3; the stop message itself ends the gallery. */
@Opcodes(PacketOpcodes.InterruptGalleryReq)
public class HandlerInterruptGalleryReq extends PacketHandler {
    private static final int GALLERY_ID = 14;

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var scene = session.getPlayer().getScene();
        var gallery = StygianProtocol.fields(payload).get(GALLERY_ID);
        if (scene != null && gallery != null) scene.getGalleries().interrupt(gallery);
    }
}
