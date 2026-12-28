package org.skysongdev.skysongEconomy.commands.node;

import org.skysongdev.skysongEconomy.business.BusinessService;
import org.skysongdev.skysongEconomy.commands.CommandGroup;
import org.skysongdev.skysongEconomy.messaging.Messenger;
import org.skysongdev.skysongEconomy.nodes.NodeService;

/**
 * /skyeco node schematic: staff save what they built as a schematic that field looks place, the
 * files of {@code nodes/fields/schematics}. It is registered under {@code /skyeco node}, so it
 * needs that command's permission.
 */
public final class SchematicCommand extends CommandGroup {
    /** The word after {@code node}. */
    public static final String NAME = "schematic";

    public SchematicCommand(NodeService nodes, BusinessService businesses, Messenger messenger, SchematicTools tools) {
        super(NAME, null, messenger);
        NodeCommandSupport support = new NodeCommandSupport(nodes, businesses, messenger);
        register(new SaveSchematic(support, tools));
        register(new ListSchematics(support, tools));
        register(new PasteSchematic(support, tools));
        register(new DeleteSchematic(support, tools));
    }
}
