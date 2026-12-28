package org.skysongdev.skysongEconomy.commands.node;

import org.skysongdev.skysongEconomy.nodes.Node;
import org.skysongdev.skysongEconomy.nodes.field.Field;
import org.skysongdev.skysongEconomy.nodes.field.FieldException;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;

import java.util.List;
import java.util.Map;

/** Base of the /skyeco node field commands: what they share about fields. */
abstract class FieldSubCommand extends NestedNodeSubCommand {
    protected final FieldService fields;

    /** @param requiredArgs how many arguments must be given at least */
    FieldSubCommand(NodeCommandSupport support, FieldService fields, String name, String usage, int requiredArgs) {
        super(support, FieldCommand.NAME, name, usage, requiredArgs);
        this.fields = fields;
    }

    /**
     * @return the node's field
     * @throws FieldException when the node has none
     */
    protected Field requireField(Node node) {
        return fields.find(node.id())
                .orElseThrow(() -> new FieldException("node.field.none", Map.of("id", node.id())));
    }

    /** @return the ids of the nodes that have a field and start with what was typed */
    protected List<String> nodesWithFields(String typed) {
        return support.nodeIds(typed).stream().filter(id -> fields.find(id).isPresent()).toList();
    }
}
