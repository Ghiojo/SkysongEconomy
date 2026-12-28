package org.skysongdev.skysongEconomy.commands.node;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.skysongdev.skysongEconomy.nodes.field.FieldException;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceShape;

import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

/**
 * /skyeco node schematic delete &lt;id&gt;: deletes the schematic's file. A schematic a look still
 * places can't be deleted, because that look would stop loading. Fields already drawn with it are
 * not touched: they clear from their journal, not from the schematic.
 */
final class DeleteSchematic extends NestedNodeSubCommand {
    private final SchematicTools tools;

    DeleteSchematic(NodeCommandSupport support, SchematicTools tools) {
        super(support, SchematicCommand.NAME, "delete", "<id>", 1);
        this.tools = tools;
    }

    @Override
    protected void run(CommandSender sender, String[] args) {
        PieceShape shape = tools.require(args[0]);
        List<String> looks = tools.looksUsing(shape.id());
        if (!looks.isEmpty()) {
            throw new FieldException("node.schematic.in-use", Map.of("id", shape.id(), "looks", String.join(", ", looks)));
        }
        try {
            tools.folder().delete(shape.id());
        } catch (UncheckedIOException e) {
            throw new FieldException("node.schematic.not-deleted",
                    Map.of("id", shape.id(), "reason", e.getCause().getMessage()));
        }
        tools.reload().run();
        support.messenger.send(sender, "node.schematic.deleted", Placeholder.unparsed("id", shape.id()));
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return args.length == 1 ? tools.ids(args[0]) : List.of();
    }
}
