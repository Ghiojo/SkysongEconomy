package org.skysongdev.skysongEconomy.commands.node;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.skysongdev.skysongEconomy.nodes.Node;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldDisplay;
import org.skysongdev.skysongEconomy.nodes.field.render.PlantedField;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * /skyeco node field preview &lt;node&gt; &lt;resource|#clear&gt;: draws a farm resource's look in the field
 * without planting anything, for tuning densities and schematics. Refused while something is
 * planted. A preview goes when {@code #clear} is given, when something is planted, on a reload and
 * on a restart.
 */
final class PreviewField extends FieldSubCommand {
    /** Written in place of a resource to take the preview away. */
    static final String CLEAR = "#clear";

    private final FieldDisplay display;
    private final Supplier<Collection<String>> resourceIds;

    /** @param resourceIds the ids of the farm resources that name a look, for tab completion */
    PreviewField(NodeCommandSupport support, FieldService fields, FieldDisplay display,
                 Supplier<Collection<String>> resourceIds) {
        super(support, fields, "preview", "<node> <resource|" + CLEAR + ">", 2);
        this.display = display;
        this.resourceIds = resourceIds;
    }

    @Override
    protected void run(CommandSender sender, String[] args) {
        Node node = support.nodes.require(args[0]);
        requireField(node);
        if (args[1].equalsIgnoreCase(CLEAR)) {
            display.clearPreview(node.id());
            support.messenger.send(sender, "node.field.preview-cleared", support.nodeName(node));
            return;
        }
        Optional<PlantedField> drawn = display.preview(node.id(), args[1].toLowerCase(Locale.ROOT));
        if (drawn.isEmpty()) {
            support.messenger.send(sender, "node.field.preview-failed", support.nodeName(node));
            return;
        }
        support.messenger.send(sender, "node.field.previewed", support.nodeName(node),
                Placeholder.unparsed("id", node.id()),
                Placeholder.unparsed("look", drawn.get().lookId()),
                Placeholder.unparsed("blocks", Integer.toString(drawn.get().journal().size())),
                Placeholder.unparsed("furniture", Integer.toString(drawn.get().journal().furniture().size())),
                Placeholder.unparsed("animals", Integer.toString(drawn.get().journal().animals().size())));
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return nodesWithFields(args[0]);
        }
        if (args.length != 2) {
            return List.of();
        }
        List<String> options = new ArrayList<>(resourceIds.get());
        options.add(CLEAR);
        String typed = args[1].toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.startsWith(typed)).sorted().toList();
    }
}
