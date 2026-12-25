package emu.grasscutter.game.ability;

import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.entity.EntityAvatar;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.FightProperty;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.server.packet.send.PacketServerGlobalValueChangeNotify;
import java.util.Map;

/** Mirrors Skirk's Serpent's Subtlety into the values her abilities read. */
public final class SkirkCunningHelper {
    public static final float BAR_MAX = 100.0f;
    private static final String NYX_KEY = "NyxValue";
    private static final String NYX_MAX = "NyxValueMax";
    private static final String NYX_MIN = "NyxValueMin";
    private static final String CUR_SPECIAL_GV = "_SKIRKNEW_CUR_SPECIAL_ENERGY";
    private static final String OVERFLOW_GV = "_SKIRKNEW_CUR_SPECIAL_ENERGY_OVERFLOW";

    private SkirkCunningHelper() {}

    public static boolean isSkirk(GameEntity gameEntity) {
        if (!(gameEntity instanceof EntityAvatar)) {
            return false;
        }
        EntityAvatar entityAvatar = (EntityAvatar) gameEntity;
        Avatar avatar = entityAvatar.getAvatar();
        return avatar != null && avatar.getAvatarId() == 10000114;
    }

    public static void syncNyxFromSpecial(GameEntity gameEntity) {
        if (gameEntity == null) {
            return;
        }
        Map map = gameEntity.getGlobalAbilityValues();
        map.put(NYX_MIN, Float.valueOf(0.0f));
        map.put(NYX_MAX, Float.valueOf(100.0f));
        float f = gameEntity.getFightProperty(FightProperty.FIGHT_PROP_CUR_SPECIAL_ENERGY);
        float f2 = Math.max(0.0f, Math.min(100.0f, f));
        Float f3 = (Float) map.get(NYX_KEY);
        Float f4 = (Float) map.get(CUR_SPECIAL_GV);
        boolean bl = f3 == null || Math.abs(f3.floatValue() - f2) >= 0.05f;
        boolean bl2 = f4 == null || Math.abs(f4.floatValue() - f2) >= 0.05f;
        map.put(NYX_KEY, Float.valueOf(f2));
        map.put(CUR_SPECIAL_GV, Float.valueOf(f2));
        map.put(OVERFLOW_GV, Float.valueOf(f2));
        map.put("_ABILITY_Mavuika_BurstEnergy", Float.valueOf(f2));
        if (bl || bl2) {
            gameEntity.onAbilityValueUpdate();
        }
        Player player = null;
        if (gameEntity.getScene() != null) {
            player = gameEntity.getScene().getHost();
        }
        if (player == null && gameEntity instanceof EntityAvatar) {
            EntityAvatar entityAvatar = (EntityAvatar) gameEntity;
            player = entityAvatar.getPlayer();
        }
        if (player != null && (bl || bl2)) {
            player.sendPacket(
                    (BasePacket) new PacketServerGlobalValueChangeNotify(gameEntity, NYX_KEY, f2));
            player.sendPacket(
                    (BasePacket)
                            new PacketServerGlobalValueChangeNotify(
                                    gameEntity, CUR_SPECIAL_GV, f2));
            player.sendPacket(
                    (BasePacket)
                            new PacketServerGlobalValueChangeNotify(gameEntity, OVERFLOW_GV, f2));
            player.sendPacket(
                    (BasePacket)
                            new PacketServerGlobalValueChangeNotify(
                                    gameEntity, "_ABILITY_Mavuika_BurstEnergy", f2));
        }
    }
}
