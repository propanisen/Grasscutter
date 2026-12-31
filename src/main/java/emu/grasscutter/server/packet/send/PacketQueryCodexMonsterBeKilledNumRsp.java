package emu.grasscutter.server.packet.send;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.codex.CodexAnimalData.CountType;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.QueryCodexMonsterBeKilledNumRspOuterClass.QueryCodexMonsterBeKilledNumRsp;
import java.util.List;

public class PacketQueryCodexMonsterBeKilledNumRsp extends BasePacket {

    public PacketQueryCodexMonsterBeKilledNumRsp(Player player, List<Integer> codexList) {
        super(PacketOpcodes.QueryCodexMonsterBeKilledNumRsp);
        QueryCodexMonsterBeKilledNumRsp.Builder proto =
                QueryCodexMonsterBeKilledNumRsp.newBuilder();

        var counts = player.getCodex().getUnlockedAnimal();
        for (int id : codexList) {
            var entry = GameData.getCodexAnimalDataMap().get(id);
            Integer count = counts.get(id);
            if (entry == null || count == null) continue;
            boolean killed = entry.getCountType() == CountType.CODEX_COUNT_TYPE_KILL;
            proto.addCodexIdList(id)
                    .addBeKilledNumList(killed ? count : 0)
                    .addBeCapturedNumList(killed ? 0 : count);
        }

        this.setData(proto);
    }
}
