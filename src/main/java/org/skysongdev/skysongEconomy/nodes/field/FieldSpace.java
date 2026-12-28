package org.skysongdev.skysongEconomy.nodes.field;

/**
 * The part of a world a field is declared in, as the {@link FieldScanner} reads it: a region and
 * what its blocks are. The server's implementation reads a WorldGuard region and the world's
 * blocks; tests draw one.
 */
public interface FieldSpace {
    /** @return the lowest corner of the box that holds the whole region */
    Corner lowest();

    /** @return the highest corner of the box that holds the whole region */
    Corner highest();

    /** @return whether the region holds that block; regions need not be boxes */
    boolean inRegion(int x, int y, int z);

    /** @return whether that block is one of the field's base floor blocks */
    boolean isBase(int x, int y, int z);

    /** @return whether that block counts as free space, which things may be placed in */
    boolean isFree(int x, int y, int z);

    /** A block position at a corner of a region's bounding box. */
    record Corner(int x, int y, int z) {
    }

    /** @return how many blocks the bounding box holds */
    default long volume() {
        Corner low = lowest();
        Corner high = highest();
        return (long) (high.x() - low.x() + 1) * (high.y() - low.y() + 1) * (high.z() - low.z() + 1);
    }
}
