package org.skysongdev.skysongEconomy.commands.node;

import org.skysongdev.skysongEconomy.business.BusinessService;
import org.skysongdev.skysongEconomy.commands.CommandGroup;
import org.skysongdev.skysongEconomy.messaging.Messenger;
import org.skysongdev.skysongEconomy.nodes.NodeService;
import org.skysongdev.skysongEconomy.nodes.field.FieldRegions;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;
import org.skysongdev.skysongEconomy.nodes.field.FieldSettings;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldDisplay;
import org.skysongdev.skysongEconomy.nodes.field.render.PlantedField;
import org.skysongdev.skysongEconomy.nodes.field.server.FieldOutline;

import java.util.Collection;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/**
 * /skyeco node field: staff declare the field of a farm node, the WorldGuard region that shows
 * what is planted in it. It is registered under {@code /skyeco node}, so it needs that command's permission.
 */
public final class FieldCommand extends CommandGroup {
    /** The word after {@code node}. */
    public static final String NAME = "field";

    /**
     * @param regions  the regions a field can be declared in, for tab completion
     * @param settings the field settings in use, for the names of the base block sets
     * @param outline  shows a field's cells to a player
     * @param drawn    what is drawn in a node's field, by node id
     * @param animals  how many animals of a node's field are in the world right now, by node id
     * @param display  draws fields, for previews and refreshes
     * @param previewable the ids of the farm resources that name a look, for tab completion
     */
    public FieldCommand(NodeService nodes, BusinessService businesses, Messenger messenger, FieldService fields,
                        FieldRegions regions, Supplier<FieldSettings> settings, FieldOutline outline,
                        Function<String, Optional<PlantedField>> drawn, ToIntFunction<String> animals,
                        FieldDisplay display, Supplier<Collection<String>> previewable) {
        super(NAME, null, messenger);
        NodeCommandSupport support = new NodeCommandSupport(nodes, businesses, messenger);
        register(new SetField(support, fields, regions, settings));
        register(new UnsetField(support, fields));
        register(new FieldInfo(support, fields, drawn, animals));
        register(new ShowField(support, fields, outline));
        register(new PreviewField(support, fields, display, previewable));
        register(new RefreshField(support, fields, display));
    }
}
