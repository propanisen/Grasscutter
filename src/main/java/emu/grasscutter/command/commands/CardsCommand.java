package emu.grasscutter.command.commands;

import emu.grasscutter.command.*;
import emu.grasscutter.game.gcg.*;
import emu.grasscutter.game.player.Player;
import java.util.Locale;
import picocli.CommandLine;
import picocli.CommandLine.Parameters;

/** The card game: lets the server play a player's side, wins a game, or gives cards and experience. */
@Command(
        label = "cards",
        permission = "",
        permissionTargeted = "player.cards.others",
        targetRequirement = Command.TargetRequirement.ONLINE)
public final class CardsCommand implements CommandHandler {
    @Override
    public CommandLine createCommandLine(Player sender, Player targetPlayer) {
        return new CommandLine(new Args(sender, targetPlayer)).setCaseInsensitiveEnumValuesAllowed(true);
    }

    @CommandLine.Command(name = "cards")
    private static final class Args implements Runnable {
        private final Player sender;
        private final Player target;

        @Parameters(index = "0", paramLabel = "<auto|give|exp|win|duel>")
        private String what;

        @Parameters(index = "1", arity = "0..1", paramLabel = "<on|off|all|card|amount|game>")
        private String value = "";

        private Args(Player sender, Player target) {
            this.sender = sender;
            this.target = target;
        }

        @Override
        public void run() {
            switch (what.toLowerCase(Locale.ROOT)) {
                case "auto" -> auto(value.equalsIgnoreCase("on"));
                case "give" -> give();
                case "exp" -> {
                    if (!mayGive()) return;
                    GcgCollection.addExp(target, number());
                    CommandOutput.sendMessage(sender, "Card game: experience added.");
                }
                case "win" -> {
                    if (!mayGive()) return;
                    CommandOutput.sendMessage(
                            sender,
                            GcgSystem.win(target)
                                    ? "Card game: won."
                                    : "Card game: no game is running.");
                }
                case "duel" -> {
                    if (!mayGive()) return;
                    GcgSystem.startWorldGame(
                            target,
                            number(),
                            error ->
                                    CommandOutput.sendMessage(
                                            sender,
                                            error == 0
                                                    ? "Card game: started."
                                                    : "Card game: not started, error " + error + "."));
                }
                default -> throw wrong();
            }
        }

        private void auto(boolean on) {
            if (!on && !value.equalsIgnoreCase("off")) throw wrong();
            GcgSystem.setAuto(target, on);
            CommandOutput.sendMessage(
                    sender,
                    on
                            ? "Card game: the server plays your cards, also in the next games."
                            : "Card game: you play your cards yourself.");
        }

        private void give() {
            if (!mayGive()) return;
            if (value.equalsIgnoreCase("all")) {
                GcgCollection.addAllCards(target);
                CommandOutput.sendMessage(sender, "Card game: all cards added.");
                return;
            }
            GcgCollection.addCard(target, number(), 1);
            CommandOutput.sendMessage(sender, "Card game: card added.");
        }

        /** Everybody may watch a game, but not everybody may give out cards or win at once. */
        private boolean mayGive() {
            if (sender == null || sender.getAccount().hasPermission("player.cards.give")) return true;
            CommandOutput.sendMessage(sender, "You are not allowed to do that.");
            return false;
        }

        private int number() {
            try {
                int number = Integer.parseInt(value);
                if (number > 0) return number;
            } catch (NumberFormatException ignored) {
                // Told below.
            }
            throw wrong();
        }

        private CommandLine.ParameterException wrong() {
            return new CommandLine.ParameterException(
                    new CommandLine(this),
                    "Expected: cards auto <on|off>, cards give <all|card>, cards exp <amount>, cards win, cards duel <game>");
        }
    }
}
