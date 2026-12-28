package org.skysongdev.skysongEconomy.nodes.field.plan;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.look.AnimalSpec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Counts a look's animals and gives each a cell. The first cell is picked by the seed; each next
 * one is the walkable cell furthest from all the cells picked so far, which spreads the herd
 * evenly over a floor of any shape.
 */
final class AnimalPlacer {
    private AnimalPlacer() {
    }

    /**
     * @param cells      the field's usable cells
     * @param maxAnimals the most animals a field may have
     * @return how many of each animal the field gets, in the look's order; later kinds are cut first
     */
    static List<Integer> counts(List<AnimalSpec> animals, int cells, int maxAnimals) {
        List<Integer> counts = new ArrayList<>();
        int left = maxAnimals;
        for (AnimalSpec spec : animals) {
            int count = Math.min(left, spec.count(cells));
            counts.add(count);
            left -= count;
        }
        return counts;
    }

    /**
     * @param counts   how many of each animal, from {@link #counts}
     * @param walkable the cells animals may stand on, in cell order
     * @return the animals and their cells; fewer than asked when the walkable cells run out
     */
    static List<AnimalSeat> seat(List<AnimalSpec> animals, List<Integer> counts, List<FieldCell> walkable, Random random) {
        List<AnimalSpec> herd = new ArrayList<>();
        for (int i = 0; i < animals.size(); i++) {
            herd.addAll(Collections.nCopies(counts.get(i), animals.get(i)));
        }
        // Mixed, so two kinds of animal don't each take one half of the field.
        Collections.shuffle(herd, random);
        List<FieldCell> left = new ArrayList<>(walkable);
        List<FieldCell> picked = new ArrayList<>();
        List<AnimalSeat> seats = new ArrayList<>();
        for (AnimalSpec spec : herd) {
            if (left.isEmpty()) {
                break;
            }
            FieldCell cell = picked.isEmpty() ? left.get(random.nextInt(left.size())) : furthest(left, picked);
            left.remove(cell);
            picked.add(cell);
            seats.add(new AnimalSeat(cell, spec, random.nextInt(100) < spec.babyChance()));
        }
        return seats;
    }

    private static FieldCell furthest(List<FieldCell> cells, List<FieldCell> from) {
        FieldCell best = null;
        int bestDistance = -1;
        for (FieldCell cell : cells) {
            int nearest = Integer.MAX_VALUE;
            for (FieldCell other : from) {
                nearest = Math.min(nearest, Math.abs(cell.x() - other.x()) + Math.abs(cell.y() - other.y())
                        + Math.abs(cell.z() - other.z()));
            }
            if (nearest > bestDistance) {
                bestDistance = nearest;
                best = cell;
            }
        }
        return best;
    }
}
