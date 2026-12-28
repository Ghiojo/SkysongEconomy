package org.skysongdev.skysongEconomy.commands.node;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.skysongdev.skysongEconomy.nodes.Node;
import org.skysongdev.skysongEconomy.nodes.NodeKind;
import org.skysongdev.skysongEconomy.nodes.field.FieldException;
import org.skysongdev.skysongEconomy.nodes.field.FieldRegions;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;
import org.skysongdev.skysongEconomy.nodes.field.FieldSettings;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * /skyeco node field set &lt;node&gt; &lt;region&gt; &lt;blocks|#set&gt; [world]: declares a farm
 * node's field. The region is a WorldGuard region; the blocks are the field's floor, separated
 * by commas, or {@code #name} for a base block set of {@code nodes/fields/settings.yml}. The world
 * is the one the player stands in unless it is given.
 */
final class SetField extends FieldSubCommand {
    private final FieldRegions regions;
    private final Supplier<FieldSettings> settings;

    SetField(NodeCommandSupport support, FieldService fields, FieldRegions regions, Supplier<FieldSettings> settings) {
        super(support, fields, "set", "<node> <region> <blocks|#set> [world]", 3);
        this.regions = regions;
        this.settings = settings;
    }

    @Override
    protected void run(CommandSender sender, String[] args) {
        Node node = support.nodes.require(args[0]);
        String world = world(sender, args);
        List<BlockText> baseBlocks = fields.readBaseBlocks(args[2]);
        FieldService.Declared declared = fields.declare(node, world, args[1], baseBlocks);
        support.messenger.send(sender, "node.field.set", support.nodeName(node),
                Placeholder.unparsed("region", declared.field().region()),
                Placeholder.unparsed("world", world),
                Placeholder.unparsed("blocks", FieldService.describeBlocks(baseBlocks)),
                Placeholder.unparsed("cells", Integer.toString(declared.grid().size())),
                Placeholder.unparsed("id", node.id()));
    }

    /** @return the world typed, or the one the player is in; a console must type it */
    private static String world(CommandSender sender, String[] args) {
        if (args.length > 3) {
            return args[3];
        }
        if (sender instanceof Player player) {
            return player.getWorld().getName();
        }
        throw new FieldException("node.field.world-needed", Map.of());
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return switch (args.length) {
            case 1 -> support.nodes.all().stream().filter(node -> node.kind() == NodeKind.FARM).map(Node::id)
                    .filter(id -> id.startsWith(typed)).toList();
            case 2 -> sender instanceof Player player
                    ? regions.ids(player.getWorld().getName()).stream().filter(id -> id.startsWith(typed)).toList()
                    : List.of();
            case 3 -> settings.get().baseSets().keySet().stream().map(name -> FieldService.SET_PREFIX + name)
                    .filter(name -> name.startsWith(typed)).toList();
            case 4 -> sender.getServer().getWorlds().stream().map(world -> world.getName())
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
            default -> List.of();
        };
    }
}
