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
 */
public record FieldPlan(Map<FieldCell, BlockText> ground, List<Placement> placements, List<AnimalSeat> animals) {
    public FieldPlan {
        ground = Collections.unmodifiableMap(new TreeMap<>(ground));
        placements = List.copyOf(placements);
        animals = List.copyOf(animals);
    }

    /** @return whether the plan changes nothing */
    public boolean isEmpty() {
        return ground.isEmpty() && placements.isEmpty() && animals.isEmpty();
    }
}
