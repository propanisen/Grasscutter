package emu.grasscutter.command.commands;

import emu.grasscutter.command.Command;
import emu.grasscutter.command.CommandHandler;
import emu.grasscutter.command.CommandOutput;
import emu.grasscutter.game.battlepass.BattlePassButton;
import emu.grasscutter.game.battlepass.BattlePassManager;
import emu.grasscutter.game.battlepass.SafeBattlePassSchedule;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.server.packet.send.PacketBattlePassAllDataNotify;
import emu.grasscutter.server.packet.send.PacketBattlePassCurScheduleUpdateNotify;
import emu.grasscutter.server.packet.send.PacketBeyondBattlePassAllDataNotify;
import emu.grasscutter.server.packet.send.PacketBeyondBattlePassCurScheduleUpdateNotify;
import java.util.Locale;
import picocli.CommandLine;
import picocli.CommandLine.Parameters;

@Command(
        label = "battlepass",
        aliases = {"bp"},
        permission = "player.setprop",
        permissionTargeted = "player.setprop.others")
public final class BattlePassCommand implements CommandHandler {
    private record PaidFlag(boolean value) {}

    @Override
    public CommandLine createCommandLine(Player sender, Player targetPlayer) {
        var commandLine = new CommandLine(new Root(sender));
        commandLine.addSubcommand("buy", new Buy(sender, targetPlayer));
        commandLine.addSubcommand("paid", new Paid(sender, targetPlayer));
        commandLine.addSubcommand("planflags", new PlanFlags(sender, targetPlayer));
        commandLine.addSubcommand("planmode", new PlanMode(sender, targetPlayer));
        commandLine.addSubcommand("schedule", new Schedule(sender, targetPlayer));
        // Converters only reach the subcommands that exist when they are registered.
        CommandHandler.registerConverterTree(
                commandLine, PaidFlag.class, BattlePassCommand::parsePaidFlag);
        return commandLine;
    }

    private static PaidFlag parsePaidFlag(String value) {
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "true", "on", "1", "yes", "paid" -> new PaidFlag(true);
            case "false", "off", "0", "no", "free" -> new PaidFlag(false);
            default ->
                    throw new CommandLine.TypeConversionException("Expected true|false|on|off|1|0");
        };
    }

    @CommandLine.Command(name = "battlepass")
    private final class Root implements Runnable {
        private final Player sender;

        private Root(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            BattlePassCommand.this.sendUsageMessage(sender);
        }
    }

    private abstract static class PlayerCommand implements Runnable {
        protected final Player sender;
        protected final Player targetPlayer;

        private PlayerCommand(Player sender, Player targetPlayer) {
            this.sender = sender;
            this.targetPlayer = targetPlayer;
        }

        protected Player player() {
            Player player = targetPlayer != null ? targetPlayer : sender;
            if (player == null) CommandOutput.sendMessage(sender, "No player.");
            return player;
        }

        protected BattlePassManager battlePass(Player player) {
            BattlePassManager battlePass = player.getBattlePassManager();
            if (battlePass == null) CommandOutput.sendMessage(sender, "No battle pass manager.");
            return battlePass;
        }
    }

    /** Sends the whole Battle Pass state again, so the client sees a changed layout. */
    private static void resend(Player player) {
        if (player == null) return;
        player.sendPacket(new PacketBattlePassAllDataNotify(player));
        player.sendPacket(new PacketBattlePassCurScheduleUpdateNotify(player));
    }

    /** Test switch: what the plan options carry in FBHFDJJIDBD, see SafeBattlePassSchedule. */
    @CommandLine.Command(name = "planmode")
    private static final class PlanMode extends PlayerCommand {
        @Parameters(index = "0", arity = "0..1", paramLabel = "[0-2]")
        private Integer value;

        private PlanMode(Player sender, Player targetPlayer) {
            super(sender, targetPlayer);
        }

        @Override
        public void run() {
            if (value != null) {
                try {
                    SafeBattlePassSchedule.setPlanMode(value);
                } catch (IllegalArgumentException e) {
                    CommandOutput.sendMessage(sender, e.getMessage());
                    return;
                }
                resend(targetPlayer != null ? targetPlayer : sender);
            }
            CommandOutput.sendMessage(
                    sender,
                    "BP plan mode "
                            + SafeBattlePassSchedule.getPlanMode()
                            + ", plan flags "
                            + (SafeBattlePassSchedule.isFlagAllPlans() ? "all" : "selected"));
        }
    }

    /** Test switch: the season sent to the client, see SafeBattlePassSchedule. */
    @CommandLine.Command(name = "schedule")
    private static final class Schedule extends PlayerCommand {
        @Parameters(index = "0", arity = "0..1", paramLabel = "[id]")
        private Integer value;

        private Schedule(Player sender, Player targetPlayer) {
            super(sender, targetPlayer);
        }

        @Override
        public void run() {
            if (value != null) {
                try {
                    SafeBattlePassSchedule.setScheduleId(value);
                } catch (IllegalArgumentException e) {
                    CommandOutput.sendMessage(sender, e.getMessage());
                    return;
                }
                resend(targetPlayer != null ? targetPlayer : sender);
            }
            CommandOutput.sendMessage(
                    sender, "BP schedule " + SafeBattlePassSchedule.getScheduleId());
        }
    }

    /** Test switch: flag every reward plan, or only the selected one. */
    @CommandLine.Command(name = "planflags")
    private static final class PlanFlags extends PlayerCommand {
        @Parameters(index = "0", paramLabel = "<all|selected>")
        private String value;

        private PlanFlags(Player sender, Player targetPlayer) {
            super(sender, targetPlayer);
        }

        @Override
        public void run() {
            switch (value.trim().toLowerCase(Locale.ROOT)) {
                case "all" -> SafeBattlePassSchedule.setFlagAllPlans(true);
                case "selected" -> SafeBattlePassSchedule.setFlagAllPlans(false);
                default -> {
                    CommandOutput.sendMessage(sender, "Expected all or selected");
                    return;
                }
            }
            resend(targetPlayer != null ? targetPlayer : sender);
            CommandOutput.sendMessage(sender, "BP plan flags: " + value);
        }
    }

    @CommandLine.Command(name = "buy")
    private static final class Buy extends PlayerCommand {
        @Parameters(index = "0", paramLabel = "<levels>")
        private int levels;

        private Buy(Player sender, Player targetPlayer) {
            super(sender, targetPlayer);
        }

        @Override
        public void run() {
            Player player = player();
            if (player == null) return;
            if (levels <= 0) {
                CommandOutput.sendMessage(sender, "levels must be > 0");
                return;
            }

            BattlePassManager battlePass = battlePass(player);
            if (battlePass == null) return;

            var quote = BattlePassManager.quoteLevelPurchase(battlePass.getLevel(), levels);
            if (quote.levels() == 0) {
                CommandOutput.sendMessage(sender, "Already at max BP level.");
                return;
            }
            if (player.getPrimogems() < quote.cost()) {
                CommandOutput.sendMessage(
                        sender,
                        "Need " + quote.cost() + " primogems, have " + player.getPrimogems());
                return;
            }

            int bought = battlePass.buyLevels(levels);
            if (bought == 0) {
                CommandOutput.sendMessage(
                        sender, "BP level purchase failed; primogems were not charged.");
                return;
            }
            CommandOutput.sendMessage(
                    sender,
                    "Bought "
                            + bought
                            + " BP levels for "
                            + quote.cost()
                            + " primogems. Now level "
                            + battlePass.getLevel());
        }
    }

    @CommandLine.Command(name = "paid")
    private static final class Paid extends PlayerCommand {
        @Parameters(index = "0", arity = "0..1", paramLabel = "[true|false]")
        private PaidFlag paid;

        private Paid(Player sender, Player targetPlayer) {
            super(sender, targetPlayer);
        }

        @Override
        public void run() {
            Player player = player();
            if (player == null) return;
            BattlePassManager battlePass = battlePass(player);
            if (battlePass == null) return;

            if (paid == null) {
                CommandOutput.sendMessage(sender, "Pearl BP paid=" + battlePass.isPaid());
                return;
            }

            battlePass.setPaid(paid.value());
            battlePass.save();
            player.sendPacket(new PacketBattlePassAllDataNotify(player));
            player.sendPacket(new PacketBattlePassCurScheduleUpdateNotify(player));
            player.sendPacket(new PacketBeyondBattlePassAllDataNotify(player));
            player.sendPacket(new PacketBeyondBattlePassCurScheduleUpdateNotify(player));
            BattlePassButton.hideWhenPaid(player);
            CommandOutput.sendMessage(
                    sender,
                    "Pearl BP paid set to "
                            + paid.value()
                            + " (isPaid="
                            + battlePass.isPaid()
                            + ")");
        }
    }
}
