package emu.grasscutter.game.beyond;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.protobuf.InvalidProtocolBufferException;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ElementType;
import emu.grasscutter.game.props.FightProperty;
import emu.grasscutter.net.proto.BeyondCostumePieceInfo._BeyondCostumePieceInfo;
import emu.grasscutter.net.proto.BeyondCostumeSetDetail._BeyondCostumeSetDetail;
import emu.grasscutter.net.proto.BeyondCostumeSetInfo._BeyondCostumeSetInfo;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.packet.send.PacketBeyondCurAvatarNotify;
import emu.grasscutter.utils.FileUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.util.*;
import javax.annotation.Nullable;

/** Local Beyond character preference and the resource pack's starter mannequin outfits. */
public final class BeyondAvatarSystem {
    private BeyondAvatarSystem() {}

    private record Definition(
            _BeyondCostumeSetInfo outfit, Set<Integer> clothes, Set<Integer> makeup) {}

    private static final class Definitions {
        static final Map<Integer, Definition> DATA = load();

        private static Map<Integer, Definition> load() {
            try {
                var items = new HashMap<Integer, JsonObject>();
                try (var reader =
                        Files.newBufferedReader(
                                FileUtils.getExcelPath("BeyondCostumeExcelConfigData.json"))) {
                    for (var element : JsonParser.parseReader(reader).getAsJsonArray()) {
                        var row = element.getAsJsonObject();
                        items.put(row.get("costumeId").getAsInt(), row);
                    }
                }
                var result = new HashMap<Integer, Definition>();
                try (var reader =
                        Files.newBufferedReader(
                                FileUtils.getExcelPath("BeyondCreateAvatarExcelConfigData.json"))) {
                    for (var element : JsonParser.parseReader(reader).getAsJsonArray()) {
                        var row = element.getAsJsonObject();
                        int avatarId =
                                switch (row.get("bodyType").getAsString()) {
                                    case "BODY_BOY" -> 10000117;
                                    case "BODY_GIRL" -> 10000118;
                                    default -> 0;
                                };
                        if (avatarId == 0
                                || !row.has("GCIFCKAGDFP")
                                || row.getAsJsonArray("GCIFCKAGDFP").isEmpty()) continue;
                        var preset =
                                row.getAsJsonArray("GCIFCKAGDFP")
                                        .get(0)
                                        .getAsJsonObject()
                                        .getAsJsonArray("JCOFIJPMDOH");
                        var clothes = _BeyondCostumeSetDetail.newBuilder();
                        var makeup = _BeyondCostumeSetDetail.newBuilder();
                        var allowedClothes = new HashSet<Integer>();
                        var allowedMakeup = new HashSet<Integer>();
                        for (var idValue : preset) {
                            int id = idValue.getAsInt();
                            var item = items.get(id);
                            if (item == null) continue;
                            var piece = _BeyondCostumePieceInfo.newBuilder().setCostumeId(id);
                            if (isClothing(item)) {
                                clothes.addPieceInfo(piece);
                                allowedClothes.add(id);
                            } else {
                                makeup.addPieceInfo(piece);
                                allowedMakeup.add(id);
                            }
                        }
                        // The creator's starting face/hair choices, not the entire gacha wardrobe.
                        if (row.has("FOIBHCHNNEM"))
                            for (var idValue : row.getAsJsonArray("FOIBHCHNNEM")) {
                                int id = idValue.getAsInt();
                                var item = items.get(id);
                                if (item != null && !isClothing(item)) allowedMakeup.add(id);
                            }
                        result.put(
                                avatarId,
                                new Definition(
                                        _BeyondCostumeSetInfo.newBuilder()
                                                .setCostumeSet(clothes)
                                                .setMakeupSet(makeup)
                                                .build(),
                                        Set.copyOf(allowedClothes),
                                        Set.copyOf(allowedMakeup)));
                    }
                }
                return Map.copyOf(result);
            } catch (IOException | RuntimeException error) {
                Grasscutter.getLogger().warn("Cannot load Beyond starter outfits", error);
                return Map.of();
            }
        }

        private static boolean isClothing(JsonObject item) {
            if (!item.has("NIHIONHKJFH")) return false;
            for (var slot : item.getAsJsonArray("NIHIONHKJFH")) {
                var row = slot.getAsJsonObject();
                if (!row.has("NIGAGANHPHI")) continue;
                for (var name : row.getAsJsonArray("NIGAGANHPHI")) {
                    if (Set.of("UpperCloth", "LowerCloth", "Shoes").contains(name.getAsString()))
                        return true;
                }
            }
            return false;
        }
    }

    /** Manekin and Manekina. */
    public static boolean isFigure(int avatarId) {
        return avatarId == 10000117 || avatarId == 10000118;
    }

    /**
     * Outside the Wonderland the figures fight with the element the Traveler has. Without one they
     * have neither an Elemental Skill nor a Burst.
     */
    public static void followElement(Player player, ElementType element, boolean notify) {
        if (element == null || element.getDepotIndex() <= 0) return;
        for (int id : new int[] {10000117, 10000118}) {
            var figure = player.getAvatars().getAvatarById(id);
            if (figure != null && figure.changeElement(element, notify)) figure.save();
        }
    }

    /** The place of the skill depot with this element, or -1. */
    public static int depotIndex(@Nullable List<Integer> depots, ElementType element) {
        if (depots == null) return -1;
        for (int i = 0; i < depots.size(); i++) {
            var depot = GameData.getAvatarSkillDepotDataMap().get((int) depots.get(i));
            if (depot != null && depot.getElementType() == element) return i;
        }
        return -1;
    }

    /** The same for figures that were made before, or while another element was on. */
    public static void followTraveler(Player player, boolean notify) {
        followElement(player, travelerElement(player), notify);
    }

    /** The Traveler's element; the skill depot knows it when it was never stored. */
    private static ElementType travelerElement(Player player) {
        var element = player.getMainCharacterElement();
        if (element != null && element.getDepotIndex() > 0) return element;
        var traveler = player.getAvatars().getAvatarById(player.getMainCharacterId());
        return traveler == null || traveler.getSkillDepot() == null
                ? null
                : traveler.getSkillDepot().getElementType();
    }

    public static _BeyondCostumeSetInfo outfit(Avatar avatar) {
        if (!isFigure(avatar.getAvatarId())) return null;
        var definition = Definitions.DATA.get(avatar.getAvatarId());
        if (definition == null) return null;
        if (avatar.getBeyondCostumeSet() != null) {
            try {
                return complete(_BeyondCostumeSetInfo.parseFrom(avatar.getBeyondCostumeSet()));
            } catch (InvalidProtocolBufferException ignored) {
                /* Fall back to the starter outfit. */
            }
        }
        return complete(definition.outfit());
    }

    /**
     * The client's own outfits (creation screen) list every piece in the costume set and the
     * clothes once more in the makeup set. Outfits saved before carried only face and hair in the
     * costume set, and the Look-Kombi screen then hung; the missing pieces are added here.
     */
    static _BeyondCostumeSetInfo complete(_BeyondCostumeSetInfo value) {
        var present = new HashSet<Integer>();
        value.getCostumeSet().getPieceInfoList().forEach(piece -> present.add(piece.getCostumeId()));
        var missing =
                value.getMakeupSet().getPieceInfoList().stream()
                        .filter(piece -> !present.contains(piece.getCostumeId()))
                        .toList();
        if (missing.isEmpty()) return value;
        var builder = value.toBuilder();
        var costumes = value.getCostumeSet().toBuilder().clearPieceInfo();
        missing.forEach(costumes::addPieceInfo);
        costumes.addAllPieceInfo(value.getCostumeSet().getPieceInfoList());
        return builder.setCostumeSet(costumes).build();
    }

    /** Whether every piece is a starter piece or owned, and fits the figure. */
    static Retcode checkOutfit(Player player, Avatar avatar, _BeyondCostumeSetInfo value) {
        var definition = Definitions.DATA.get(avatar.getAvatarId());
        if (definition == null || value.getCostumeSet().getPieceInfoCount() == 0)
            return Retcode.RET_BEYOND_COSTUME_SETTING_INVALID;
        var allowed = starterPieces(definition);
        // What the figure already wears was chosen on the creation screen or bought.
        allowed.addAll(BeyondOutfitPlans.usedPieces(player, avatar));
        int id = avatar.getAvatarId();
        return validPieces(value.getCostumeSet(), allowed, player, id)
                        && validPieces(value.getMakeupSet(), allowed, player, id)
                ? Retcode.RET_SUCC
                : Retcode.RET_BEYOND_COSTUME_SETTING_INVALID;
    }

    private static Set<Integer> starterPieces(Definition definition) {
        var all = new HashSet<Integer>(definition.clothes());
        all.addAll(definition.makeup());
        return all;
    }

    /**
     * The costume set holds clothes, face and hair together (7.3 client), so a piece counts as
     * owned whether it is clothing or not.
     */
    private static boolean validPieces(
            _BeyondCostumeSetDetail detail, Set<Integer> allowed, Player player, int avatarId) {
        var unique = new HashSet<String>();
        for (var piece : detail.getPieceInfoList()) {
            int id = piece.getCostumeId();
            if ((!allowed.contains(id)
                            && !BeyondInventorySystem.ownsCostume(player, avatarId, id, true)
                            && !BeyondInventorySystem.ownsCostume(player, avatarId, id, false))
                    || !unique.add(piece.getCostumeId() + ":" + piece.getCostumeSlotIndex()))
                return false;
        }
        return true;
    }

    /** Whether a Miliastra body may be created: one of the two Manekin bodies with data. */
    public static Retcode checkCreate(int avatarId) {
        return Definitions.DATA.containsKey(avatarId)
                ? Retcode.RET_SUCC
                : Retcode.RET_CAN_NOT_FIND_AVATAR;
    }

    /**
     * Creates the player's Miliastra character from the creation screen: adds the Manekin body if
     * the player lacks it, keeps the chosen outfit when it is valid (else the starter outfit), and
     * makes it the character used in Miliastra halls.
     */
    public static Retcode createAvatar(
            Player player, int avatarId, @Nullable _BeyondCostumeSetInfo outfit) {
        if (checkCreate(avatarId) != Retcode.RET_SUCC) return Retcode.RET_CAN_NOT_FIND_AVATAR;
        var avatar = player.getAvatars().getAvatarById(avatarId);
        if (avatar == null) {
            player.addAvatar(new emu.grasscutter.game.avatar.Avatar(avatarId), false);
            avatar = player.getAvatars().getAvatarById(avatarId);
            if (avatar == null) return Retcode.RET_FAIL;
        }
        if (outfit != null && saveCreatedOutfit(player, avatar, outfit) != Retcode.RET_SUCC) {
            emu.grasscutter.Grasscutter.getLogger()
                    .info("Miliastra outfit of {} not valid, starter outfit kept", player.getUid());
        }
        followTraveler(player, true);
        player.setBeyondAvatarGuid(avatar.getGuid());
        player.setBeyondAvatarId(avatarId);
        unlockMiliastra(player);
        player.save();
        return Retcode.RET_SUCC;
    }

    /**
     * The creation screen's outfit: its costume list also carries the face and makeup pieces, so
     * every piece only has to belong to the body's clothes or makeup.
     */
    private static Retcode saveCreatedOutfit(
            Player player, Avatar avatar, _BeyondCostumeSetInfo value) {
        var definition = Definitions.DATA.get(avatar.getAvatarId());
        if (definition == null) return Retcode.RET_BEYOND_COSTUME_SETTING_INVALID;
        // Every piece the creation screen offers for this body is allowed: the screen shows the
        // creator's presets, which are not in the player's wardrobe yet.
        String body = avatar.getAvatarId() == 10000117 ? "BODY_BOY" : "BODY_GIRL";
        var catalog = BeyondItemCatalog.data().costumes();
        var pieces = new java.util.ArrayList<>(value.getCostumeSet().getPieceInfoList());
        pieces.addAll(value.getMakeupSet().getPieceInfoList());
        for (var piece : pieces) {
            var costume = catalog.get(piece.getCostumeId());
            if (costume == null || (!costume.bodies().isEmpty() && !costume.bodies().contains(body)))
                return Retcode.RET_BEYOND_COSTUME_SETTING_INVALID;
        }
        if (value.getCostumeSet().getPieceInfoCount() == 0)
            return Retcode.RET_BEYOND_COSTUME_SETTING_INVALID;
        avatar.setBeyondCostumeSet(value.toBuilder().setDataIndex(0).build().toByteArray());
        avatar.save();
        BeyondOutfitPlans.created(player, avatar, value);
        return Retcode.RET_SUCC;
    }

    /**
     * Avatar guids are handed out anew each login, so the stored guid of the Miliastra character
     * points to another avatar after a relogin. Finds it again by its avatar id; players from
     * before the id was stored get their Manekin body.
     */
    public static void restoreAvatarGuid(Player player) {
        Avatar avatar = null;
        if (player.getBeyondAvatarId() != 0)
            avatar = player.getAvatars().getAvatarById(player.getBeyondAvatarId());
        if (avatar == null) {
            for (var candidate : player.getAvatars()) {
                if (Definitions.DATA.containsKey(candidate.getAvatarId())) {
                    avatar = candidate;
                    break;
                }
            }
        }
        player.setBeyondAvatarGuid(avatar == null ? 0 : avatar.getGuid());
        if (avatar != null) {
            player.setBeyondAvatarId(avatar.getAvatarId());
            unlockMiliastra(player);
        }
    }

    /**
     * Open state 6105 has no condition in the data, and 6107/6108 need a Miliastra level. Without
     * them the client keeps showing the start tips and asks to create a character again. Tested
     * in the game: with all three set the prompt is gone.
     */
    static final int MILIASTRA_OPEN_STATE = 6105;

    private static void unlockMiliastra(Player player) {
        var progress = player.getProgressManager();
        if (player.getOpenStates().getOrDefault(MILIASTRA_OPEN_STATE, 0) == 0)
            progress.forceSetOpenState(MILIASTRA_OPEN_STATE, 1);
        progress.tryUnlockOpenStates();
    }

    /**
     * In the halls and in the Wonderlands everybody plays with the figure. It cannot attack, so a
     * Wonderland may also want the player's own team.
     */
    private static boolean usesFigure(Player player) {
        int sceneId = player.getSceneId();
        return BeyondHallSystem.isHallScene(sceneId) || BeyondLevelSystem.isFigureScene(sceneId);
    }

    public static Retcode selectAvatar(Player player, long guid) {
        var avatar = player.getAvatars().getAvatarByGuid(guid);
        if (avatar == null) return Retcode.RET_CAN_NOT_FIND_AVATAR;
        if (usesFigure(player)) {
            if (avatar.getFightProperty(FightProperty.FIGHT_PROP_CUR_HP) <= 0)
                return Retcode.RET_AVATAR_NOT_ALIVE;
            var team = player.getTeamManager();
            if (team == null
                    || team.isUsingTrialTeam()
                    || (team.hasTemporaryTeam() && !player.isBeyondPartyActive()))
                return Retcode.RET_HALL_IN_DUNGEON;
        }
        long previous = player.getBeyondAvatarGuid();
        int previousId = player.getBeyondAvatarId();
        player.setBeyondAvatarGuid(guid);
        player.setBeyondAvatarId(avatar.getAvatarId());
        try {
            onSceneEntryDone(player);
        } catch (RuntimeException error) {
            player.setBeyondAvatarGuid(previous);
            player.setBeyondAvatarId(previousId);
            throw error;
        }
        player.save();
        player.sendPacket(new PacketBeyondCurAvatarNotify(guid));
        return Retcode.RET_SUCC;
    }

    public static void onSceneEntryDone(Player player) {
        var team = player.getTeamManager();
        if (team == null) return;
        if (!usesFigure(player)) {
            if (player.isBeyondPartyActive()) {
                team.setCurrentCharacterIndex(player.getBeyondPartyPreviousIndex());
                team.cleanTemporaryTeam();
                player.setBeyondPartyActive(false);
            }
            return;
        }
        long guid = player.getBeyondAvatarGuid();
        if (guid == 0
                || player.getAvatars().getAvatarByGuid(guid) == null
                || team.isUsingTrialTeam()
                || (team.hasTemporaryTeam() && !player.isBeyondPartyActive())) return;
        if (!player.isBeyondPartyActive())
            player.setBeyondPartyPreviousIndex(team.getCurrentCharacterIndex());
        team.setupTemporaryTeam(List.of(List.of(guid)));
        player.setBeyondPartyActive(true);
        team.useTemporaryTeam(0);
    }
}
