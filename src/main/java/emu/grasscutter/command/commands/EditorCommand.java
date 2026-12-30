package emu.grasscutter.command.commands;

import emu.grasscutter.command.*;
import emu.grasscutter.game.beyond.EditorPackage;
import emu.grasscutter.game.player.Player;
import picocli.CommandLine;
import picocli.CommandLine.Parameters;

/** Offers the players the package that the level editor of the game needs. */
@Command(
        label = "editor",
        permission = "server.editor",
        targetRequirement = Command.TargetRequirement.NONE)
public final class EditorCommand implements CommandHandler {
    @Override
    public CommandLine createCommandLine(Player sender, Player targetPlayer) {
        return new CommandLine(new Args(sender)).setCaseInsensitiveEnumValuesAllowed(true);
    }

    private enum What {
        status,
        download
    }

    @CommandLine.Command(name = "editor")
    private static final class Args implements Runnable {
        private final Player sender;

        @Parameters(index = "0", arity = "0..1", paramLabel = "<status|download>")
        private What what = What.status;

        private Args(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            var editor = EditorPackage.INSTANCE;
            if (what == What.download)
                Thread.ofVirtual()
                        .start(
                                () ->
                                        editor.download(
                                                text -> CommandOutput.sendMessage(sender, text)));
            else
                CommandOutput.sendMessage(
                        sender,
                        editor.file().isPresent()
                                ? "The players get the editor package " + editor.version() + " from here."
                                : "There is no editor package for version "
                                        + editor.version()
                                        + ". \"editor download\" loads it, or put the zip file into "
                                        + editor.folder());
        }
    }
}
