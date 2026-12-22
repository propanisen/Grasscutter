package emu.grasscutter.command.commands;

import emu.grasscutter.command.Command;
import emu.grasscutter.command.CommandHandler;
import emu.grasscutter.command.CommandOutput;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.utils.logging.LogArea;
import emu.grasscutter.utils.logging.LogControl;
import emu.grasscutter.utils.logging.SilentErrors;
import java.util.Arrays;
import java.util.stream.Collectors;
import picocli.CommandLine;
import picocli.CommandLine.Parameters;

@Command(
        label = "log",
        permission = "grasscutter.command.debug",
        targetRequirement = Command.TargetRequirement.NONE)
public final class LogCommand implements CommandHandler {
    private static final int MAX_LISTED = 40;

    @Override
    public CommandLine createCommandLine(Player sender, Player targetPlayer) {
        var commandLine = new CommandLine(new Root(sender));
        commandLine.addSubcommand("normal", new Normal(sender));
        commandLine.addSubcommand("dev", new Dev(sender));
        commandLine.addSubcommand("hidden", new Hidden(sender));
        for (var area : LogArea.values()) {
            commandLine.addSubcommand(area.label(), new Area(sender, area));
        }
        return commandLine;
    }

    @CommandLine.Command(name = "log", description = "Show what the server writes to its log.")
    private static final class Root implements Runnable {
        private final Player sender;

        private Root(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            CommandOutput.sendMessage(sender, "Log mode: " + (LogControl.isDev() ? "dev" : "normal"));
            CommandOutput.sendMessage(
                    sender,
                    "Areas: "
                            + Arrays.stream(LogArea.values())
                                    .map(a -> a.label() + (LogControl.isShown(a) ? " on" : " off"))
                                    .collect(Collectors.joining(", ")));
            CommandOutput.sendMessage(
                    sender,
                    "Skipped errors: " + SilentErrors.places().size() + " place(s), see 'log hidden'.");
            CommandOutput.sendMessage(
                    sender, "Changes last until the restart; the default is server.logging in config.json.");
        }
    }

    @CommandLine.Command(
            name = "normal",
            description = "Short log: info, warnings and errors. Turns packets and all areas off.")
    private static final class Normal implements Runnable {
        private final Player sender;

        private Normal(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            LogControl.normal();
            CommandOutput.sendMessage(sender, "Log mode set to normal.");
        }
    }

    @CommandLine.Command(
            name = "dev",
            description = "Development log: all messages, with details of skipped errors. No packets.")
    private static final class Dev implements Runnable {
        private final Player sender;

        private Dev(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            LogControl.dev();
            CommandOutput.sendMessage(sender, "Log mode set to dev.");
        }
    }

    @CommandLine.Command(
            name = "hidden",
            description = "List the errors the server skipped without stopping, or clear the list.")
    private static final class Hidden implements Runnable {
        private final Player sender;

        @Parameters(index = "0", arity = "0..1", paramLabel = "[clear]")
        private String action;

        private Hidden(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            if ("clear".equalsIgnoreCase(action)) {
                SilentErrors.clear();
                CommandOutput.sendMessage(sender, "List of skipped errors cleared.");
                return;
            }
            if (action != null) {
                CommandOutput.sendMessage(sender, "Expected clear or nothing.");
                return;
            }
            var places = SilentErrors.places();
            if (places.isEmpty()) {
                CommandOutput.sendMessage(sender, "No skipped errors.");
                return;
            }
            CommandOutput.sendMessage(sender, "Skipped errors at " + places.size() + " place(s):");
            places.stream()
                    .limit(MAX_LISTED)
                    .forEach(
                            p ->
                                    CommandOutput.sendMessage(
                                            sender,
                                            p.count() + "x " + p.where() + " - " + p.lastError()));
            if (places.size() > MAX_LISTED) {
                CommandOutput.sendMessage(
                        sender, "... and " + (places.size() - MAX_LISTED) + " more.");
            }
        }
    }

    @CommandLine.Command(description = "Turn the development log of this area on or off.")
    private static final class Area implements Runnable {
        private final Player sender;
        private final LogArea area;

        @Parameters(index = "0", paramLabel = "<on|off>")
        private String value;

        private Area(Player sender, LogArea area) {
            this.sender = sender;
            this.area = area;
        }

        @Override
        public void run() {
            boolean on = "on".equalsIgnoreCase(value);
            if (!on && !"off".equalsIgnoreCase(value)) {
                CommandOutput.sendMessage(sender, "Expected on or off.");
                return;
            }
            LogControl.setArea(area, on);
            CommandOutput.sendMessage(
                    sender, "Development log for " + area.label() + (on ? " on." : " off."));
        }
    }
}
