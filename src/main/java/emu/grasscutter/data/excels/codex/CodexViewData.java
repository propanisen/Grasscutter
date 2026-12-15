package emu.grasscutter.data.excels.codex;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.Getter;

/**
 * A viewpoint of the archive, unlocked at the viewpoint gadget {@code groupId}/{@code configId}.
 */
@ResourceType(name = {"ViewCodexExcelConfigData.json"})
@Getter
public class CodexViewData extends GameResource {
    private static final Map<Long, CodexViewData> BY_GADGET = new ConcurrentHashMap<>();

    @SerializedName(value = "id", alternate = "Id")
    private int Id;

    private int sceneId;
    private int groupId;
    private int configId;
    private int gadgetId;

    @Override
    public int getId() {
        return Id;
    }

    /** The viewpoint placed at this group gadget, or null. */
    public static CodexViewData byGadget(int groupId, int configId) {
        return BY_GADGET.get(key(groupId, configId));
    }

    private static long key(int groupId, int configId) {
        return ((long) groupId << 32) | (configId & 0xffffffffL);
    }

    @Override
    public void onLoad() {
        GameData.getCodexViewDataMap().put(this.Id, this);
        BY_GADGET.put(key(this.groupId, this.configId), this);
    }
}
