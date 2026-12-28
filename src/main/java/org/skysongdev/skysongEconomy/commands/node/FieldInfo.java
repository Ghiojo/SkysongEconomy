package org.skysongdev.skysongEconomy.commands.node;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.skysongdev.skysongEconomy.nodes.Node;
import org.skysongdev.skysongEconomy.nodes.field.Field;
import org.skysongdev.skysongEconomy.nodes.field.FieldException;
import org.skysongdev.skysongEconomy.nodes.field.FieldGrid;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;

import java.util.List;

/**
 * /skyeco node field info &lt;node&gt;: the field's region and base blocks, and how many cells it
 * has right now. When the cells can't be read, for example because the region was deleted in
 * WorldGuard, the reason is shown in their place.
 */
final class FieldInfo extends FieldSubCommand {
    FieldInfo(NodeCommandSupport support, FieldService fields) {
        super(support, fields, "info", "<node>", 1);
    }

    @Override
    protected void run(CommandSender sender, String[] args) {
        Node node = support.nodes.require(args[0]);
        Field field = requireField(node);
        support.messenger.send(sender, "node.field.info", support.nodeName(node),
                Placeholder.unparsed("id", node.id()),
                Placeholder.unparsed("region", field.region()),
                Placeholder.unparsed("world", field.world()),
                Placeholder.unparsed("blocks", FieldService.describeBlocks(field.baseBlocks())));
        try {
            FieldGrid grid = fields.scan(field);
            support.messenger.send(sender, "node.field.info-cells",
                    Placeholder.unparsed("cells", Integer.toString(grid.size())),
                    Placeholder.unparsed("floors", Integer.toString(grid.floors().size())));
        } catch (FieldException unusable) {
            support.messenger.send(sender, "node.field.info-unusable");
            support.messenger.send(sender, unusable);
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return args.length == 1 ? nodesWithFields(args[0]) : List.of();
    }
}
