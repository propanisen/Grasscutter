package emu.grasscutter.command.commands;

import emu.grasscutter.command.Command;
import emu.grasscutter.command.CommandHandler;
import emu.grasscutter.command.CommandMap;
import emu.grasscutter.command.CommandOutput;
import emu.grasscutter.game.beyond.BeyondHallSystem;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.world.OculusIndex;
import emu.grasscutter.game.world.OculusIndex.Oculus;
import emu.grasscutter.game.world.OpenWorldSpawnHelper;
import emu.grasscutter.game.world.WorldAreaIndex;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.VisionTypeOuterClass.VisionType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import picocli.CommandLine;
import picocli.CommandLine.Parameters;

/** Things every player may do on this server without admin permissions. */
@Command(label = "gm", permission = "", permissionTargeted = "player.gm.others")
public final class GmCommand implements CommandHandler {
    static final List<String> SUBCOMMANDS =
            List.of(
                    "gm help - what you can do on this server",
                    "gm oculus status - oculi collected and left, per region",
                    "gm oculus collect <region|all> - collect every oculus of a region: they"
                            + " disappear from the map and go into your bag",
                    "gm oculus offer - offer your oculi to the Statue of The Seven of the region"
                            + " you are in, as its menu would",
                    "gm give <item id> [amount] - put an item or a currency into your bag, e.g."
                            + " gm give 201 1600 for Primogems (needs the permission of /give)",
                    "gm wonderland - go into the Miliastra Wonderland hall, or back to Teyvat"
                            + " when you are in a hall",
                    "gm quest skip [quest] [rounds|all] - finish the current step of a quest the"
                            + " normal way, e.g. when it is stuck");

    @Override
    public CommandLine createCommandLine(Player sender, Player targetPlayer) {
        var root = new CommandLine(new Root(sender));
        root.addSubcommand("help", new Help(sender));
        var oculus = new CommandLine(new OculusRoot(sender));
        oculus.addSubcommand("status", new OculusStatus(sender, targetPlayer));
        oculus.addSubcommand("collect", new OculusCollect(sender, targetPlayer));
        oculus.addSubcommand("offer", new OculusOffer(sender, targetPlayer));
        root.addSubcommand("oculus", oculus, "oculi");
        root.addSubcommand("give", new Give(sender, targetPlayer));
        root.addSubcommand("wonderland", new Wonderland(sender, targetPlayer), "hall");
        // The same skip the admin command /quest skip has, for the player's own quests.
        var quest = new CommandLine(new QuestRoot(sender));
        quest.addSubcommand(
                "skip",
                new QuestCommand()
                        .createCommandLine(sender, targetPlayer)
                        .getSubcommands()
                        .get("skip"));
        root.addSubcommand("quest", quest);
        return root;
    }

    @CommandLine.Command(name = "gm")
    private static final class Root implements Runnable {
        private final Player sender;

        private Root(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            sendHelp(sender);
        }
    }

    @CommandLine.Command(name = "quest")
    private static final class QuestRoot implements Runnable {
        private final Player sender;

        private QuestRoot(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            CommandOutput.sendMessage(sender, SUBCOMMANDS.getLast());
        }
    }

    @CommandLine.Command(name = "help")
    private static final class Help implements Runnable {
        private final Player sender;

        private Help(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            sendHelp(sender);
        }
    }

    @CommandLine.Command(name = "oculus")
    private static final class OculusRoot implements Runnable {
        private final Player sender;

        private OculusRoot(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            CommandOutput.sendMessage(sender, String.join("\n", SUBCOMMANDS.subList(1, 4)));
            var regions = new ArrayList<String>();
            tally(OculusIndex.all(), Set.of())
                    .forEach((name, count) -> regions.add(name + " (" + count[1] + ")"));
            CommandOutput.sendMessage(
                    sender,
                    "Regions, with the oculi the game data has: " + String.join(", ", regions));
        }
    }

    /**
     * The client only enters a hall by itself right after the Wonderland figure is made; the
     * request it sends from the Teyvat menu later is not known yet.
     */
    /** The short form of /give, which also checks the permission. */
    @CommandLine.Command(name = "give")
    private static final class Give implements Runnable {
        private final Player sender;
        private final Player targetPlayer;

        @Parameters(index = "0", paramLabel = "<item id>")
        private int item;

        @Parameters(index = "1", arity = "0..1", defaultValue = "1", paramLabel = "<amount>")
        private int amount;

        private Give(Player sender, Player targetPlayer) {
            this.sender = sender;
            this.targetPlayer = targetPlayer;
        }

        @Override
        public void run() {
            CommandMap.getInstance()
                    .invoke(sender, targetPlayer, "give " + item + " --amount " + amount);
        }
    }

    @CommandLine.Command(name = "wonderland")
    private static final class Wonderland implements Runnable {
        private final Player sender;
        private final Player target;

        private Wonderland(Player sender, Player target) {
            this.sender = sender;
            this.target = target;
        }

        @Override
        public void run() {
            if (target.getBeyondAvatarId() == 0) {
                CommandOutput.sendMessage(
                        sender, "Make your Wonderland figure first (Paimon menu, Miliastra Wonderland).");
                return;
            }
            boolean inHall = BeyondHallSystem.isHallScene(target.getSceneId());
            var result =
                    inHall ? BeyondHallSystem.leaveHall(target) : BeyondHallSystem.enterPublicHall(target);
            if (result != Retcode.RET_SUCC)
                CommandOutput.sendMessage(sender, "Not possible right now: " + result.name());
        }
    }

    @CommandLine.Command(name = "status")
    private static final class OculusStatus implements Runnable {
        private final Player sender;
        private final Player target;

        private OculusStatus(Player sender, Player target) {
            this.sender = sender;
            this.target = target;
        }

        @Override
        public void run() {
            var collected = OpenWorldSpawnHelper.collectedOculi(target.getUid());
            var lines = new ArrayList<String>();
            tally(OculusIndex.all(), collected)
                    .forEach((region, count) ->
                            lines.add(region + ": " + count[0] + " / " + count[1] + " collected"));
            CommandOutput.sendMessage(
                    sender,
                    lines.isEmpty() ? "No oculi in the scene scripts." : String.join("\n", lines));
        }
    }

    @CommandLine.Command(name = "collect")
    private static final class OculusCollect implements Runnable {
        private final Player sender;
        private final Player target;

        @Parameters(index = "0", paramLabel = "<region|all>")
        private String region;

        private OculusCollect(Player sender, Player target) {
            this.sender = sender;
            this.target = target;
        }

        @Override
        public void run() {
            String wanted = region.toLowerCase(Locale.ROOT).replace("-", "");
            if (!wanted.equals("all") && !regionNames().contains(wanted)) {
                CommandOutput.sendMessage(
                        sender,
                        "Unknown region: "
                                + region
                                + ". Regions: all, "
                                + String.join(", ", regionNames()));
                return;
            }
            var collected = OpenWorldSpawnHelper.collectedOculi(target.getUid());
            var todo = pending(OculusIndex.all(), collected, wanted);
            if (todo.isEmpty()) {
                CommandOutput.sendMessage(sender, "Nothing left to collect in " + wanted + ".");
                return;
            }

            long now = System.currentTimeMillis() / 1000L;
            var items = new TreeMap<Integer, Integer>();
            var scene = target.getScene();
            for (var oculus : todo) {
                var pos = oculus.pos();
                OpenWorldSpawnHelper.persistGather(
                        target.getUid(),
                        oculus.sceneId(),
                        oculus.groupId(),
                        oculus.configId(),
                        oculus.gadgetId(),
                        oculus.itemId(),
                        pos.getX(),
                        pos.getY(),
                        pos.getZ(),
                        0,
                        now);
                items.merge(oculus.itemId(), 1, Integer::sum);
                if (scene != null && scene.getId() == oculus.sceneId()) {
                    var entity = scene.getEntityByConfigId(oculus.configId(), oculus.groupId());
                    if (entity != null && entity.getGroupId() == oculus.groupId()) {
                        scene.removeEntity(entity, VisionType.VisionType_VISION_REMOVE);
                    }
                    var group = scene.getScriptManager().getGroupInstanceById(oculus.groupId());
                    if (group != null && group.getDeadEntities().add(oculus.configId()))
                        group.save();
                }
            }
            items.forEach((itemId, count) ->
                    target.getInventory().addItem(itemId, count, ActionReason.Gather));
            CommandOutput.sendMessage(
                    sender,
                    "Collected "
                            + todo.size()
                            + " oculi ("
                            + wanted
                            + "). Offer them at the Statues of The Seven.");
        }
    }

    @CommandLine.Command(name = "offer")
    private static final class OculusOffer implements Runnable {
        private final Player sender;
        private final Player target;

        private OculusOffer(Player sender, Player target) {
            this.sender = sender;
            this.target = target;
        }

        @Override
        public void run() {
            var pos = target.getPosition();
            int sceneId = target.getSceneId();
            int area = WorldAreaIndex.forScene(sceneId).level1AreaAt(pos.getX(), pos.getZ());
            var sots = target.getSotsManager();
            var city = area > 0 ? sots.getCityByAreaId(area) : null;
            if (city == null) {
                CommandOutput.sendMessage(
                        sender,
                        "No Statue of The Seven here. Go to the region you want to offer in.");
                return;
            }
            var info = sots.getCityInfo(city.getCityId());
            int level = info.getLevel();
            int offered = info.getNumCrystal();
            // The same request the statue's menu sends, with every oculus in the bag.
            sots.levelUpSotS(area, sceneId, Integer.MAX_VALUE);
            info = sots.getCityInfo(city.getCityId());
            if (info.getLevel() == level && info.getNumCrystal() == offered) {
                CommandOutput.sendMessage(
                        sender,
                        "Nothing offered: no oculi of this region in your bag, or the statue is at"
                                + " its highest level ("
                                + level
                                + ").");
                return;
            }
            CommandOutput.sendMessage(
                    sender,
                    "Statue of The Seven: level "
                            + level
                            + " -> "
                            + info.getLevel()
                            + ", "
                            + info.getNumCrystal()
                            + " oculi toward the next level.");
        }
    }

    /** Regions that have oculi in the scene scripts, in map order. */
    static List<String> regionNames() {
        var present = new ArrayList<String>();
        var all = OculusIndex.all();
        for (var name : OculusIndex.regions()) {
            if (all.stream().anyMatch(o -> o.region().equals(name))) present.add(name);
        }
        if (all.stream().anyMatch(o -> !OculusIndex.regions().contains(o.region())))
            present.add("other");
        return present;
    }

    /** The oculi of a region, or of all regions, not collected yet. */
    static List<Oculus> pending(List<Oculus> all, Set<String> collected, String region) {
        return all.stream()
                .filter(o -> region.equals("all") || o.region().equals(region))
                .filter(o -> !collected.contains(o.key()))
                .toList();
    }

    /** Collected and total oculi per region, in map order. */
    static Map<String, int[]> tally(List<Oculus> all, Set<String> collected) {
        var order = new ArrayList<>(OculusIndex.regions());
        order.add("other");
        var counts = new TreeMap<String, int[]>((a, b) -> order.indexOf(a) - order.indexOf(b));
        for (var oculus : all) {
            var count = counts.computeIfAbsent(oculus.region(), k -> new int[2]);
            if (collected.contains(oculus.key())) count[0]++;
            count[1]++;
        }
        return counts;
    }

    static void sendHelp(Player player) {
        var builder = new StringBuilder("What you can do on this server:");
        for (var line : SUBCOMMANDS) builder.append("\n  /").append(line);
        var account = player == null ? null : player.getAccount();
        var others = new ArrayList<String>();
        CommandMap.getInstance()
                .getHandlers()
                .forEach((label, handler) -> {
                    var metadata = handler.getClass().getAnnotation(Command.class);
                    if (metadata == null || label.equals("gm") || !label.equals(metadata.label()))
                        return;
                    boolean allowed =
                            player == null
                                    || account != null
                                            && account.hasPermission(metadata.permission());
                    if (allowed)
                        others.add("/" + label + " - " + handler.getDescriptionString(player));
                });
        if (!others.isEmpty()) {
            others.sort(null);
            builder.append("\nOther commands you can use:");
            for (var line : others) builder.append("\n  ").append(line);
        }
        CommandOutput.sendMessage(player, builder.toString());
    }
}
