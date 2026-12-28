package org.skysongdev.skysongEconomy.nodes.field.animal;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * The border field animals may not cross: the cells they may stand on. It is the field's usable
 * floor, not its WorldGuard region and not its fence, so it holds whatever Minecraft itself would
 * allow: an open gate, a missing fence block, a push, water, a slab to hop.
 * <p>
 * An animal is inside when its feet are over one of the cells and not far above or below that
 * cell's top, which lets it hop and bob but not climb out over a neighbouring block.
 */
public final class FieldBorder {
    /** How far below the top of its cell an animal's feet may be: sunk into farmland or a path. */
    static final double BELOW = 0.6;
    /** How far above the top of its cell an animal's feet may be: a jump. */
    static final double ABOVE = 2.5;

    /** The floor heights of each column that has a cell, by the column's packed x and z. */
    private final Map<Long, int[]> floors = new HashMap<>();

    /** @param range the cells animals may stand on */
    public FieldBorder(Collection<FieldCell> range) {
        for (FieldCell cell : range) {
            floors.merge(column(cell.x(), cell.z()), new int[] {cell.y()}, (old, added) -> {
                int[] merged = new int[old.length + 1];
                System.arraycopy(old, 0, merged, 0, old.length);
                merged[old.length] = added[0];
                return merged;
            });
        }
    }

    /** @return whether feet at that place are inside the field */
    public boolean holds(double x, double y, double z) {
        int[] heights = floors.get(column((int) Math.floor(x), (int) Math.floor(z)));
        if (heights == null) {
            return false;
        }
        for (int floor : heights) {
            double aboveTop = y - (floor + 1);
            if (aboveTop >= -BELOW && aboveTop <= ABOVE) {
                return true;
            }
        }
        return false;
    }

    private static long column(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }
}
