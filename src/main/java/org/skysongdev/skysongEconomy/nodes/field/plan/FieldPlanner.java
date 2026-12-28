package org.skysongdev.skysongEconomy.nodes.field.plan;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.FieldGrid;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.look.FieldLook;
import org.skysongdev.skysongEconomy.nodes.field.look.GroundBlock;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * Turns a field's cells and a look into a plan, in five steps: paint the ground, count the
 * animals, place the features, pack the fill, seat the animals. Features go before the fill
 * because they are the pieces asked for by number, and animals are counted first because features
 * may be counted per animal.
 * <p>
 * Every random choice comes from the seed, each step with its own stream, so the same field, look
 * and seed always give the same plan, and a look that only swaps blocks keeps every piece on the
 * same cell.
 */
public final class FieldPlanner {
    private final int maxHeight;
    private final int maxAnimals;

    /**
     * @param maxHeight  how many blocks above the floor a piece may reach
     * @param maxAnimals the most animals one field gets
     */
    public FieldPlanner(int maxHeight, int maxAnimals) {
        if (maxHeight < 1 || maxAnimals < 0) {
            throw new IllegalArgumentException("maxHeight must be 1 or more and maxAnimals 0 or more");
        }
        this.maxHeight = maxHeight;
        this.maxAnimals = maxAnimals;
    }

    /**
     * @param grid   the field's usable cells, scanned on the empty field
     * @param look   what to put on them
     * @param survey the space above the cells
     * @param seed   where every random choice comes from
     */
    public FieldPlan plan(FieldGrid grid, FieldLook look, FieldSurvey survey, long seed) {
        if (grid.isEmpty()) {
            return new FieldPlan(Map.of(), List.of(), List.of());
        }
        Occupancy occupancy = new Occupancy(grid, survey, maxHeight);
        List<Integer> counts = AnimalPlacer.counts(look.animals(), grid.size(), maxAnimals);
        int animals = counts.stream().mapToInt(Integer::intValue).sum();

        List<Placement> placements = new ArrayList<>(
                new FeaturePlacer(grid, occupancy, stream(seed, 1)).place(look.features(), animals));
        placements.addAll(new FillPlacer(occupancy, stream(seed, 2)).place(look.fill()));
        List<FieldCell> range = occupancy.walkable();
        List<AnimalSeat> seats = AnimalPlacer.seat(look.animals(), counts, range, stream(seed, 3));
        return new FieldPlan(ground(grid, look.ground(), stream(seed, 4)), placements, seats,
                seats.isEmpty() ? List.of() : range);
    }

    /** A step's own random stream, so changing one step's settings doesn't reshuffle the others. */
    private static Random stream(long seed, int step) {
        return new Random(seed * 31 + step);
    }

    private static Map<FieldCell, BlockText> ground(FieldGrid grid, List<GroundBlock> ground, Random random) {
        Map<FieldCell, BlockText> painted = new TreeMap<>();
        int total = ground.stream().mapToInt(GroundBlock::weight).sum();
        if (total == 0) {
            return painted;
        }
        for (FieldCell cell : grid.cells()) {
            int roll = random.nextInt(total);
            for (GroundBlock block : ground) {
                roll -= block.weight();
                if (roll < 0) {
                    painted.put(cell, block.block());
                    break;
                }
            }
        }
        return painted;
    }
}
