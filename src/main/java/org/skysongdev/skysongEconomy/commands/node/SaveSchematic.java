package org.skysongdev.skysongEconomy.commands.node;

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.skysongdev.skysongEconomy.nodes.field.FieldException;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceShape;
import org.skysongdev.skysongEconomy.nodes.field.look.SchematicCapture;
import org.skysongdev.skysongEconomy.nodes.field.look.SchematicFolder;
import org.skysongdev.skysongEconomy.nodes.field.look.SelectionSource;

import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * /skyeco node schematic save &lt;id&gt; [box] [replace]: saves the player's WorldEdit selection
 * as {@code nodes/fields/schematics/<id>.yml} and loads it at once. Select the piece from the
 * block above the ground up: the lowest layer of the selection is what sits on the ground. Air is
 * not saved. {@code box} reserves the whole selected box on the floor instead of only the columns
 * that hold a block; {@code replace} overwrites a schematic of the same id.
 */
final class SaveSchematic extends NestedNodeSubCommand {
    private static final String BOX = "box";
    private static final String REPLACE = "replace";

    private final SchematicTools tools;

    SaveSchematic(NodeCommandSupport support, SchematicTools tools) {
        super(support, SchematicCommand.NAME, "save", "<id> [box] [replace]", 1);
        this.tools = tools;
    }

    @Override
    protected void run(CommandSender sender, String[] args) {
        Optional<Player> player = support.requirePlayer(sender);
        if (player.isEmpty()) {
            return;
        }
        String id = args[0].toLowerCase(Locale.ROOT);
        List<String> options = Arrays.stream(args).skip(1).map(option -> option.toLowerCase(Locale.ROOT)).toList();
        if (!SchematicFolder.isValidId(id)) {
            throw new FieldException("node.schematic.invalid-id", Map.of("id", args[0]));
        }
        SelectionSource selections = tools.selections()
                .orElseThrow(() -> new FieldException("node.schematic.no-worldedit", Map.of()));
        SchematicCapture.Box box = selections.selection(player.get().getUniqueId())
                .orElseThrow(() -> new FieldException("node.schematic.no-selection", Map.of()));
        if (box.volume() > SchematicCapture.MAX_VOLUME) {
            throw new FieldException("node.schematic.too-large", Map.of("found", Long.toString(box.volume()),
                    "allowed", Integer.toString(SchematicCapture.MAX_VOLUME)));
        }
        if (tools.folder().exists(id) && !options.contains(REPLACE)) {
            throw new FieldException("node.schematic.exists", Map.of("id", id));
        }
        SchematicCapture.Captured captured = tools.capture().capture(id, box,
                options.contains(BOX) ? PieceShape.Footprint.BOX : PieceShape.Footprint.COLUMNS);
        PieceShape shape = captured.shape().orElseThrow(() -> new FieldException("node.schematic.empty", Map.of()));
        try {
            tools.folder().save(shape);
        } catch (UncheckedIOException e) {
            throw new FieldException("node.schematic.not-saved", Map.of("id", id, "reason", e.getCause().getMessage()));
        }
        tools.reload().run();
        support.messenger.send(sender, "node.schematic.saved",
                Placeholder.unparsed("id", id),
                Placeholder.unparsed("blocks", Integer.toString(shape.blocks().size())),
                Placeholder.unparsed("x", Integer.toString(shape.sizeX())),
                Placeholder.unparsed("y", Integer.toString(shape.sizeY())),
                Placeholder.unparsed("z", Integer.toString(shape.sizeZ())),
                Placeholder.unparsed("cells", Integer.toString(shape.columns().size())));
        if (!shape.furniture().isEmpty()) {
            support.messenger.send(sender, "node.schematic.saved-furniture",
                    Placeholder.unparsed("count", Integer.toString(shape.furniture().size())));
        }
        if (captured.leftOut() > 0) {
            support.messenger.send(sender, "node.schematic.left-out",
                    Placeholder.unparsed("count", Integer.toString(captured.leftOut())));
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length < 2) {
            return List.of();
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        return List.of(BOX, REPLACE).stream().filter(option -> option.startsWith(typed)).toList();
    }
}
