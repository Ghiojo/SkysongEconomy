package org.skysongdev.skysongEconomy.nodes.field.render;

import java.util.Objects;

/**
 * A field with something drawn in it, as it is saved: one per farm node, from the moment its
 * journal is written until the last block is put back.
 *
 * @param nodeId     the farm node
 * @param resourceId the farm resource that is planted
 * @param lookId     the look that was drawn
 * @param seed       the number the plan was shuffled with; the same seed draws the same field again
 * @param state      how far the drawing is
 * @param journal    every block the planting changes
 */
public record PlantedField(String nodeId, String resourceId, String lookId, long seed, State state,
                           FieldJournal journal) {
    /** How far a planted field's drawing is. */
    public enum State {
        /** The journal is saved and its blocks are being placed. */
        POPULATING,
        /** Every block is placed. */
        PLANTED,
        /** The blocks are being put back. */
        CLEARING
    }

    public PlantedField {
        Objects.requireNonNull(nodeId, "nodeId");
        Objects.requireNonNull(resourceId, "resourceId");
        Objects.requireNonNull(lookId, "lookId");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(journal, "journal");
    }

    /** @return the same planted field in another state */
    public PlantedField in(State next) {
        return new PlantedField(nodeId, resourceId, lookId, seed, next, journal);
    }
}
