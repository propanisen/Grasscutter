package emu.grasscutter.game.player;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.codex.CodexAnimalData;
import emu.grasscutter.data.excels.monster.MonsterData;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.proto.QueryCodexMonsterBeKilledNumRspOuterClass.QueryCodexMonsterBeKilledNumRsp;
import emu.grasscutter.server.packet.send.PacketQueryCodexMonsterBeKilledNumRsp;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

@ResourceLock("GameData")
class CodexCreatureCountTest {
    private static final int SLIME = 990000101, FOX = 990000201;

    @Test
    void variantsCountForTheirEntryAndAnimalsAsCaught() throws Exception {
        var entries = GameData.getCodexAnimalDataMap();
        entries.put(SLIME, entry(SLIME, 990101, "CODEX_COUNT_TYPE_KILL"));
        entries.put(FOX, entry(FOX, 990201, "CODEX_COUNT_TYPE_CAPTURE"));
        try {
            var player =
                    new Player() {
                        @Override
                        public void sendPacket(BasePacket packet) {}

                        @Override
                        public void save() {}
                    };
            var codex = new PlayerCodex(player);
            codex.countCreature(monster(SLIME, 990101));
            codex.countCreature(monster(SLIME + 1, 990101));
            codex.countCreature(monster(FOX, 990201));
            codex.countCreature(monster(990000999, 990999));
            assertEquals(java.util.Map.of(SLIME, 2, FOX, 1), codex.getUnlockedAnimal());

            var field = Player.class.getDeclaredField("codex");
            field.setAccessible(true);
            field.set(player, codex);
            var answer =
                    QueryCodexMonsterBeKilledNumRsp.parseFrom(
                            new PacketQueryCodexMonsterBeKilledNumRsp(
                                            player, List.of(SLIME, 990000301, FOX))
                                    .getData());
            assertEquals(List.of(SLIME, FOX), answer.getCodexIdListList());
            assertEquals(List.of(2, 0), answer.getBeKilledNumListList());
            assertEquals(List.of(0, 1), answer.getBeCapturedNumListList());
        } finally {
            entries.remove(SLIME);
            entries.remove(FOX);
        }
    }

    private static CodexAnimalData entry(int id, int describe, String count) {
        return new Gson()
                .fromJson(
                        "{\"Id\":%d,\"describeId\":%d,\"countType\":\"%s\"}"
                                .formatted(id, describe, count),
                        CodexAnimalData.class);
    }

    private static MonsterData monster(int id, int describe) {
        return new Gson()
                .fromJson("{\"id\":%d,\"describeId\":%d}".formatted(id, describe), MonsterData.class);
    }
}
