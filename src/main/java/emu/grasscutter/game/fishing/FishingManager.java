package emu.grasscutter.game.fishing;

import com.google.protobuf.MessageLite;
import emu.grasscutter.GameConstants;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.fishing.FishBaitData;
import emu.grasscutter.game.entity.EntityFish;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.entity.gadget.GadgetFishPool;
import emu.grasscutter.game.inventory.GameItem;
import emu.grasscutter.game.inventory.MaterialType;
import emu.grasscutter.game.player.*;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.props.FightProperty;
import emu.grasscutter.game.quest.enums.QuestContent;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.AbilityControlBlockOuterClass.AbilityControlBlock;
import emu.grasscutter.net.proto.AbilityEmbryoOuterClass.AbilityEmbryo;
import emu.grasscutter.net.proto.EnterFishingRspOuterClass.EnterFishingRsp;
import emu.grasscutter.net.proto.FishAttractNotifyOuterClass.FishAttractNotify;
import emu.grasscutter.net.proto.FishBattleBeginRspOuterClass.FishBattleBeginRsp;
import emu.grasscutter.net.proto.FishBattleEndRspOuterClass.FishBattleEndRsp;
import emu.grasscutter.net.proto.FishBattleResultOuterClass.FishBattleResult;
import emu.grasscutter.net.proto.FishBiteRspOuterClass.FishBiteRsp;
import emu.grasscutter.net.proto.FishCastRodRspOuterClass.FishCastRodRsp;
import emu.grasscutter.net.proto.FishChosenNotifyOuterClass.FishChosenNotify;
import emu.grasscutter.net.proto.FishEscapeNotifyOuterClass.FishEscapeNotify;
import emu.grasscutter.net.proto.FishEscapeReasonOuterClass.FishEscapeReason;
import emu.grasscutter.net.proto.FishNoRewardReasonOuterClass.FishNoRewardReason;
import emu.grasscutter.net.proto.FishPoolDataNotifyOuterClass.FishPoolDataNotify;
import emu.grasscutter.net.proto.ItemParamOuterClass.ItemParam;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.VisionTypeOuterClass.VisionType;
import emu.grasscutter.scripts.constants.EventType;
import emu.grasscutter.scripts.data.ScriptArgs;
import emu.grasscutter.server.packet.send.PacketAbilityChangeNotify;
import emu.grasscutter.utils.Utils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import javax.annotation.Nullable;
import lombok.Getter;

/**
 * Fishing of one player: enter a spot, cast, a fish takes an interest, bites, and the pull decides.
 * The client plays the fish and the pull; the server says which fish comes and gives the catch.
 */
public final class FishingManager extends BasePlayerManager {
    private static final int MAX_DISTANCE = 30;

    /** The client ignores the choice of a fish that it has not finished loading. */
    private static final long FISH_LOAD_TIME = 3000;

    /** A chosen fish bites after a few seconds; one that never does is given up. */
    private static final long BITE_TIME = 20000;

    private static final long PUT_AWAY_TIME = 1000;

    /** A character that has just come onto the field does not take up the rod yet. */
    private static final long SWITCH_TIME = 900;

    enum Phase {
        NONE,
        ENTERING,
        READY,
        CAST,
        CHOSEN,
        BITTEN,
        BATTLE
    }

    @Getter private transient volatile EntityGadget pool;
    @Getter private transient Phase phase = Phase.NONE;
    private transient FishBaitData bait;
    private transient Position baitPosition;
    private transient EntityFish chosen;
    private transient long phaseSince;

    /** The character to go back to after fishing, 0 if the Traveler was already on the field. */
    private transient long previousAvatar;

    /** The Traveler has just been put on the field. */
    private transient boolean switched;

    /** The Traveler was not in the party and fishes in a party of one. */
    private transient boolean ownParty;

    public FishingManager(Player player) {
        super(player);
    }

    private void setPhase(Phase phase) {
        Grasscutter.getLogger()
                .debug("[Fishing] uid={} {} -> {}", player.getUid(), this.phase, phase);
        this.phase = phase;
        this.phaseSince = System.currentTimeMillis();
    }

    @Nullable private GadgetFishPool content() {
        var gadget = this.pool;
        return gadget != null && gadget.getContent() instanceof GadgetFishPool p ? p : null;
    }

    /** Answers a player who wants to fish at a spot, at once or after changing the character. */
    public synchronized void requestEnter(int poolEntityId) {
        int retcode = this.enter(poolEntityId);
        if (retcode == Retcode.RET_SUCC_VALUE && this.switched) {
            this.switched = false;
            this.setPhase(Phase.ENTERING);
            return;
        }
        this.answerEnter(poolEntityId, retcode);
    }

    private void answerEnter(int poolEntityId, int retcode) {
        player.sendPacket(
                packet(
                        PacketOpcodes.EnterFishingRsp,
                        EnterFishingRsp.newBuilder()
                                .setFishPoolId(poolEntityId)
                                .setRetcode(retcode)));
        if (retcode == Retcode.RET_SUCC_VALUE) this.sendAbilities(true);
    }

    /** Returns a retcode. */
    private int enter(int poolEntityId) {
        var entity = player.getScene().getEntityById(poolEntityId);
        if (!(entity instanceof EntityGadget gadget)
                || !(gadget.getContent() instanceof GadgetFishPool))
            return Retcode.RET_ENTITY_NOT_EXIST_VALUE;
        if (gadget.getPosition().computeDistance(player.getPosition()) > MAX_DISTANCE)
            return Retcode.RET_FISHING_MAX_DISTANCE_VALUE;
        int retcode = this.switchToTraveler();
        if (retcode != Retcode.RET_SUCC_VALUE) return retcode;
        this.pool = gadget;
        this.reset();
        return Retcode.RET_SUCC_VALUE;
    }

    private static boolean isTraveler(int avatarId) {
        return avatarId == GameConstants.MAIN_CHARACTER_MALE
                || avatarId == GameConstants.MAIN_CHARACTER_FEMALE;
    }

    /**
     * Only the Traveler can hold a rod: no other character has the animations, and the client then
     * stops without a word. Returns a retcode.
     */
    private int switchToTraveler() {
        var team = player.getTeamManager();
        var current = team.getCurrentAvatarEntity();
        if (current == null) return Retcode.RET_CAN_NOT_FIND_AVATAR_VALUE;
        if (isTraveler(current.getAvatar().getAvatarId())) return Retcode.RET_SUCC_VALUE;

        long before = current.getAvatar().getGuid();
        var member =
                team.getActiveTeam().stream()
                        .map(entity -> entity.getAvatar())
                        .filter(avatar -> isTraveler(avatar.getAvatarId()))
                        .findFirst()
                        .orElse(null);
        var traveler =
                member != null
                        ? member
                        : player.getAvatars().getAvatarById(player.getMainCharacterId());
        if (traveler == null) return Retcode.RET_CAN_NOT_FIND_AVATAR_VALUE;
        if (traveler.getFightProperty(FightProperty.FIGHT_PROP_CUR_HP) <= 0)
            return Retcode.RET_AVATAR_NOT_ALIVE_VALUE;

        if (member != null) team.changeAvatar(traveler.getGuid());
        else {
            // Another mode already lends the player a party; leave that one alone.
            if (team.isUsingTrialTeam() || team.hasTemporaryTeam())
                return Retcode.RET_CAN_NOT_FIND_AVATAR_VALUE;
            team.setupTemporaryTeam(List.of(List.of(traveler.getGuid())));
            team.useTemporaryTeam(0);
            this.ownParty = true;
        }
        if (!isTraveler(team.getCurrentAvatarEntity().getAvatar().getAvatarId())) {
            this.switchBack();
            return Retcode.RET_CAN_NOT_FIND_AVATAR_VALUE;
        }
        this.previousAvatar = before;
        this.switched = true;
        return Retcode.RET_SUCC_VALUE;
    }

    private void switchBack() {
        long before = this.previousAvatar;
        this.previousAvatar = 0;
        var team = player.getTeamManager();
        if (this.ownParty) {
            this.ownParty = false;
            team.cleanTemporaryTeam();
        } else if (!isTraveler(team.getCurrentAvatarEntity().getAvatar().getAvatarId())) return;
        if (before != 0) team.changeAvatar(before);
    }

    /** Gives the client the abilities it fishes with; sent after the answer to entering. */
    public synchronized void sendAbilities(boolean fishing) {
        var data = this.content() == null ? null : this.content().getData();
        var team = player.getTeamManager().getEntity();
        var avatar = player.getTeamManager().getCurrentAvatarEntity();
        if (avatar != null)
            player.sendPacket(
                    new PacketAbilityChangeNotify(
                            avatar.getId(),
                            with(
                                    avatar.getAbilityControlBlock(),
                                    fishing && data != null ? data.getAbilityGroup() : null)));
        if (team != null)
            player.sendPacket(
                    new PacketAbilityChangeNotify(
                            team.getId(),
                            with(
                                    player.getTeamManager().getAbilityControlBlock(),
                                    fishing && data != null ? data.getTeamAbilityGroup() : null)));
    }

    private static AbilityControlBlock with(AbilityControlBlock block, @Nullable String group) {
        if (group == null) return block;
        var builder = block.toBuilder();
        int id = block.getAbilityEmbryoListCount();
        for (var ability : WidgetPetHelper.abilitiesOf(group)) {
            builder.addAbilityEmbryoList(
                    AbilityEmbryo.newBuilder()
                            .setAbilityId(++id)
                            .setAbilityNameHash(Utils.abilityHash(ability))
                            .setAbilityOverrideNameHash(GameConstants.DEFAULT_ABILITY_NAME));
        }
        return builder.build();
    }

    private void reset() {
        this.bait = null;
        this.baitPosition = null;
        this.chosen = null;
        this.setPhase(this.pool == null ? Phase.NONE : Phase.READY);
    }

    public synchronized void exit() {
        if (this.pool == null) return;
        this.sendAbilities(false);
        this.pool = null;
        this.reset();
    }

    /** Returns a retcode. */
    public synchronized int cast(Position position, int rodId, int baitId) {
        if (this.pool == null) return Retcode.RET_NOT_IN_FISHING_VALUE;
        var data = GameData.getFishBaitDataMap().get(baitId);
        if (data == null || player.getInventory().getItemCountById(baitId) <= 0)
            return Retcode.RET_FISH_BAIT_LIMIT_VALUE;
        if (isType(rodId, MaterialType.MATERIAL_FISH_ROD)) player.setLastFishRodId(rodId);
        this.bait = data;
        this.baitPosition = position;
        this.chosen = null;
        this.setPhase(Phase.CAST);
        return Retcode.RET_SUCC_VALUE;
    }

    private static boolean isType(int itemId, MaterialType type) {
        var item = GameData.getItemDataMap().get(itemId);
        return item != null && item.getMaterialType() == type;
    }

    /** Called about once a second by the spot. */
    public synchronized void onTick() {
        long waited = System.currentTimeMillis() - this.phaseSince;
        if (this.pool == null) {
            // The Traveler puts the rod away first.
            if (waited >= PUT_AWAY_TIME && (this.previousAvatar != 0 || this.ownParty))
                this.switchBack();
            return;
        }
        if (player.getScene().getEntityById(this.pool.getId()) != this.pool) {
            this.exit();
            return;
        }
        switch (this.phase) {
            case ENTERING -> {
                if (waited >= SWITCH_TIME) {
                    this.setPhase(Phase.READY);
                    this.answerEnter(this.pool.getId(), Retcode.RET_SUCC_VALUE);
                }
            }
            case CAST -> {
                if (waited >= 1000) this.lure();
            }
            case CHOSEN -> {
                if (waited >= BITE_TIME) {
                    this.chosen = null;
                    this.setPhase(Phase.CAST);
                }
            }
            case BITTEN -> {
                // Not pulled in time: the fish lets go and the bait stays out.
                if (waited > (this.chosen.getFishData().getBiteTimeout() + 1) * 1000L) {
                    this.sendEscape(FishEscapeReason.FishEscapeReason_FISH_ESCAPE_UNHOOK);
                    this.chosen = null;
                    this.setPhase(Phase.CAST);
                }
            }
            default -> {}
        }
    }

    private void lure() {
        var spot = this.content();
        if (spot == null) return;
        var near = new ArrayList<EntityFish>();
        for (var fish : spot.getFish()) {
            var data = fish.getFishData();
            double x = fish.getPosition().getX() - this.baitPosition.getX();
            double z = fish.getPosition().getZ() - this.baitPosition.getZ();
            if (data.likes(this.bait)
                    && fish.getAge() >= FISH_LOAD_TIME
                    && Math.hypot(x, z) <= data.getAttractRange()) near.add(fish);
        }
        if (near.isEmpty()) return;
        this.chosen = near.get(ThreadLocalRandom.current().nextInt(near.size()));
        var attract =
                FishAttractNotify.newBuilder()
                        .setUid(player.getUid())
                        .setPos(this.baitPosition.toProto());
        near.forEach(fish -> attract.addFishIdList(fish.getId()));
        player.getScene().broadcastPacket(packet(PacketOpcodes.FishAttractNotify, attract));
        player.sendPacket(
                packet(
                        PacketOpcodes.FishChosenNotify,
                        FishChosenNotify.newBuilder().setFishId(this.chosen.getId())));
        this.setPhase(Phase.CHOSEN);
    }

    private void sendEscape(FishEscapeReason reason) {
        player.getScene()
                .broadcastPacket(
                        packet(
                                PacketOpcodes.FishEscapeNotify,
                                FishEscapeNotify.newBuilder()
                                        .addFishIdList(this.chosen.getId())
                                        .setPos(this.baitPosition.toProto())
                                        .setReason(reason)
                                        .setUid(player.getUid())));
    }

    /** The chosen fish has reached the bait. */
    public synchronized void bite() {
        boolean expected = this.phase == Phase.CHOSEN;
        if (expected) this.setPhase(Phase.BITTEN);
        player.sendPacket(
                packet(
                        PacketOpcodes.FishBiteRsp,
                        FishBiteRsp.newBuilder()
                                .setRetcode(
                                        expected
                                                ? Retcode.RET_SUCC_VALUE
                                                : Retcode.RET_FISH_STATE_ERROR_VALUE)));
    }

    public synchronized void beginBattle() {
        int retcode = Retcode.RET_FISH_STATE_ERROR_VALUE;
        if (this.chosen != null
                && (this.phase == Phase.BITTEN || this.phase == Phase.CHOSEN)
                && player.getScene().getEntityById(this.chosen.getId()) == this.chosen) {
            // The bait is gone once the fish has it, caught or not.
            if (player.getInventory().removeItemById(this.bait.getId(), 1)) {
                retcode = Retcode.RET_SUCC_VALUE;
                this.setPhase(Phase.BATTLE);
            } else retcode = Retcode.RET_FISH_BAIT_LIMIT_VALUE;
        }
        player.sendPacket(
                packet(
                        PacketOpcodes.FishBattleBeginRsp,
                        FishBattleBeginRsp.newBuilder().setRetcode(retcode)));
    }

    public synchronized void endBattle(FishBattleResult result) {
        var rsp = FishBattleEndRsp.newBuilder().setBattleResult(result);
        var spot = this.content();
        if (spot != null
                && this.phase != Phase.BATTLE
                && result == FishBattleResult.FishBattleResult_FISH_BATTLE_RESULT_CANCEL) {
            // The line was pulled in before a fish had it.
            player.sendPacket(packet(PacketOpcodes.FishBattleEndRsp, rsp));
            this.reset();
            return;
        }
        if (this.phase != Phase.BATTLE || spot == null) {
            player.sendPacket(
                    packet(
                            PacketOpcodes.FishBattleEndRsp,
                            rsp.setRetcode(Retcode.RET_FISH_STATE_ERROR_VALUE)));
            return;
        }
        var fish = this.chosen;
        boolean caught = result == FishBattleResult.FishBattleResult_FISH_BATTLE_RESULT_SUCC;
        if (caught) {
            var items = this.rewards(fish);
            if (player.getInventory().addItems(items, ActionReason.Gather).allAccepted()) {
                items.forEach(
                        item ->
                                rsp.addRewardItemList(
                                        ItemParam.newBuilder()
                                                .setItemId(item.getItemId())
                                                .setCount(item.getCount())));
                rsp.setIsGotReward(true);
            } else
                rsp.setNoRewardReason(FishNoRewardReason.FishNoRewardReason_FISH_NO_REWARD_BAG_LIMIT);
            this.remember(spot.getPoolId());
        }
        player.sendPacket(packet(PacketOpcodes.FishBattleEndRsp, rsp));
        if (caught) {
            player.getCodex().countCreature(fish.getMonsterData());
            player.getScene().removeEntity(fish, VisionType.VisionType_VISION_FISH_QTE_SUCC);
            player.getScene()
                    .broadcastPacket(
                            packet(
                                    PacketOpcodes.FishPoolDataNotify,
                                    FishPoolDataNotify.newBuilder()
                                            .setEntityId(this.pool.getId())
                                            .setTodayFishNum(spot.caughtToday())));
            player.getQuestManager()
                    .queueEvent(
                            QuestContent.QUEST_CONTENT_FISHING_SUCC,
                            fish.getFishData().isOrnamental() ? 2 : 1,
                            spot.getPoolId());
        }
        player.getScene()
                .getScriptManager()
                .callEvent(
                        new ScriptArgs(
                                this.pool.getGroupId(),
                                EventType.EVENT_FISHING_QTE_FINISH,
                                this.pool.getConfigId(),
                                result.getNumber()));
        this.reset();
    }

    private List<GameItem> rewards(EntityFish fish) {
        var items = new ArrayList<GameItem>();
        var reward = GameData.getRewardDataMap().get(fish.getFishData().getRewardId());
        if (reward != null)
            reward.getAllRewardItems().stream()
                    .filter(item -> item.getId() > 0 && item.getCount() > 0)
                    .forEach(item -> items.add(new GameItem(item.getId(), item.getCount())));
        if (items.isEmpty()) items.add(new GameItem(fish.getFishData().getItemId(), 1));
        return items;
    }

    private void remember(int poolId) {
        var host = player.getWorld().getHost();
        var pools = new HashMap<>(host.getFishPools());
        pools.computeIfAbsent(poolId, k -> new FishPoolRecord()).add(Utils.getCurrentSeconds());
        host.setFishPools(pools);
    }

    public static BasePacket packet(int opcode, MessageLite.Builder data) {
        var packet = new BasePacket(opcode);
        packet.setData(data);
        return packet;
    }
}
