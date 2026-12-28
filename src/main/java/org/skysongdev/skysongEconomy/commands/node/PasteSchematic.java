package org.skysongdev.skysongEconomy.commands.node;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.skysongdev.skysongEconomy.nodes.field.FieldException;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceShape;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * /skyeco node schematic paste &lt;id&gt;: places the schematic with its north-west bottom corner
 * on the block the player stands in, to check what was saved. It only goes into air: if any of
 * its blocks would replace something, nothing is placed. What it places are ordinary blocks, not
 * a field's; staff remove them by hand.
 */
final class PasteSchematic extends NestedNodeSubCommand {
    private static final BlockText AIR = BlockText.parse("air");

    private final SchematicTools tools;

    PasteSchematic(NodeCommandSupport support, SchematicTools tools) {
        super(support, SchematicCommand.NAME, "paste", "<id>", 1);
        this.tools = tools;
    }

    @Override
    protected void run(CommandSender sender, String[] args) {
        Optional<Player> player = support.requirePlayer(sender);
        if (player.isEmpty()) {
            return;
        }
        PieceShape shape = tools.require(args[0]);
        Location feet = player.get().getLocation();
        String world = feet.getWorld().getName();
        for (PieceShape.Block block : shape.blocks()) {
            if (!AIR.covers(tools.canvas().blockAt(world, feet.getBlockX() + block.x(), feet.getBlockY() + block.y(),
                    feet.getBlockZ() + block.z()))) {
                throw new FieldException("node.schematic.no-room", Map.of("id", shape.id(),
                        "x", Integer.toString(shape.sizeX()), "y", Integer.toString(shape.sizeY()),
                        "z", Integer.toString(shape.sizeZ())));
            }
        }
        for (PieceShape.Block block : shape.blocks()) {
            tools.canvas().set(world, feet.getBlockX() + block.x(), feet.getBlockY() + block.y(),
                    feet.getBlockZ() + block.z(), tools.canvas().exact(block.block(), 0));
        }
        support.messenger.send(sender, "node.schematic.pasted",
                Placeholder.unparsed("id", shape.id()),
                Placeholder.unparsed("blocks", Integer.toString(shape.blocks().size())));
        if (!shape.furniture().isEmpty()) {
            support.messenger.send(sender, "node.schematic.pasted-without-furniture",
                    Placeholder.unparsed("count", Integer.toString(shape.furniture().size())));
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return args.length == 1 ? tools.ids(args[0]) : List.of();
    }
}
