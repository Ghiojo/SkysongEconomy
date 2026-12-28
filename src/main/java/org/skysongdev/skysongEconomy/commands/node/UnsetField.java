package org.skysongdev.skysongEconomy.commands.node;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.skysongdev.skysongEconomy.nodes.Node;
import org.skysongdev.skysongEconomy.nodes.field.Field;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;

import java.util.List;

/** /skyeco node field unset &lt;node&gt;: takes a farm node's field away. The region itself stays in WorldGuard. */
final class UnsetField extends FieldSubCommand {
    UnsetField(NodeCommandSupport support, FieldService fields) {
        super(support, fields, "unset", "<node>", 1);
    }

    @Override
    protected void run(CommandSender sender, String[] args) {
        Node node = support.nodes.require(args[0]);
        Field field = requireField(node);
        fields.unset(node.id());
        support.messenger.send(sender, "node.field.unset", support.nodeName(node),
                Placeholder.unparsed("region", field.region()));
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return args.length == 1 ? nodesWithFields(args[0]) : List.of();
    }
}
