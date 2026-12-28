package org.skysongdev.skysongEconomy.nodes.field;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds the usable cells of a field. A block is a cell when the region holds it, it is a base
 * block, and the block directly above it is inside the region and free. So a base block under a
 * fence, underground, or outside the region is never a cell, and only the space above the cells
 * can be built in.
 */
public final class FieldScanner {
    private final FieldLimits limits;

    public FieldScanner(FieldLimits limits) {
        this.limits = limits;
    }

    /**
     * Scans the whole region.
     *
     * @return its cells, none when the region has no usable floor
     * @throws FieldTooLargeException when the region or its floor is past the limits
     */
    public FieldGrid scan(FieldSpace space) {
        long volume = space.volume();
        if (volume > limits.maxRegionBlocks()) {
            throw new FieldTooLargeException(FieldTooLargeException.Kind.REGION, volume, limits.maxRegionBlocks());
        }
        FieldSpace.Corner low = space.lowest();
        FieldSpace.Corner high = space.highest();
        List<FieldCell> cells = new ArrayList<>();
        // The top layer of the region can't hold a cell: the block above it is outside.
        for (int y = low.y(); y < high.y(); y++) {
            for (int z = low.z(); z <= high.z(); z++) {
                for (int x = low.x(); x <= high.x(); x++) {
                    if (isCell(space, x, y, z)) {
                        cells.add(new FieldCell(x, y, z));
                        if (cells.size() > limits.maxCells()) {
                            throw new FieldTooLargeException(FieldTooLargeException.Kind.CELLS, cells.size(),
                                    limits.maxCells());
                        }
                    }
                }
            }
        }
        return FieldGrid.of(cells);
    }

    private static boolean isCell(FieldSpace space, int x, int y, int z) {
        return space.inRegion(x, y, z) && space.isBase(x, y, z)
                && space.inRegion(x, y + 1, z) && space.isFree(x, y + 1, z);
    }
}
