package org.skysongdev.skysongEconomy.nodes.field.look;

import java.util.List;

/** Finds the furniture standing in a box of the world, for saving it with a schematic. */
@FunctionalInterface
public interface FurnitureFinder {
    /** A server without a furniture plugin: no box holds any. */
    FurnitureFinder NONE = box -> List.of();

    /**
     * A furniture in the world.
     *
     * @param yaw     the way it faces, in degrees
     * @param id      its id in its plugin, such as {@code default:bench}
     * @param variant the variant it shows
     */
    record Found(double x, double y, double z, float yaw, String id, String variant) {
    }

    /** @return the furniture whose position is inside the box, in no particular order */
    List<Found> within(SchematicCapture.Box box);
}
