package org.skysongdev.skysongEconomy.nodes.field.look;

import java.util.Locale;

/**
 * Writes a schematic as the file {@link SchematicParser} reads: one block or furniture per line,
 * so a file can be read and edited by hand and compared in version control.
 */
public final class SchematicWriter {
    private SchematicWriter() {
    }

    /**
     * @param shape a shape as captured, not turned: its blocks have no turns
     * @return the file's text
     * @throws IllegalArgumentException when a block of the shape is turned, which a file can't say
     */
    public static String write(PieceShape shape) {
        StringBuilder text = new StringBuilder();
        text.append("# A field schematic. at: counts from the north-west bottom corner: [east, up, south].\n");
        text.append("# Layer 0 sits on top of the ground. Air is never listed.\n");
        text.append("size: {x: ").append(shape.sizeX()).append(", y: ").append(shape.sizeY())
                .append(", z: ").append(shape.sizeZ()).append("}\n");
        text.append("footprint: ").append(shape.footprint().name().toLowerCase(Locale.ROOT)).append('\n');
        if (!shape.blocks().isEmpty()) {
            text.append("blocks:\n");
            for (PieceShape.Block block : shape.blocks()) {
                if (block.turns() != 0) {
                    throw new IllegalArgumentException("A turned shape can't be saved as a schematic");
                }
                text.append("  - {at: [").append(block.x()).append(", ").append(block.y()).append(", ")
                        .append(block.z()).append("], block: ").append(quoted(block.block().toString())).append("}\n");
            }
        }
        if (!shape.furniture().isEmpty()) {
            text.append("furniture:\n");
            for (PieceShape.Furniture item : shape.furniture()) {
                text.append("  - {at: [").append(number(item.x())).append(", ").append(number(item.y())).append(", ")
                        .append(number(item.z())).append("], yaw: ").append(number(item.yaw()))
                        .append(", id: ").append(quoted(item.id()));
                if (item.variant() != null) {
                    text.append(", variant: ").append(quoted(item.variant()));
                }
                text.append("}\n");
            }
        }
        return text.toString();
    }

    private static String quoted(String value) {
        return '"' + value.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
    }

    /** @return the number without a needless {@code .0} and never in exponent form */
    private static String number(double value) {
        if (value == Math.rint(value) && Math.abs(value) < 1e9) {
            return Long.toString((long) value);
        }
        return String.format(Locale.ROOT, "%.4f", value).replaceAll("0+$", "");
    }
}
