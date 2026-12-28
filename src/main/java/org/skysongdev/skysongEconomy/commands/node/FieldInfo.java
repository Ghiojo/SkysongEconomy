package org.skysongdev.skysongEconomy.commands.node;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.skysongdev.skysongEconomy.nodes.Node;
import org.skysongdev.skysongEconomy.nodes.field.Field;
import org.skysongdev.skysongEconomy.nodes.field.FieldException;
import org.skysongdev.skysongEconomy.nodes.field.FieldGrid;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;
import org.skysongdev.skysongEconomy.nodes.field.render.PlantedField;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * /skyeco node field info &lt;node&gt;: the field's region and base blocks, how many cells it has
 * right now, and what is drawn in it. When the cells can't be read, for example because the
 * region was deleted in WorldGuard, the reason is shown in their place.
 */
final class FieldInfo extends FieldSubCommand {
    private final Function<String, Optional<PlantedField>> drawn;
    private final ToIntFunction<String> animals;

    /**
     * @param drawn   what is drawn in a node's field, by node id
     * @param animals how many animals of a node's field are in the world right now, by node id
     */
    FieldInfo(NodeCommandSupport support, FieldService fields, Function<String, Optional<PlantedField>> drawn,
              ToIntFunction<String> animals) {
        super(support, fields, "info", "<node>", 1);
        this.drawn = drawn;
        this.animals = animals;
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
        Optional<PlantedField> planted = drawn.apply(node.id());
        if (planted.isPresent()) {
            support.messenger.send(sender, "node.field.info-drawn",
                    Placeholder.unparsed("look", planted.get().lookId()),
                    Placeholder.unparsed("resource", planted.get().resourceId()),
                    Placeholder.unparsed("blocks", Integer.toString(planted.get().journal().size())));
            int kept = planted.get().journal().animals().size();
            if (kept > 0) {
                support.messenger.send(sender, "node.field.info-animals",
                        Placeholder.unparsed("present", Integer.toString(animals.applyAsInt(node.id()))),
                        Placeholder.unparsed("count", Integer.toString(kept)));
            }
        } else {
            support.messenger.send(sender, "node.field.info-not-drawn");
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return args.length == 1 ? nodesWithFields(args[0]) : List.of();
    }
}
