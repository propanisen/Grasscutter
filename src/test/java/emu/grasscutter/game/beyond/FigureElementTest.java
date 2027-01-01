package emu.grasscutter.game.beyond;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.avatar.AvatarData;
import emu.grasscutter.data.excels.avatar.AvatarSkillData;
import emu.grasscutter.data.excels.avatar.AvatarSkillDepotData;
import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ElementType;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.utils.JsonUtils;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;

/** The Wonderland figures fight in Teyvat with the element of the Traveler. */
@ExtendWith(ServerResourceFixture.class)
class FigureElementTest {
    private static final int TRAVELER = 10000007;
    private static final int FIGURE = 10000118;
    // The order of the figures in the game data; the Traveler has another one.
    private static final List<ElementType> ORDER =
            List.of(
                    ElementType.None,
                    ElementType.Fire,
                    ElementType.Water,
                    ElementType.Electric,
                    ElementType.Ice,
                    ElementType.Wind,
                    ElementType.Rock,
                    ElementType.Grass);

    private final Map<Integer, AvatarData> avatars = new HashMap<>();
    private final Map<Integer, AvatarSkillDepotData> depots = new HashMap<>();
    private final Map<Integer, AvatarSkillData> skills = new HashMap<>();

    @BeforeEach
    void data() {
        character(TRAVELER, 701);
        character(FIGURE, 11801);
    }

    @AfterEach
    void restore() {
        avatars.forEach((id, old) -> put(GameData.getAvatarDataMap(), id, old));
        skills.forEach((id, old) -> put(GameData.getAvatarSkillDataMap(), id, old));
        depots.forEach((id, old) -> put(GameData.getAvatarSkillDepotDataMap(), id, old));
    }

    @Test
    void theFigureFollowsTheTravelerAndNeverLeadsIt() {
        var player = new TestPlayer();
        var traveler = player.add(TRAVELER);
        var figure = player.add(FIGURE);

        assertTrue(traveler.changeElement(ElementType.Fire, false));
        assertEquals(702, traveler.getSkillDepotId());
        assertEquals(11802, figure.getSkillDepotId());

        assertTrue(traveler.changeElement(ElementType.Wind, false));
        assertEquals(704, traveler.getSkillDepotId());
        assertEquals(11806, figure.getSkillDepotId());
        assertTrue(traveler.changeElement(ElementType.Fire, false));

        assertTrue(figure.changeElement(ElementType.Grass, false));
        assertEquals(11808, figure.getSkillDepotId());
        assertEquals(ElementType.Fire, player.getMainCharacterElement());
        assertEquals(702, traveler.getSkillDepotId());

        // The next login puts it right again.
        BeyondAvatarSystem.followTraveler(player, false);
        assertEquals(11802, figure.getSkillDepotId());
    }

    private void character(int id, int firstDepot) {
        var list = new ArrayList<Integer>();
        for (int depot = firstDepot; depot < firstDepot + 8; depot++) {
            list.add(depot);
            var element = ORDER.get(depot - firstDepot);
            var skill =
                    JsonUtils.decode(
                            "{\"id\":%d,\"costElemType\":\"%s\",\"costElemVal\":60}"
                                    .formatted(depot, element),
                            AvatarSkillData.class);
            skills.put(depot, GameData.getAvatarSkillDataMap().put(depot, skill));
            var data =
                    JsonUtils.decode(
                            "{\"id\":%d,\"energySkill\":%<d,\"skills\":[],\"inherentProudSkillOpens\":[]}"
                                    .formatted(depot),
                            AvatarSkillDepotData.class);
            data.onLoad();
            depots.put(depot, GameData.getAvatarSkillDepotDataMap().put(depot, data));
        }
        var data =
                JsonUtils.decode(
                        "{\"id\":%d,\"skillDepotId\":%d,\"candSkillDepotIds\":%s}"
                                .formatted(id, firstDepot, list),
                        AvatarData.class);
        avatars.put(id, GameData.getAvatarDataMap().put(id, data));
    }

    private static <T> void put(
            it.unimi.dsi.fastutil.ints.Int2ObjectMap<T> map, int id, T previous) {
        if (previous == null) map.remove(id);
        else map.put(id, previous);
    }

    private static final class TestPlayer extends Player {
        TestPlayer() {
            setUid(1099);
        }

        TestAvatar add(int id) {
            var avatar = new TestAvatar(id, this);
            getAvatars().getAvatars().put(id, avatar);
            return avatar;
        }

        @Override
        public int getMainCharacterId() {
            return TRAVELER;
        }

        @Override
        public void sendPacket(BasePacket packet) {}
    }

    /** Keeps only the skill depot; stats and skills have their own tests. */
    private static final class TestAvatar extends Avatar {
        private final int id;
        private final Player player;
        private int depot;

        TestAvatar(int id, Player player) {
            this.id = id;
            this.player = player;
        }

        @Override
        public int getAvatarId() {
            return id;
        }

        @Override
        public AvatarData getAvatarData() {
            return GameData.getAvatarDataMap().get(id);
        }

        @Override
        public Player getPlayer() {
            return player;
        }

        @Override
        public int getSkillDepotId() {
            return depot;
        }

        @Override
        public void setSkillDepotData(AvatarSkillDepotData skillDepot, boolean notify) {
            depot = skillDepot.getId();
        }

        @Override
        public void recalcStats(boolean forceSendAbilityChange) {}

        @Override
        public void save() {}
    }
}
