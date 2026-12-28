package org.skysongdev.skysongEconomy.nodes.field.look;

import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.ConfigSection;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Reads one schematic file, which {@code /skyeco node schematic save} writes and staff may edit:
 * <pre>{@code
 * size: {x: 3, y: 1, z: 1}
 * footprint: columns            # columns (only columns that hold something) | box; default columns
 * blocks:
 *   - {at: [0, 0, 0], block: "spruce_trapdoor[facing=west,open=true]"}
 *   - {at: [2, 0, 0], block: "ce:default:feed_box"}
 * furniture:
 *   - {at: [1.5, 1.0, 0.5], yaw: 90, id: "default:salt_lick", variant: ground}
 * }</pre>
 * {@code at} counts from the north-west bottom corner: east, up, south. Layer 0 sits on top of the
 * ground. Air is never listed.
 */
public final class SchematicParser {
    /** The folder, relative to the plugin's data folder. */
    public static final String FOLDER = "nodes/fields/schematics";

    private final BlockChecker blocks;

    /** @param blocks whether the server has a block */
    public SchematicParser(BlockChecker blocks) {
        this.blocks = blocks;
    }

    /**
     * @param id the file name without {@code .yml}
     * @throws ConfigException when anything in the file is missing or wrong
     */
    public PieceShape parse(String id, ConfigSection root) {
        if (!root.contains("size")) {
            throw root.error("size", "is required, like {x: 3, y: 2, z: 1}");
        }
        ConfigSection size = root.section("size");
        List<PieceShape.Block> shapeBlocks = new ArrayList<>();
        for (ConfigSection entry : root.sections("blocks")) {
            double[] at = at(entry);
            for (double part : at) {
                if (part != Math.rint(part)) {
                    throw entry.error("at", "must be whole numbers for a block");
                }
            }
            shapeBlocks.add(new PieceShape.Block((int) at[0], (int) at[1], (int) at[2], block(entry, blocks), 0));
        }
        List<PieceShape.Furniture> furniture = new ArrayList<>();
        for (ConfigSection entry : root.sections("furniture")) {
            double[] at = at(entry);
            furniture.add(new PieceShape.Furniture(at[0], at[1], at[2], (float) entry.number("yaw", 0),
                    entry.requireString("id").strip().toLowerCase(Locale.ROOT), variant(entry)));
        }
        try {
            return new PieceShape(id, size.integer("x", 0), size.integer("y", 0), size.integer("z", 0), footprint(root),
                    shapeBlocks, furniture);
        } catch (IllegalArgumentException e) {
            throw new ConfigException(root.path() + " " + e.getMessage());
        }
    }

    /** Reads the {@code block} of a section and checks the server has it. */
    static BlockText block(ConfigSection section, BlockChecker checker) {
        BlockText block;
        try {
            block = BlockText.parse(section.requireString("block"));
        } catch (IllegalArgumentException e) {
            throw section.error("block", e.getMessage());
        }
        Optional<String> problem = checker.problem(block);
        if (problem.isPresent()) {
            throw section.error("block", problem.get());
        }
        return block;
    }

    /** @return the furniture variant a section names, {@code null} for the default one */
    static String variant(ConfigSection section) {
        String variant = section.string("variant", null);
        return variant == null || variant.isBlank() ? null : variant.strip();
    }

    private static PieceShape.Footprint footprint(ConfigSection root) {
        String text = root.string("footprint", "columns").strip().toLowerCase(Locale.ROOT);
        return switch (text) {
            case "columns" -> PieceShape.Footprint.COLUMNS;
            case "box" -> PieceShape.Footprint.BOX;
            default -> throw root.error("footprint", "must be columns or box");
        };
    }

    private static double[] at(ConfigSection entry) {
        if (!(entry.raw("at") instanceof List<?> list) || list.size() != 3) {
            throw entry.error("at", "is required, like [0, 0, 0]");
        }
        double[] at = new double[3];
        for (int i = 0; i < 3; i++) {
            if (!(list.get(i) instanceof Number number)) {
                throw entry.error("at", "must be three numbers");
            }
            at[i] = number.doubleValue();
        }
        return at;
    }
}
