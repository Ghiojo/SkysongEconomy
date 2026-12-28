package org.skysongdev.skysongEconomy.nodes.field;

/**
 * How large a field may be, so that declaring a huge region is refused instead of freezing the
 * server when someone plants in it.
 *
 * @param maxRegionBlocks the most blocks a region's bounding box may hold
 * @param maxCells        the most usable cells a field may have
 */
public record FieldLimits(long maxRegionBlocks, int maxCells) {
    /** The limits used when the settings file sets none. */
    public static final FieldLimits DEFAULT = new FieldLimits(250_000, 4_096);

    public FieldLimits {
        if (maxRegionBlocks < 1 || maxCells < 1) {
            throw new IllegalArgumentException("Field limits must be 1 or more");
        }
    }
}
