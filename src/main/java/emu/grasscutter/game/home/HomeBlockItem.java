package emu.grasscutter.game.home;

import com.google.protobuf.InvalidProtocolBufferException;
import dev.morphia.annotations.*;
import emu.grasscutter.GameConstants;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.binout.HomeworldDefaultSaveData;
import emu.grasscutter.game.home.suite.HomeSuiteItem;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.proto.HomeBlockArrangementInfoOuterClass.HomeBlockArrangementInfo;
import java.util.*;
import java.util.stream.Stream;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Entity
@Data
@Builder(builderMethodName = "of")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class HomeBlockItem {
    @Id int blockId;
    boolean unlocked;
    List<HomeFurnitureItem> deployFurnitureList;
    List<HomeFurnitureItem> persistentFurnitureList;
    List<HomeAnimalItem> deployAnimalList;
    List<HomeNPCItem> deployNPCList;
    List<HomeSuiteItem> suiteList;
    byte[] arrangementData;
    // See HomeSceneItem.arrangementDataVersion: 7.2 saves put all furniture on field 1,
    // which 7.3 reads as furniture groups.
    String arrangementDataVersion;
    // 1 = the furniture lists are known to use the 7.3 meaning. Versions v7.3.0-1 to -7 had the
    // deployed (7.3 field 9) and persistent (field 15) lists swapped, so a layout saved by a 7.3
    // client landed in persistentFurnitureList with an empty deployFurnitureList.
    int furnitureListRevision;

    public static HomeBlockItem parseFrom(HomeworldDefaultSaveData.HomeBlock homeBlock) {
        // create from default setting
        return HomeBlockItem.of()
                .blockId(homeBlock.getBlockId())
                .unlocked(homeBlock.getFurnitures() != null)
                .deployFurnitureList(
                        homeBlock.getFurnitures() == null
                                ? List.of()
                                : homeBlock.getFurnitures().stream()
                                        .map(HomeFurnitureItem::parseFrom)
                                        .toList())
                .persistentFurnitureList(
                        homeBlock.getPersistentFurnitures() == null
                                ? List.of()
                                : homeBlock.getPersistentFurnitures().stream()
                                        .map(HomeFurnitureItem::parseFrom)
                                        .toList())
                .deployAnimalList(List.of())
                .deployNPCList(List.of())
                .suiteList(List.of())
                .furnitureListRevision(1)
                .build();
    }

    public void update(HomeBlockArrangementInfo homeBlockArrangementInfo, Player owner) {
        this.blockId = homeBlockArrangementInfo.getBlockId();

        this.deployFurnitureList =
                homeBlockArrangementInfo.getDeployFurniureListList().stream()
                        .map(HomeFurnitureItem::parseFrom)
                        .toList();

        this.persistentFurnitureList =
                homeBlockArrangementInfo.getPersistentFurnitureListList().stream()
                        .map(HomeFurnitureItem::parseFrom)
                        .toList();

        this.deployAnimalList =
                homeBlockArrangementInfo.getDeployAnimalListList().stream()
                        .map(HomeAnimalItem::parseFrom)
                        .toList();

        this.deployNPCList =
                homeBlockArrangementInfo.getDeployNpcListList().stream()
                        .map(homeNpcData -> HomeNPCItem.parseFrom(homeNpcData, owner))
                        .toList();

        this.suiteList =
                homeBlockArrangementInfo.getFurnitureSuiteListList().stream()
                        .map(HomeSuiteItem::parseFrom)
                        .toList();
        this.arrangementData = homeBlockArrangementInfo.toByteArray();
        this.arrangementDataVersion = GameConstants.VERSION;
        this.furnitureListRevision = 1;
    }

    public int calComfort() {
        this.reassignIfNull();
        return this.deployFurnitureList.stream().mapToInt(HomeFurnitureItem::getComfort).sum();
    }

    public HomeBlockArrangementInfo toProto() {
        var proto = HomeBlockArrangementInfo.newBuilder();
        if (arrangementData != null && GameConstants.VERSION.equals(arrangementDataVersion)) {
            try {
                proto.mergeFrom(arrangementData);
            } catch (InvalidProtocolBufferException exception) {
                Grasscutter.getLogger().warn("Invalid saved home block {}", blockId, exception);
                proto.clear();
            }
        }
        proto.clearDeployFurniureList()
                .clearPersistentFurnitureList()
                .clearDeployAnimalList()
                .clearDeployNpcList()
                .clearFurnitureSuiteList()
                .setBlockId(blockId)
                .setIsUnlocked(unlocked)
                .setComfortValue(calComfort());

        this.reassignIfNull();

        // A companion is in the furniture list and in the character list; the client needs both.
        this.deployFurnitureList.forEach(f -> proto.addDeployFurniureList(f.toProto()));
        this.persistentFurnitureList.forEach(f -> proto.addPersistentFurnitureList(f.toProto()));
        this.deployAnimalList.forEach(f -> proto.addDeployAnimalList(f.toProto()));
        this.deployNPCList.forEach(f -> proto.addDeployNpcList(f.toProto()));
        this.suiteList.forEach(f -> proto.addFurnitureSuiteList(f.toProto()));

        return proto.build();
    }

    // TODO implement farm field.
    public List<? extends HomeMarkPointProtoFactory> getMarkPointProtoFactories() {
        this.reassignIfNull();
        for (var npc : this.deployNPCList) {
            this.deployFurnitureList.stream()
                    .filter(f -> f.getFurnitureId() == npc.getFurnitureId())
                    .findFirst()
                    .ifPresent(f -> npc.setGuid(f.getGuid()));
        }

        return Stream.of(
                        this.deployFurnitureList,
                        this.persistentFurnitureList,
                        this.deployNPCList,
                        this.suiteList)
                .flatMap(Collection::stream)
                .toList();
    }

    /**
     * Gives a room its default walls, floor and ceiling when the saved room has none. The client
     * can replace these but never remove them, so an empty list means they were never loaded.
     */
    void restorePersistentFurniture(HomeworldDefaultSaveData.HomeBlock defaults) {
        this.reassignIfNull();
        if (this.persistentFurnitureList.isEmpty()) {
            this.persistentFurnitureList = parseFrom(defaults).getPersistentFurnitureList();
        }
    }

    public void reassignIfNull() {
        if (this.deployFurnitureList == null) {
            this.deployFurnitureList = List.of();
        }
        if (this.persistentFurnitureList == null) {
            this.persistentFurnitureList = List.of();
        }
        if (this.deployAnimalList == null) {
            this.deployAnimalList = List.of();
        }
        if (this.deployNPCList == null) {
            this.deployNPCList = List.of();
        }
        if (this.suiteList == null) {
            this.suiteList = List.of();
        }
        if (this.furnitureListRevision < 1) {
            if (this.deployFurnitureList.isEmpty() && !this.persistentFurnitureList.isEmpty()) {
                this.deployFurnitureList = this.persistentFurnitureList;
                this.persistentFurnitureList = List.of();
            }
            this.furnitureListRevision = 1;
        }
    }
}
