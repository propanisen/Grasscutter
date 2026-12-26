package emu.grasscutter.game.entity.gadget.chest;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.inventory.MaterialType;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ItemUseAction.ItemUseUnlockHomeBgm;
import java.util.*;
import java.util.function.IntPredicate;

/**
 * The music records that lie in the open world. The scripts of the older regions name the record of
 * each place. Those of the newer ones do not, so a place there gives the next record of its region
 * that the player is missing.
 */
public final class MusicRecords {
    /** The drops 21920001 to 21920039 are one record each, for the places that do name theirs. */
    private static final int FIRST_DROP = 21920001;

    private static final int LAST_DROP = 21920039;

    private MusicRecords() {}

    public static boolean isRecord(String jsonName) {
        return jsonName != null
                && jsonName.startsWith("SceneObj_Area_Common_Property_Ani_Prop_BGM_");
    }

    static boolean isRecordDrop(int dropId) {
        return dropId >= FIRST_DROP && dropId <= LAST_DROP;
    }

    /** The record a place without a drop gives, or 0 if the player has them all. */
    static int next(Player player, int cityId) {
        var named = new HashSet<Integer>();
        for (int drop = FIRST_DROP; drop <= LAST_DROP; drop++) {
            named.addAll(player.getServer().getDropSystem().itemsOf(drop));
        }
        var unlocked = player.getHome().getUnlockedHomeBgmList();
        return next(
                recordsOf(cityId),
                item ->
                        named.contains(item)
                                || player.getInventory().getItemById(item) != null
                                || unlocked.contains(musicOf(item)));
    }

    static int next(SortedSet<Integer> records, IntPredicate skip) {
        for (int record : records) if (!skip.test(record)) return record;
        return 0;
    }

    private static SortedSet<Integer> recordsOf(int cityId) {
        var records = new TreeSet<Integer>();
        for (var item : GameData.getItemDataMap().values()) {
            if (item.getMaterialType() != MaterialType.MATERIAL_BGM) continue;
            var music = GameData.getHomeWorldBgmDataMap().get(musicOf(item.getId()));
            if (music != null && music.getCityId() == cityId) records.add(item.getId());
        }
        return records;
    }

    private static int musicOf(int itemId) {
        var item = GameData.getItemDataMap().get(itemId);
        if (item == null || item.getItemUseActions() == null) return 0;
        for (var action : item.getItemUseActions()) {
            if (action instanceof ItemUseUnlockHomeBgm unlock) return unlock.getI();
        }
        return 0;
    }
}
