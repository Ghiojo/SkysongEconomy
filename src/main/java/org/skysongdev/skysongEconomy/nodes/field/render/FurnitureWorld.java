package org.skysongdev.skysongEconomy.nodes.field.render;

/**
 * Stands furniture in the world and takes it out again, through the custom block plugin it
 * belongs to. Furniture is found again by where it stands and what it is, so both calls can be
 * repeated without doubling or losing one.
 */
public interface FurnitureWorld {
    /** A server without a furniture plugin: nothing can be placed and there is nothing to remove. */
    FurnitureWorld NONE = new FurnitureWorld() {
        @Override
        public boolean place(String world, FieldJournal.Furniture item, String nodeId) {
            return false;
        }

        @Override
        public boolean remove(String world, FieldJournal.Furniture item) {
            return false;
        }
    };

    /**
     * Stands a furniture where the journal has it, marked as that node's field furniture.
     *
     * @return whether it stands there now: true as well when it already did, false when the
     *         plugin has no such furniture or variant
     */
    boolean place(String world, FieldJournal.Furniture item, String nodeId);

    /**
     * Takes out the furniture of that id standing where the journal has it, without drops.
     *
     * @return whether one was there
     */
    boolean remove(String world, FieldJournal.Furniture item);
}
