package emu.grasscutter.command.commands;

import emu.grasscutter.command.Command;
import emu.grasscutter.command.CommandHandler;
import emu.grasscutter.command.CommandOutput;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.shop.ShopProbe;
import picocli.CommandLine;
import picocli.CommandLine.Parameters;

/**
 * Shop field test switches: "shopprobe goods|shop <field> on|off" leaves a field out,
 * "shopprobe set <field> <value>" forces a goods field, "shopprobe unset <field>",
 * "shopprobe costitems on|off", "shopprobe reset". Shops are read again when reopened.
 */
@Command(
        label = "shopprobe",
        permission = "server.shopprobe",
        targetRequirement = Command.TargetRequirement.NONE)
public final class ShopProbeCommand implements CommandHandler {
    @Override
    public CommandLine createCommandLine(Player sender, Player targetPlayer) {
        return new CommandLine(new Args(sender));
    }

    @CommandLine.Command(name = "shopprobe")
    private static final class Args implements Runnable {
        private final Player sender;

        @Parameters(index = "0", arity = "0..1")
        private String what;

        @Parameters(index = "1", arity = "0..1")
        private String first;

        @Parameters(index = "2", arity = "0..1")
        private String second;

        @Parameters(index = "3", arity = "0..1")
        private String third;

        private Args(Player sender) {
            this.sender = sender;
        }

        @Override
        public void run() {
            try {
                if (what != null)
                    switch (what) {
                        case "goods" -> toggle(ShopProbe.GOODS_OMIT, first, second);
                        case "shop" -> toggle(ShopProbe.SHOP_OMIT, first, second);
                        case "inv" -> toggle(ShopProbe.INVENTORY_OMIT, first, second);
                        case "costume" ->
                                ShopProbe.COSTUME_SET.put(
                                        Integer.parseInt(first), Long.parseLong(second));
                        case "costumeunset" -> ShopProbe.COSTUME_SET.remove(Integer.parseInt(first));
                        case "invadd" -> sendInventoryAs(first == null ? 25278 : Integer.parseInt(first), second);
                        case "invsend" ->
                                emu.grasscutter.Grasscutter.getGameServer()
                                        .getPlayers()
                                        .values()
                                        .forEach(p ->
                                                p.sendPacket(
                                                        new emu.grasscutter.server.packet.send
                                                                .PacketBeyondInventoryDataNotify(p)));
                        case "set" ->
                                ShopProbe.GOODS_SET.put(
                                        Integer.parseInt(first), Long.parseLong(second));
                        case "unset" -> ShopProbe.GOODS_SET.remove(Integer.parseInt(first));
                        case "props" ->
                                sendProps(
                                        Integer.parseInt(first),
                                        Integer.parseInt(second),
                                        third == null ? 0 : Integer.parseInt(third));
                        case "costitems" -> ShopProbe.currencyCostItems = "on".equals(first);
                        case "reset" -> {
                            ShopProbe.GOODS_OMIT.clear();
                            ShopProbe.SHOP_OMIT.clear();
                            ShopProbe.INVENTORY_OMIT.clear();
                            ShopProbe.COSTUME_SET.clear();
                            ShopProbe.GOODS_SET.clear();
                            ShopProbe.currencyCostItems = false;
                        }
                        default -> CommandOutput.sendMessage(sender, "Unknown: " + what);
                    }
            } catch (RuntimeException error) {
                CommandOutput.sendMessage(sender, "Bad arguments: " + error.getMessage());
            }
            CommandOutput.sendMessage(sender, "Shop probe: " + ShopProbe.describe());
        }

        /**
         * Sends every online player the player properties from..to, each with its id minus "subtract" as value,
         * to see which property a client display reads. Skips the properties the server uses.
         */
        private void sendProps(int from, int to, int subtract) {
            var notify = emu.grasscutter.net.proto.PlayerPropNotifyOuterClass.PlayerPropNotify.newBuilder();
            for (int id = from; id <= to; id++) {
                if (emu.grasscutter.game.props.PlayerProperty.getPropById(id) != null) continue;
                notify.putPropMap(
                        id,
                        emu.grasscutter.net.proto.PropValueOuterClass.PropValue.newBuilder()
                                .setType(id)
                                .setIval(id - subtract)
                                .setVal(id - subtract)
                                .build());
            }
            var packet = new emu.grasscutter.net.packet.BasePacket(emu.grasscutter.net.packet.PacketOpcodes.PlayerPropNotify);
            packet.setData(notify.build());
            emu.grasscutter.Grasscutter.getGameServer().getPlayers().values().forEach(p -> p.sendPacket(packet));
            CommandOutput.sendMessage(sender, "Sent " + notify.getPropMapCount() + " test properties");
        }

        /**
         * Sends the Miliastra inventory lists of every online player again under another CmdId,
         * renumbering the fields ("from:to,..."; default for 7.3 PPNGJHPDFDK 25278: costumes 13,
         * suits 2->5, drawings 3->6, emojis 4->10, poses 1028->9, transfer effects 444->4).
         */
        private void sendInventoryAs(int opcode, String mapping) {
            var map = new java.util.HashMap<Integer, Integer>();
            String spec = mapping != null ? mapping : "13:13,2:5,3:6,4:10,1028:9,444:4";
            for (var pair : spec.split(",")) {
                var parts = pair.split(":");
                map.put(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
            }
            int sent = 0;
            for (var player : emu.grasscutter.Grasscutter.getGameServer().getPlayers().values()) {
                var snapshot = emu.grasscutter.game.beyond.BeyondInventorySystem.snapshot(player);
                var out = new java.io.ByteArrayOutputStream();
                var coded = com.google.protobuf.CodedOutputStream.newInstance(out);
                try {
                    for (var entry : snapshot.getAllFields().entrySet()) {
                        var field = entry.getKey();
                        Integer target = map.get(field.getNumber());
                        if (target == null || !field.isRepeated()
                                || field.getJavaType() != com.google.protobuf.Descriptors.FieldDescriptor.JavaType.MESSAGE)
                            continue;
                        for (var item : (java.util.List<?>) entry.getValue())
                            coded.writeMessage(target, (com.google.protobuf.Message) item);
                    }
                    coded.flush();
                } catch (java.io.IOException error) {
                    throw new IllegalStateException(error);
                }
                var packet = new emu.grasscutter.net.packet.BasePacket(opcode);
                packet.setData(out.toByteArray());
                player.sendPacket(packet);
                sent++;
            }
            CommandOutput.sendMessage(sender, "Inventory sent as " + opcode + " to " + sent + " players, fields " + spec);
        }

        private static void toggle(java.util.Set<Integer> set, String field, String value) {
            int number = Integer.parseInt(field);
            if ("on".equals(value)) set.add(number);
            else set.remove(number);
        }
    }
}
