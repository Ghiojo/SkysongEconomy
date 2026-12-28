package org.skysongdev.skysongEconomy.nodes.field.render;

import java.util.function.BiConsumer;

/**
 * Furnishes fields: when a field has finished filling its furniture is stood in it, and when it
 * starts to empty the furniture is the first thing to go. Furniture is not part of the wave that
 * blocks appear in, because it is an entity and not a block.
 */
public final class FieldFurnishing implements FieldRenderer.Listener {
    private final FurnitureWorld world;
    private final BiConsumer<PlantedField, Integer> missing;

    /**
     * @param missing told the field and how many of its furniture could not be placed, when any
     *                could not
     */
    public FieldFurnishing(FurnitureWorld world, BiConsumer<PlantedField, Integer> missing) {
        this.world = world;
        this.missing = missing;
    }

    @Override
    public void populated(PlantedField field, FieldRenderer.Result result) {
        FieldJournal journal = field.journal();
        int failed = 0;
        for (FieldJournal.Furniture item : journal.furniture()) {
            if (!world.place(journal.world(), item, field.nodeId())) {
                failed++;
            }
        }
        if (failed > 0) {
            missing.accept(field, failed);
        }
    }

    @Override
    public void clearing(PlantedField field) {
        FieldJournal journal = field.journal();
        journal.furniture().forEach(item -> world.remove(journal.world(), item));
    }
}
