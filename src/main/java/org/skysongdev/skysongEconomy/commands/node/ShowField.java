package org.skysongdev.skysongEconomy.commands.node;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.skysongdev.skysongEconomy.nodes.Node;
import org.skysongdev.skysongEconomy.nodes.field.Field;
import org.skysongdev.skysongEconomy.nodes.field.FieldException;
import org.skysongdev.skysongEconomy.nodes.field.FieldGrid;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;
import org.skysongdev.skysongEconomy.nodes.field.server.FieldOutline;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * /skyeco node field show &lt;node&gt;: marks the field's usable cells with particles for a few
 * seconds, so staff see exactly where things can be placed before anything is planted. Only the
 * player who asked sees them.
 */
final class ShowField extends FieldSubCommand {
    private final FieldOutline outline;

    ShowField(NodeCommandSupport support, FieldService fields, FieldOutline outline) {
        super(support, fields, "show", "<node>", 1);
        this.outline = outline;
    }

    @Override
    protected void run(CommandSender sender, String[] args) {
        Optional<Player> player = support.requirePlayer(sender);
        if (player.isEmpty()) {
            return;
        }
        Node node = support.nodes.require(args[0]);
        Field field = requireField(node);
        if (!player.get().getWorld().getName().equals(field.world())) {
            throw new FieldException("node.field.other-world", Map.of("world", field.world()));
        }
        FieldGrid grid = fields.scan(field);
        outline.show(player.get(), field.world(), grid);
        support.messenger.send(sender, "node.field.shown", support.nodeName(node),
                Placeholder.unparsed("cells", Integer.toString(grid.size())),
                Placeholder.unparsed("seconds", Integer.toString(FieldOutline.SECONDS)));
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return args.length == 1 ? nodesWithFields(args[0]) : List.of();
    }
}
