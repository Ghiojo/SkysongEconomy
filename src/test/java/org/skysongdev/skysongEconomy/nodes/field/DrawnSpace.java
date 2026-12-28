package org.skysongdev.skysongEconomy.nodes.field;

import java.util.HashMap;
import java.util.Map;

/**
 * A {@link FieldSpace} drawn layer by layer for tests. Each layer is a top view, north at the
 * top; layer 0 is y 0. {@code d} is a base block, a space is free, anything else is another
 * block. Blocks outside the drawing are solid. The region is the whole drawing unless
 * {@link #without} cuts blocks out of it.
 */
public final class DrawnSpace implements FieldSpace {
    private final Map<FieldCell, Character> blocks = new HashMap<>();
    private final Map<FieldCell, Boolean> outside = new HashMap<>();
    private int width;
    private int depth;
    private int height;

    /** Adds the next layer up. */
    public DrawnSpace layer(String... rows) {
        depth = Math.max(depth, rows.length);
        for (int z = 0; z < rows.length; z++) {
            width = Math.max(width, rows[z].length());
            for (int x = 0; x < rows[z].length(); x++) {
                blocks.put(new FieldCell(x, height, z), rows[z].charAt(x));
            }
        }
        height++;
        return this;
    }

    /** Takes one column out of the region, at every height. */
    public DrawnSpace without(int x, int z) {
        for (int y = 0; y < height; y++) {
            outside.put(new FieldCell(x, y, z), true);
        }
        return this;
    }

    @Override
    public Corner lowest() {
        return new Corner(0, 0, 0);
    }

    @Override
    public Corner highest() {
        return new Corner(width - 1, height - 1, depth - 1);
    }

    @Override
    public boolean inRegion(int x, int y, int z) {
        return x >= 0 && x < width && y >= 0 && y < height && z >= 0 && z < depth
                && !outside.containsKey(new FieldCell(x, y, z));
    }

    @Override
    public boolean isBase(int x, int y, int z) {
        return blocks.getOrDefault(new FieldCell(x, y, z), '#') == 'd';
    }

    @Override
    public boolean isFree(int x, int y, int z) {
        return blocks.getOrDefault(new FieldCell(x, y, z), '#') == ' ';
    }
}
