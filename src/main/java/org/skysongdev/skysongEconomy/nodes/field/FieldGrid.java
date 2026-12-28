package org.skysongdev.skysongEconomy.nodes.field;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.TreeSet;

/**
 * The usable floor of a field: its cells, and how far each one is from the border.
 * <p>
 * A cell's <em>ring</em> is 0 when one of its four neighbours at the same floor height is not a
 * cell, 1 when it touches a ring 0 cell but no gap, and so on inward. Rings are what "edge" and
 * "centre" mean on a floor of any shape. Cells at different heights are never neighbours, so each
 * terrace of an uneven field has its own border. Immutable.
 */
public final class FieldGrid {
    /** The four directions a cell has neighbours in: east, west, south, north. */
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private final NavigableSet<FieldCell> cells;
    private final Map<FieldCell, Integer> rings;

    private FieldGrid(NavigableSet<FieldCell> cells) {
        this.cells = Collections.unmodifiableNavigableSet(cells);
        this.rings = Map.copyOf(ringsOf(cells));
    }

    /** @return the grid of those cells; duplicates count once */
    public static FieldGrid of(Collection<FieldCell> cells) {
        return new FieldGrid(new TreeSet<>(cells));
    }

    /** @return every cell, in {@link FieldCell}'s order */
    public NavigableSet<FieldCell> cells() {
        return cells;
    }

    public int size() {
        return cells.size();
    }

    public boolean isEmpty() {
        return cells.isEmpty();
    }

    public boolean contains(FieldCell cell) {
        return cells.contains(cell);
    }

    /**
     * @return how many cells lie between that cell and the border, 0 for a cell on the border
     * @throws IllegalArgumentException when the cell is not in the grid
     */
    public int ring(FieldCell cell) {
        Integer ring = rings.get(cell);
        if (ring == null) {
            throw new IllegalArgumentException("Not a cell of this field: " + cell);
        }
        return ring;
    }

    /** @return how many of the cell's four sides touch something that is not a cell, 0 to 4 */
    public int openSides(FieldCell cell) {
        int open = 0;
        for (int[] side : SIDES) {
            if (!cells.contains(cell.offset(side[0], side[1]))) {
                open++;
            }
        }
        return open;
    }

    /** @return the floor heights the field has cells at, lowest first */
    public List<Integer> floors() {
        return cells.stream().map(FieldCell::y).distinct().toList();
    }

    private static Map<FieldCell, Integer> ringsOf(NavigableSet<FieldCell> cells) {
        Map<FieldCell, Integer> rings = new HashMap<>();
        Deque<FieldCell> queue = new ArrayDeque<>();
        for (FieldCell cell : cells) {
            if (neighbours(cell).stream().anyMatch(neighbour -> !cells.contains(neighbour))) {
                rings.put(cell, 0);
                queue.add(cell);
            }
        }
        // Breadth first from the border, so each cell is reached by its shortest way in.
        while (!queue.isEmpty()) {
            FieldCell cell = queue.remove();
            int next = rings.get(cell) + 1;
            for (FieldCell neighbour : neighbours(cell)) {
                if (cells.contains(neighbour) && !rings.containsKey(neighbour)) {
                    rings.put(neighbour, next);
                    queue.add(neighbour);
                }
            }
        }
        return rings;
    }

    private static List<FieldCell> neighbours(FieldCell cell) {
        List<FieldCell> neighbours = new ArrayList<>(SIDES.length);
        for (int[] side : SIDES) {
            neighbours.add(cell.offset(side[0], side[1]));
        }
        return neighbours;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof FieldGrid grid && cells.equals(grid.cells);
    }

    @Override
    public int hashCode() {
        return cells.hashCode();
    }

    @Override
    public String toString() {
        return "FieldGrid" + cells;
    }
}
