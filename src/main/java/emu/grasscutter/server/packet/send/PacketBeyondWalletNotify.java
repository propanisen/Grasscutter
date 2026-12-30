package emu.grasscutter.server.packet.send;

import static emu.grasscutter.game.beyond.BeyondInventorySystem.*;

import emu.grasscutter.game.beyond.BeyondPlayerProfiles;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.PlayerPropNotifyOuterClass.PlayerPropNotify;
import emu.grasscutter.net.proto.PropValueOuterClass.PropValue;
import java.util.Map;

/**
 * The Miliastra currencies. Like Mora the client shows them from player properties, not from the
 * Miliastra inventory.
 */
public final class PacketBeyondWalletNotify extends BasePacket {
    /**
     * Item to player property, read off in the game. For 231, 241 and 244 the game subtracts the
     * next property (10064, 10077, 10083), which stays 0 here.
     */
    private static final Map<Integer, Integer> PROPERTIES =
            Map.of(
                    231, 10063, 232, 10065, 233, 10069, 234, 10061, SPECTRAL_CRYSTAL, 10076,
                    FESTIVE_CORE, 10082);

    private static final int WONDERLAND_LEVEL = 10073;
    private static final int CREATOR_LEVEL = 10074;

    /** The festive keys come back with time in the game; here a new hall does not use one up. */
    private static final int FESTIVE_KEYS = 10060;

    private static final int MAX_FESTIVE_KEYS = 2;

    public PacketBeyondWalletNotify(Player player) {
        super(PacketOpcodes.PlayerPropNotify);
        var materials = player.getBeyondInventory().getMaterials();
        var data = PlayerPropNotify.newBuilder();
        PROPERTIES.forEach((item, property) -> put(data, property, materials.getOrDefault(item, 0)));
        put(data, WONDERLAND_LEVEL, BeyondPlayerProfiles.LEVEL);
        put(data, CREATOR_LEVEL, BeyondPlayerProfiles.CREATOR_LEVEL);
        put(data, FESTIVE_KEYS, MAX_FESTIVE_KEYS);
        setData(data);
    }

    private static void put(PlayerPropNotify.Builder data, int property, int value) {
        data.putPropMap(
                property,
                PropValue.newBuilder().setType(property).setIval(value).setVal(value).build());
    }
}
