package org.skysongdev.skysongEconomy.nodes.field.look;

/** How many copies of a feature a field gets. */
public sealed interface PieceCount {
    /**
     * @param cells   the field's usable cells
     * @param animals the animals the field gets
     * @return how many copies to try to place; fewer are placed when they don't fit
     */
    int copies(int cells, int animals);

    /** Always that many: "put one of these only". */
    record Fixed(int count) implements PieceCount {
        public Fixed {
            if (count < 1) {
                throw new IllegalArgumentException("count must be 1 or more");
            }
        }

        @Override
        public int copies(int cells, int animals) {
            return count;
        }
    }

    /**
     * One for every so many animals, rounded up: "one trough per 4 animals". None without animals.
     *
     * @param animals how many animals share one copy
     * @param max     the most copies
     */
    record PerAnimals(int animals, int max) implements PieceCount {
        public PerAnimals {
            if (animals < 1 || max < 1) {
                throw new IllegalArgumentException("per-animals and max must be 1 or more");
            }
        }

        @Override
        public int copies(int cells, int animalCount) {
            return Math.min(max, (animalCount + animals - 1) / animals);
        }
    }

    /**
     * One for every so many cells of floor, rounded to the nearest.
     *
     * @param cells how many cells share one copy
     * @param min   the fewest copies
     * @param max   the most copies
     */
    record PerCells(int cells, int min, int max) implements PieceCount {
        public PerCells {
            if (cells < 1 || min < 0 || max < min) {
                throw new IllegalArgumentException("per-cells must be 1 or more, and max at least min");
            }
        }

        @Override
        public int copies(int cellCount, int animals) {
            return Math.max(min, Math.min(max, Math.round((float) cellCount / cells)));
        }
    }
}
