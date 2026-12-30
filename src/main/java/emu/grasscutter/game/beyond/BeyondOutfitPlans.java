package emu.grasscutter.game.beyond;

import com.google.protobuf.InvalidProtocolBufferException;
import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.proto.BeyondCostumeSetInfo._BeyondCostumeSetInfo;
import emu.grasscutter.net.proto.BeyondExpressionInfo._BeyondExpressionInfo;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import java.util.*;

/** The outfit plans of a Miliastra figure: save, use, name, move and delete, and its quick bar. */
public final class BeyondOutfitPlans {
    /** The outfit screen offers fifty rows. */
    static final int MAX_PLANS = 50;

    private static final int MAX_NAME_LENGTH = 30;
    private static final int QUICK_BAR_SLOTS = 9;

    private BeyondOutfitPlans() {}

    /** The figure's saved state. The outfit worn before there were plans becomes plan 0. */
    public static BeyondFigureState state(Player player, Avatar avatar) {
        var state =
                player.getBeyondInventory()
                        .getFigures()
                        .computeIfAbsent(avatar.getAvatarId(), id -> new BeyondFigureState());
        if (state.getPlans().isEmpty()) {
            var worn = BeyondAvatarSystem.outfit(avatar);
            if (worn != null) {
                state.getPlans().put(0, encode(worn, 0));
                state.getPlanOrder().put(0, 0);
                state.setCurrentPlan(0);
            }
        }
        return state;
    }

    public static List<_BeyondCostumeSetInfo> plans(BeyondFigureState state) {
        var result = new ArrayList<_BeyondCostumeSetInfo>();
        new TreeMap<>(state.getPlans()).forEach((index, value) -> result.add(decode(value, index)));
        return result;
    }

    /** The figure was made anew: its new outfit replaces the plan in use. */
    static void created(Player player, Avatar avatar, _BeyondCostumeSetInfo outfit) {
        var state = state(player, avatar);
        state.getPlans().put(state.getCurrentPlan(), encode(outfit, state.getCurrentPlan()));
    }

    static Set<Integer> usedPieces(Player player, Avatar avatar) {
        var pieces = new HashSet<Integer>();
        for (var plan : plans(state(player, avatar))) {
            plan.getCostumeSet().getPieceInfoList().forEach(p -> pieces.add(p.getCostumeId()));
            plan.getMakeupSet().getPieceInfoList().forEach(p -> pieces.add(p.getCostumeId()));
        }
        return pieces;
    }

    private static String encode(_BeyondCostumeSetInfo value, int index) {
        return Base64.getEncoder()
                .encodeToString(value.toBuilder().setDataIndex(index).build().toByteArray());
    }

    private static _BeyondCostumeSetInfo decode(String value, int index) {
        try {
            return _BeyondCostumeSetInfo.parseFrom(Base64.getDecoder().decode(value)).toBuilder()
                    .setDataIndex(index)
                    .build();
        } catch (InvalidProtocolBufferException | IllegalArgumentException error) {
            return _BeyondCostumeSetInfo.newBuilder().setDataIndex(index).build();
        }
    }

    /** Saves a plan; a new one goes to the wanted row, or to the first free one. */
    public static Retcode save(
            Player player, Avatar avatar, _BeyondCostumeSetInfo value, int position) {
        int index = value.getDataIndex();
        if (index < 0 || index >= MAX_PLANS || position < 0 || position >= MAX_PLANS)
            return Retcode.RET_BEYOND_COSTUME_SETTING_INVALID;
        var valid = BeyondAvatarSystem.checkOutfit(player, avatar, value);
        if (valid != Retcode.RET_SUCC) return valid;
        synchronized (player) {
            var state = state(player, avatar);
            state.getPlans().put(index, encode(value, index));
            if (!state.getPlanOrder().containsValue(index)) {
                int row = position;
                while (state.getPlanOrder().containsKey(row)) row = (row + 1) % MAX_PLANS;
                state.getPlanOrder().put(row, index);
            }
            if (index == state.getCurrentPlan()) wear(avatar, value);
        }
        player.save();
        return Retcode.RET_SUCC;
    }

    public static Retcode use(Player player, Avatar avatar, int index) {
        synchronized (player) {
            var state = state(player, avatar);
            var plan = state.getPlans().get(index);
            if (plan == null) return Retcode.RET_BEYOND_COSTUME_SETTING_INVALID;
            state.setCurrentPlan(index);
            wear(avatar, decode(plan, index));
        }
        player.save();
        return Retcode.RET_SUCC;
    }

    private static void wear(Avatar avatar, _BeyondCostumeSetInfo outfit) {
        avatar.setBeyondCostumeSet(outfit.toByteArray());
        avatar.save();
    }

    public static Retcode rename(Player player, Avatar avatar, int index, String name) {
        if (name.isBlank() || name.length() > MAX_NAME_LENGTH)
            return Retcode.RET_BEYOND_LENGTH_LIMIT;
        synchronized (player) {
            var state = state(player, avatar);
            if (!state.getPlans().containsKey(index))
                return Retcode.RET_BEYOND_COSTUME_SETTING_INVALID;
            state.getPlanNames().put(index, name);
        }
        player.save();
        return Retcode.RET_SUCC;
    }

    /** The plan in use stays. */
    public static Retcode delete(Player player, Avatar avatar, int index) {
        synchronized (player) {
            var state = state(player, avatar);
            if (index == state.getCurrentPlan() || state.getPlans().remove(index) == null)
                return Retcode.RET_BEYOND_COSTUME_SETTING_INVALID;
            state.getPlanNames().remove(index);
            state.getPlanOrder().values().remove(index);
        }
        player.save();
        return Retcode.RET_SUCC;
    }

    /** Swaps two rows of the list; one of them may be empty. */
    public static Retcode move(Player player, Avatar avatar, int from, int to) {
        if (from < 0 || to < 0 || from >= MAX_PLANS || to >= MAX_PLANS)
            return Retcode.RET_BEYOND_COSTUME_SETTING_INVALID;
        synchronized (player) {
            var order = state(player, avatar).getPlanOrder();
            var first = order.remove(from);
            var second = order.remove(to);
            if (first != null) order.put(to, first);
            if (second != null) order.put(from, second);
        }
        player.save();
        return Retcode.RET_SUCC;
    }

    /** Voices 1 to 3 belong to the boy's body, 4 to 6 to the girl's. */
    public static Retcode setVoice(Player player, Avatar avatar, int voice) {
        if (avatar == null || BeyondAvatarSystem.outfit(avatar) == null)
            return Retcode.RET_CAN_NOT_FIND_AVATAR;
        int first = avatar.getAvatarId() == 10000117 ? 1 : 4;
        if (voice < first || voice > first + 2) return Retcode.RET_BEYOND_COSTUME_SETTING_INVALID;
        synchronized (player) {
            state(player, avatar).setVoice(voice);
        }
        player.save();
        return Retcode.RET_SUCC;
    }

    /** Replaces the quick bar; only owned emotes are kept. */
    public static Retcode setQuickBar(
            Player player, Avatar avatar, List<_BeyondExpressionInfo> entries) {
        synchronized (player) {
            var inventory = player.getBeyondInventory();
            for (var entry : entries) {
                boolean owned =
                        switch (entry.getJIIOBGLHIHH()) {
                            case LPGEIAEOHPI_EMOJI ->
                                    inventory.getEmojis().containsKey(entry.getId());
                            case LPGEIAEOHPI_POSE ->
                                    inventory.getPoses().containsKey(entry.getId());
                            case UNRECOGNIZED -> false;
                            default -> true;
                        };
                if (!owned || entry.getIndex() < 0 || entry.getIndex() > QUICK_BAR_SLOTS)
                    return Retcode.RET_BEYOND_COSTUME_SETTING_INVALID;
            }
            var state = state(player, avatar);
            state.getQuickBarIds().clear();
            state.getQuickBarTypes().clear();
            for (var entry : entries) {
                state.getQuickBarIds().put(entry.getIndex(), entry.getId());
                state.getQuickBarTypes().put(entry.getIndex(), entry.getJIIOBGLHIHHValue());
            }
        }
        player.save();
        return Retcode.RET_SUCC;
    }

    public static List<_BeyondExpressionInfo> quickBar(BeyondFigureState state) {
        var result = new ArrayList<_BeyondExpressionInfo>();
        new TreeMap<>(state.getQuickBarIds())
                .forEach((slot, id) ->
                        result.add(
                                _BeyondExpressionInfo.newBuilder()
                                        .setIndex(slot)
                                        .setId(id)
                                        .setJIIOBGLHIHHValue(
                                                state.getQuickBarTypes().getOrDefault(slot, 0))
                                        .build()));
        return result;
    }
}
