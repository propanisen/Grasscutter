package emu.grasscutter.command.commands;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.command.*;
import emu.grasscutter.data.GameData;
import emu.grasscutter.game.beyond.*;
import emu.grasscutter.game.beyond.WonderlandLevel.*;
import emu.grasscutter.game.player.Player;
import java.io.IOException;
import java.util.*;

/** Building Wonderlands in the game, see docs/wonderlands.md. */
@Command(
        label = "build",
        aliases = {"b"},
        permission = "",
        permissionTargeted = "player.build.others")
public final class BuildCommand implements CommandHandler {
    private static final String ALL_LEVELS = "player.build.others";
    private static final int MAX_FOUND = 12;
    private static final int MAX_COPIES = 50;
    private static final float MAX_DISTANCE = 200;
    private static final int MAX_TEXT = 500;
    private static final int MAX_ENEMIES = 60;
    private static final int MAX_TREASURES = 200;

    private static final List<String> USAGE =
            List.of(
                    "build new <name> | build edit <name> | build continue - begin a Wonderland, open"
                            + " a saved one, or go on with your draft",
                    "build find <words> - look for blocks, e.g. build find stone floor",
                    "build floor <id> [ahead] [up] [right] - a block to walk on, level with your feet",
                    "build put <id> [ahead] [up] [right] - a block standing on your level",
                    "build copy <count> [ahead] [up] [right] - repeat the selected block",
                    "build move <ahead> [up] [right] | build turn <degrees> | build remove",
                    "build pick [ahead] - select the block next to you, or that many metres ahead"
                            + " | build undo",
                    "build start - players start here | build checkpoint [radius] | build checkpoint"
                            + " remove. The last checkpoint is the finish",
                    "build treasure [ahead] [up] [right] | build enemy <id> [level] [wave] [ahead] [up]"
                            + " [right] - without a distance where you stand; with \"remove\" the"
                            + " last one goes",
                    "build vanish <seconds> | build danger <metres> - for the selected block, 0 ends"
                            + " it",
                    "build time <seconds> - a time limit | build survive <seconds> - hold out so long,"
                            + " the waves start again | build team on|off - fight with your own"
                            + " team instead of the figure",
                    "build name|intro|about|category|tags|author <text>, build about + <more text>",
                    "build reward <item id> <count> | build reward clear",
                    "build test - go the way with the clock | build stop - back to building",
                    "build info | build save | build list | build delete <name> | build reload |"
                            + " build leave");

    @Override
    public void execute(Player sender, Player target, List<String> args) {
        String answer;
        if (target == null) answer = "This command needs a player.";
        else if (args.isEmpty() || args.get(0).equalsIgnoreCase("help"))
            answer = String.join("\n", USAGE);
        else {
            try {
                var rest = args.subList(1, args.size());
                answer = this.run(sender, target, args.get(0).toLowerCase(Locale.ROOT), rest);
            } catch (NumberFormatException e) {
                answer = "That is not a number: " + e.getMessage();
            }
        }
        CommandHandler.sendMessage(sender, answer);
    }

    private String run(Player sender, Player player, String action, List<String> args) {
        if (player.getBeyondAvatarId() == 0)
            return "Make your Wonderland figure first (Paimon menu, Miliastra Wonderland).";
        var text = String.join(" ", args).trim();
        switch (action) {
            case "find" -> {
                return this.find(player, text);
            }
            case "list" -> {
                var names = BeyondBuildSystem.builtBy(player).stream().map(WonderlandLevel::name);
                var list = String.join(", ", names.toList());
                return list.isEmpty() ? "You have not saved a Wonderland yet." : list;
            }
            case "reload" -> {
                if (!mayDo(sender, ALL_LEVELS)) return "You may not do that on this server.";
                WonderlandLevels.reload();
                return WonderlandLevels.all().size() + " Wonderlands are on the list.";
            }
            case "new" -> {
                if (text.isEmpty()) return "It needs a name: build new <name>";
                return opened(BeyondBuildSystem.create(player, shortened(text)));
            }
            case "leave" -> {
                BeyondLevelSystem.leave(player);
                return "You left. The draft is kept: build continue";
            }
            case "continue" -> {
                return opened(BeyondBuildSystem.resume(player));
            }
            case "edit", "delete" -> {
                var level = byName(text);
                if (level == null) return "There is no Wonderland with this name.";
                if (!BeyondBuildSystem.isBuilder(player, level.guid())
                        && !mayDo(sender, ALL_LEVELS)) return "Somebody else built this one.";
                if (action.equals("edit")) return opened(BeyondBuildSystem.open(player, level));
                return this.delete(level);
            }
            default -> {
                if (!BeyondBuildSystem.isBuilding(player))
                    return "You are not building. Begin with: build new <name>";
                return this.change(sender, player, action, args, text);
            }
        }
    }

    private String change(
            Player sender, Player player, String action, List<String> args, String text) {
        var draft = player.getBeyondDraft();
        var level = draft.getLevel();
        if (draft.isTesting() && !action.equals("stop"))
            return "You are trying the way out. Go back to building with: build stop";
        float yaw = player.getRotation().getY();
        String answer;
        switch (action) {
            case "floor", "put" -> {
                if (args.isEmpty()) return "It needs the id of a block: build find <words>";
                var block = WonderlandBlocks.get(Integer.parseInt(args.get(0)));
                if (block.isEmpty() || !BeyondBuildSystem.exists(block.get().id()))
                    return "There is no block with this id.";
                if (isFull(level, 1)) return full();
                var offset = offset(args, 1, 1);
                draft.put(block.get(), player.getPosition(), yaw, offset, action.equals("floor"));
                answer = "Placed: " + describe(player, draft.getSelected());
            }
            case "copy" -> {
                if (draft.getSelected() == null) return nothingSelected();
                int count = args.isEmpty() ? 1 : Integer.parseInt(args.get(0));
                if (count < 1 || count > MAX_COPIES) return "1 to " + MAX_COPIES + " copies.";
                if (isFull(level, count)) return full();
                draft.copy(count, yaw, offset(args, 1, length(draft.getSelected(), yaw)));
                answer = count + " more: " + describe(player, draft.getSelected());
            }
            case "move" -> {
                if (draft.getSelected() == null) return nothingSelected();
                draft.move(yaw, offset(args, 0, 0));
                answer = "Moved: " + describe(player, draft.getSelected());
            }
            case "turn" -> {
                if (draft.getSelected() == null) return nothingSelected();
                draft.turn(args.isEmpty() ? 90 : number(args.get(0)));
                answer = "Turned: " + describe(player, draft.getSelected());
            }
            case "remove" -> {
                if (draft.getSelected() == null) return nothingSelected();
                answer = "Removed: " + describe(player, draft.getSelected());
                draft.remove();
            }
            case "pick" -> {
                float ahead = args.isEmpty() ? 0 : number(args.get(0));
                return draft.pick(player.getPosition(), yaw, ahead)
                        .map(object -> "Selected: " + describe(player, object))
                        .orElse("There are no blocks.");
            }
            case "undo" -> {
                if (!draft.undo()) return "There is nothing to undo.";
                answer = "Undone.";
            }
            case "start" -> {
                draft.change(level.withStart(here(player, 0)));
                answer = "Players start here.";
            }
            case "checkpoint" -> {
                if (text.equalsIgnoreCase("remove")) {
                    if (!draft.removeCheckpoint()) return "There are no checkpoints.";
                    answer = "The last checkpoint is gone.";
                } else {
                    float radius = args.isEmpty() ? 3 : number(args.get(0));
                    if (radius < 1) return "The radius has to be 1 or more.";
                    draft.checkpoint(here(player, radius));
                    answer =
                            "Checkpoint "
                                    + draft.getLevel().checkpoints().size()
                                    + " is here. The last one is the finish.";
                }
            }
            case "treasure", "enemy" -> {
                boolean enemy = action.equals("enemy");
                if (text.equalsIgnoreCase("remove")) {
                    if (!draft.removeLast(enemy)) return "There is none.";
                    answer = "The last one is gone.";
                } else if (enemy) {
                    if (args.isEmpty()) return "build enemy <id> [level] [wave]";
                    int id = Integer.parseInt(args.get(0));
                    if (!GameData.getMonsterDataMap().containsKey(id))
                        return "There is no enemy with this id.";
                    if (level.foes().size() >= MAX_ENEMIES)
                        return "A Wonderland can have " + MAX_ENEMIES + " enemies.";
                    int strength = args.size() > 1 ? Integer.parseInt(args.get(1)) : 1;
                    int wave = args.size() > 2 ? Integer.parseInt(args.get(2)) : 1;
                    if (strength < 1 || strength > 200) return "The level is 1 to 200.";
                    var place = here(player, 0);
                    WonderlandDraft.shift(place.pos(), yaw, offset(args, 3, 0));
                    draft.enemy(new Enemy(id, strength, place.pos(), place.rot(), wave));
                    answer = "Enemy " + draft.getLevel().foes().size() + " comes here.";
                } else {
                    if (level.coins().size() >= MAX_TREASURES)
                        return "A Wonderland can have " + MAX_TREASURES + " treasures.";
                    var place = here(player, 0).pos();
                    WonderlandDraft.shift(place, yaw, offset(args, 0, 0));
                    place[1] = WonderlandDraft.round(place[1] + 0.8f)[0];
                    draft.treasure(new Treasure(place, null));
                    answer = "Treasure " + draft.getLevel().coins().size() + " is here.";
                }
            }
            case "vanish", "danger" -> {
                if (draft.getSelected() == null) return nothingSelected();
                float value = args.isEmpty() ? 0 : number(args.get(0));
                if (value < 0) return "It has to be 0 or more.";
                if (action.equals("vanish")) draft.vanish(value == 0 ? null : value);
                else draft.danger(value == 0 ? null : value);
                answer =
                        value == 0
                                ? "It is an ordinary block again."
                                : action.equals("vanish")
                                        ? "It vanishes " + value + " seconds after a step."
                                        : "Closer than " + value + " metres sends players back.";
            }
            case "time", "survive" -> {
                int seconds = args.isEmpty() ? 0 : Integer.parseInt(args.get(0));
                if (seconds < 0 || seconds > 3600) return "0 to 3600 seconds.";
                boolean survive = action.equals("survive") && seconds > 0;
                draft.change(level.withTimeLimit(seconds).withSurvive(survive));
                answer =
                        seconds == 0
                                ? "No time limit."
                                : survive
                                        ? "Who holds out for " + seconds + " seconds wins."
                                        : seconds + " seconds.";
            }
            case "team" -> {
                boolean team = text.equalsIgnoreCase("on");
                if (team == level.team()) return "It is like that already.";
                draft.change(level.withTeam(team));
                draft.setSafe(level.start());
                BeyondBuildSystem.refresh(player);
                // These worlds have another scene, so the player has to go there.
                BeyondLevelSystem.leave(player);
                return (team
                                ? "Players bring their own team."
                                : "Players use their Wonderland figure.")
                        + " Go on with: build continue";
            }
            case "name", "intro", "about", "category", "tags", "author" -> {
                if (text.isEmpty() && (action.equals("name") || action.equals("author")))
                    return "It needs a text.";
                draft.change(describeAs(level, action, shortened(text)));
                answer = "Noted.";
                if (action.equals("category")
                        && WonderlandCategories.all().stream().noneMatch(text::equalsIgnoreCase))
                    answer +=
                            " The search of the game only knows these categories: "
                                    + String.join(", ", WonderlandCategories.all());
            }
            case "reward" -> {
                if (!mayDo(sender, "player.give")) return "You may not set rewards on this server.";
                var rewards = new ArrayList<Reward>();
                if (!text.equalsIgnoreCase("clear")) {
                    if (args.size() != 2) return "build reward <item id> <count>";
                    var reward =
                            new Reward(Integer.parseInt(args.get(0)), Integer.parseInt(args.get(1)));
                    if (reward.count() < 1 || !GameData.getItemDataMap().containsKey(reward.id()))
                        return "There is no such item.";
                    if (level.rewards() != null) rewards.addAll(level.rewards());
                    rewards.add(reward);
                }
                draft.change(level.withRewards(rewards));
                answer = "Rewards for the first time: " + rewards.size();
            }
            case "test" -> {
                if (!level.hasFinish()) return noFinish();
                BeyondBuildSystem.test(player, true);
                return "The clock starts when you leave the start.";
            }
            case "stop" -> {
                BeyondBuildSystem.test(player, false);
                return "You are building again.";
            }
            case "info" -> {
                return "\"%s\" by %s: %d of %d blocks, %d checkpoints, %d treasures, %d enemies, %d rewards, time limit %d%s, own team %s. You: %s, view %s"
                        .formatted(
                                level.name(),
                                level.author(),
                                level.objects().size(),
                                WonderlandDraft.MAX_OBJECTS,
                                level.way().size(),
                                level.coins().size(),
                                level.foes().size(),
                                level.rewards() == null ? 0 : level.rewards().size(),
                                level.timeLimit(),
                                level.survive() ? " to hold out" : "",
                                level.team(),
                                Arrays.toString(here(player, 0).pos()),
                                Math.round(yaw));
            }
            case "save" -> {
                if (!level.hasFinish()) return noFinish();
                if (WonderlandLevels.get(level.guid()).isEmpty()
                        && BeyondBuildSystem.builtBy(player).size() >= BeyondBuildSystem.MAX_LEVELS)
                    return "You already have " + BeyondBuildSystem.MAX_LEVELS + " Wonderlands.";
                try {
                    return "Saved as "
                            + BeyondBuildSystem.save(player)
                            + ". It is on the list of Wonderlands now.";
                } catch (IOException | RuntimeException e) {
                    Grasscutter.getLogger().warn("Cannot save a Wonderland", e);
                    return "It could not be saved, see the log of the server.";
                }
            }
            default -> {
                return String.join("\n", USAGE);
            }
        }
        draft.setSafe(here(player, 0));
        BeyondBuildSystem.refresh(player);
        return answer;
    }

    private String find(Player player, String text) {
        if (text.isEmpty()) return "What are you looking for? E.g. build find stone floor";
        var language = language(player);
        var found = WonderlandBlocks.search(text, language);
        if (found.isEmpty()) return "No block has these words in its name.";
        var lines = new ArrayList<String>();
        for (var block : found.subList(0, Math.min(MAX_FOUND, found.size())))
            lines.add(
                    String.format(
                            Locale.ROOT,
                            "%d %s (%.1f wide, %.1f high, %.1f long)",
                            block.id(),
                            WonderlandBlocks.name(block, language),
                            block.size()[0],
                            block.size()[1],
                            block.size()[2]));
        if (found.size() > MAX_FOUND)
            lines.add("... and " + (found.size() - MAX_FOUND) + " more, add another word");
        return String.join("\n", lines);
    }

    private String delete(WonderlandLevel level) {
        try {
            WonderlandLevels.delete(level.guid());
            return "Deleted: " + level.name();
        } catch (IOException e) {
            Grasscutter.getLogger().warn("Cannot delete a Wonderland", e);
            return "It could not be deleted, see the log of the server.";
        }
    }

    private static WonderlandLevel describeAs(WonderlandLevel level, String what, String text) {
        return switch (what) {
            case "name" -> level.withName(text);
            case "intro" -> level.withIntro(text);
            // The chat of the game only takes short messages.
            case "about" -> level.withDescription(
                    text.startsWith("+")
                            ? shortened((level.description() + " " + text.substring(1).trim()).trim())
                            : text);
            case "category" -> level.withCategory(text);
            case "author" -> level.withAuthor(text);
            default -> level.withTags(
                    Arrays.stream(text.split(","))
                            .map(String::trim)
                            .filter(tag -> !tag.isEmpty())
                            .toList());
        };
    }

    private static String describe(Player player, Placed object) {
        var name =
                WonderlandBlocks.get(object.id())
                        .map(block -> WonderlandBlocks.name(block, language(player)))
                        .orElse("block");
        return name + " " + object.id() + " at " + Arrays.toString(object.pos());
    }

    /** How long the block is in the direction the player looks, so that copies touch. */
    private static float length(Placed object, float yaw) {
        var size = WonderlandBlocks.get(object.id()).map(WonderlandBlocks.Block::size);
        if (size.isEmpty()) return 1;
        float turned = object.rot() == null ? 0 : object.rot()[1];
        boolean across = Math.floorMod(Math.round((yaw - turned) / 90), 2) == 1;
        return size.get()[across ? 0 : 2];
    }

    private static Point here(Player player, float radius) {
        var place = player.getPosition();
        return new Point(
                WonderlandDraft.round(place.getX(), place.getY() + 0.1f, place.getZ()),
                WonderlandDraft.round(0, player.getRotation().getY(), 0),
                radius);
    }

    /** Ahead, up and right from the words of the command. */
    private static float[] offset(List<String> args, int from, float ahead) {
        var result = new float[] {ahead, 0, 0};
        for (int i = 0; i < 3 && from + i < args.size(); i++) result[i] = number(args.get(from + i));
        return result;
    }

    private static float number(String text) {
        float value = Float.parseFloat(text.replace(',', '.'));
        if (!(Math.abs(value) <= Math.max(360, MAX_DISTANCE))) throw new NumberFormatException(text);
        return value;
    }

    private static WonderlandLevel byName(String name) {
        return WonderlandLevels.all().values().stream()
                .filter(level -> !level.editor() && level.name().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);
    }

    private static String language(Player player) {
        var locale = player.getAccount().getLocale();
        return switch (locale.getLanguage()) {
            case "zh" -> "TW".equals(locale.getCountry()) ? "CHT" : "CHS";
            case "ja" -> "JP";
            case "ko" -> "KR";
            default -> locale.getLanguage().toUpperCase(Locale.ROOT);
        };
    }

    /** The console may do everything. */
    private static boolean mayDo(Player sender, String permission) {
        return sender == null || sender.getAccount().hasPermission(permission);
    }

    private static String opened(String problem) {
        return problem == null ? "You are building. All commands: build help" : problem;
    }

    private static boolean isFull(WonderlandLevel level, int more) {
        return level.objects().size() + more > WonderlandDraft.MAX_OBJECTS;
    }

    private static String full() {
        return "A Wonderland can have " + WonderlandDraft.MAX_OBJECTS + " blocks.";
    }

    private static String nothingSelected() {
        return "No block is selected. Stand next to one: build pick";
    }

    private static String noFinish() {
        return "There is nothing to do yet: it needs a checkpoint, a treasure or an enemy.";
    }

    private static String shortened(String text) {
        return text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text;
    }
}
