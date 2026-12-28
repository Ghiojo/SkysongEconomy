package org.skysongdev.skysongEconomy.nodes.field.plan;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What a look puts on a field: nothing has been placed yet.
 *
 * @param ground     the block each cell's floor turns into, in cell order; empty when the look keeps the base blocks
 * @param placements the pieces, features first, each in the order it was placed
 * @param animals    the animals and their cells
 * @param range      the cells animals may stand on, in cell order: the cells no piece took, and
 *                   those of pieces that are walkable. Field animals never leave them.
 */
public record FieldPlan(Map<FieldCell, BlockText> ground, List<Placement> placements, List<AnimalSeat> animals,
                        List<FieldCell> range) {
    /** A plan without animals, which needs no range. */
    public FieldPlan(Map<FieldCell, BlockText> ground, List<Placement> placements, List<AnimalSeat> animals) {
        this(ground, placements, animals, List.of());
    }

    public FieldPlan {
        range = List.copyOf(range);
        ground = Collections.unmodifiableMap(new TreeMap<>(ground));
        placements = List.copyOf(placements);
        animals = List.copyOf(animals);
    }

    /** @return whether the plan changes nothing */
    public boolean isEmpty() {
        return ground.isEmpty() && placements.isEmpty() && animals.isEmpty();
    }
}
