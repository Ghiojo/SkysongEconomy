package org.skysongdev.skysongEconomy.nodes.field;

import java.util.List;
import java.util.Optional;

/**
 * The regions fields are declared in. The server's implementation reads WorldGuard; tests draw
 * their own. Nothing else in the field code knows WorldGuard, so another region plugin is one
 * more implementation.
 */
public interface FieldRegions {
    /**
     * @param world  the world's name
     * @param region the region's id; letter case doesn't matter
     * @return the region, empty when the world or the region doesn't exist or the region has no
     *         bounds (WorldGuard's {@code __global__})
     */
    Optional<Region> find(String world, String region);

    /** @return the ids of the regions in that world, for tab completion; empty for an unknown world */
    List<String> ids(String world);

    /** One region: a box that holds it, and which blocks of the box are in it. */
    interface Region {
        /** @return the region's id as the region plugin keeps it */
        String id();

        /** @return the lowest corner of the box that holds the whole region */
        FieldSpace.Corner lowest();

        /** @return the highest corner of the box that holds the whole region */
        FieldSpace.Corner highest();

        /** @return whether the region holds that block; regions need not be boxes */
        boolean contains(int x, int y, int z);

        /** @return whether the two regions' boxes share at least one block */
        default boolean boxMeets(Region other) {
            FieldSpace.Corner low = lowest();
            FieldSpace.Corner high = highest();
            FieldSpace.Corner otherLow = other.lowest();
            FieldSpace.Corner otherHigh = other.highest();
            return low.x() <= otherHigh.x() && otherLow.x() <= high.x()
                    && low.y() <= otherHigh.y() && otherLow.y() <= high.y()
                    && low.z() <= otherHigh.z() && otherLow.z() <= high.z();
        }
    }
}
