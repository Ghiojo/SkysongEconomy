package org.skysongdev.skysongEconomy.commands.node;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.skysongdev.skysongEconomy.commands.SubCommand;
import org.skysongdev.skysongEconomy.messaging.RefusedException;
import org.skysongdev.skysongEconomy.nodes.field.Field;
import org.skysongdev.skysongEconomy.nodes.field.FieldException;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;
import org.skysongdev.skysongEconomy.nodes.Node;

import java.util.List;
import java.util.Map;

/**
 * Base of the /skyeco node field commands: checks the argument count and turns refused actions
 * into their message, so each command only holds its own steps. They are for staff, as every node
 * command is.
 */
abstract class FieldSubCommand implements SubCommand {
    protected final NodeCommandSupport support;
    protected final FieldService fields;
    private final String name;
    private final String usage;
    private final int requiredArgs;

    /** @param requiredArgs how many arguments must be given at least */
    FieldSubCommand(NodeCommandSupport support, FieldService fields, String name, String usage, int requiredArgs) {
        this.support = support;
        this.fields = fields;
        this.name = name;
        this.usage = usage;
        this.requiredArgs = requiredArgs;
    }

    @Override
    public final String name() {
        return name;
    }

    @Override
    public final String usage() {
        return usage;
    }

    @Override
    public final void execute(CommandSender sender, String[] args) {
        if (args.length < requiredArgs) {
            support.messenger.send(sender, "command.usage",
                    Placeholder.unparsed("usage", "node " + FieldCommand.NAME + " " + name + " " + usage));
            return;
        }
        try {
            run(sender, args);
        } catch (RefusedException refusal) {
            support.messenger.send(sender, refusal);
        }
    }

    /** Runs the command once the arguments are known to be there. */
    protected abstract void run(CommandSender sender, String[] args);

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
