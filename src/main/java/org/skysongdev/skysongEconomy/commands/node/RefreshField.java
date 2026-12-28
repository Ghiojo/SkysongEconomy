package org.skysongdev.skysongEconomy.commands.node;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.skysongdev.skysongEconomy.nodes.Node;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldDisplay;

import java.util.ArrayList;
import java.util.List;

/**
 * /skyeco node field refresh &lt;node|#all&gt;: clears what a field shows and draws it again from the
 * look and schematic files as they are now, with a new arrangement. Fields keep what they show
 * when files change, so this is how an edited look reaches a field that is already planted.
 */
final class RefreshField extends FieldSubCommand {
    /** Written in place of a node to refresh every field. */
    static final String ALL = "#all";

    private final FieldDisplay display;

    RefreshField(NodeCommandSupport support, FieldService fields, FieldDisplay display) {
        super(support, fields, "refresh", "<node|" + ALL + ">", 1);
        this.display = display;
    }

    @Override
    protected void run(CommandSender sender, String[] args) {
        if (args[0].equalsIgnoreCase(ALL)) {
            int refreshed = display.refreshAll();
            support.messenger.send(sender, "node.field.refreshed-all",
                    Placeholder.unparsed("count", Integer.toString(refreshed)));
            return;
        }
        Node node = support.nodes.require(args[0]);
        requireField(node);
        display.redraw(node.id());
        support.messenger.send(sender, "node.field.refreshed", support.nodeName(node));
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        List<String> options = new ArrayList<>(nodesWithFields(args[0]));
        if (ALL.startsWith(args[0].toLowerCase())) {
            options.add(ALL);
        }
        return options;
    }
}
