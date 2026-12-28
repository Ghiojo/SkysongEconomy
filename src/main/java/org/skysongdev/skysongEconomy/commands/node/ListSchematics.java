package org.skysongdev.skysongEconomy.commands.node;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceShape;

import java.util.Comparator;
import java.util.List;

/** /skyeco node schematic list: every loaded schematic with its size and how many looks place it. */
final class ListSchematics extends NestedNodeSubCommand {
    private final SchematicTools tools;

    ListSchematics(NodeCommandSupport support, SchematicTools tools) {
        super(support, SchematicCommand.NAME, "list", "", 0);
        this.tools = tools;
    }

    @Override
    protected void run(CommandSender sender, String[] args) {
        List<PieceShape> schematics = tools.schematics().get().all().stream()
                .sorted(Comparator.comparing(PieceShape::id)).toList();
        if (schematics.isEmpty()) {
            support.messenger.send(sender, "node.schematic.list-empty");
            return;
        }
        support.messenger.send(sender, "node.schematic.list-header",
                Placeholder.unparsed("count", Integer.toString(schematics.size())));
        for (PieceShape shape : schematics) {
            support.messenger.send(sender, "node.schematic.list-entry",
                    Placeholder.unparsed("id", shape.id()),
                    Placeholder.unparsed("x", Integer.toString(shape.sizeX())),
                    Placeholder.unparsed("y", Integer.toString(shape.sizeY())),
                    Placeholder.unparsed("z", Integer.toString(shape.sizeZ())),
                    Placeholder.unparsed("blocks", Integer.toString(shape.blocks().size() + shape.furniture().size())),
                    Placeholder.unparsed("looks", Integer.toString(tools.looksUsing(shape.id()).size())));
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return List.of();
    }
}
