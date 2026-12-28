package org.skysongdev.skysongEconomy.nodes.field;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldGridTest {
    @Test
    void ringsCountInwardFromTheBorder() {
        FieldGrid grid = FieldDrawing.grid(
                "#######",
                "#.....#",
                "#.....#",
                "#.....#",
                "#.....#",
                "#.....#",
                "#######");

        assertEquals(List.of(
                "#######",
                "#00000#",
                "#01110#",
                "#01210#",
                "#01110#",
                "#00000#",
                "#######"), FieldDrawing.rings(grid, 0, 7, 7));
    }

    @Test
    void aGapInTheFloorIsABorderToo() {
        FieldGrid grid = FieldDrawing.grid(
                ".......",
                ".......",
                "...o...",
                ".......",
                ".......");

        assertEquals(List.of(
                "0000000",
                "0110110",
                "010#010",
                "0110110",
                "0000000"), FieldDrawing.rings(grid, 0, 7, 5));
    }

    @Test
    void anLShapedFloorHasNoFalseCentre() {
        FieldGrid grid = FieldDrawing.grid(
                "...###",
                "...###",
                "......",
                "......",
                "......");

        assertEquals(List.of(
                "000###",
                "010###",
                "011000",
                "011110",
                "000000"), FieldDrawing.rings(grid, 0, 6, 5));
    }

    @Test
    void cellsAtDifferentHeightsAreNotNeighbours() {
        List<FieldCell> cells = new ArrayList<>(FieldDrawing.cellsAt(0, "...", "...", "..."));
        cells.addAll(FieldDrawing.cellsAt(1, "###...", "###...", "###..."));
        FieldGrid grid = FieldGrid.of(cells);

        assertEquals(List.of(0, 1), grid.floors());
        // The east column of the lower terrace touches the upper one, but is still its border.
        assertEquals(0, grid.ring(new FieldCell(2, 0, 1)));
        assertEquals(1, grid.ring(new FieldCell(1, 0, 1)));
        assertEquals(1, grid.ring(new FieldCell(4, 1, 1)));
    }

    @Test
    void openSidesCountsTheSidesWithoutACell() {
        FieldGrid grid = FieldDrawing.grid("...", "...", "...");

        assertEquals(2, grid.openSides(new FieldCell(0, 0, 0)));
        assertEquals(1, grid.openSides(new FieldCell(1, 0, 0)));
        assertEquals(0, grid.openSides(new FieldCell(1, 0, 1)));
        assertEquals(4, FieldDrawing.grid(".").openSides(new FieldCell(0, 0, 0)));
    }

    @Test
    void cellsAreOrderedFloorThenRowThenColumn() {
        FieldGrid grid = FieldGrid.of(List.of(
                new FieldCell(1, 0, 1), new FieldCell(0, 1, 0), new FieldCell(0, 0, 1), new FieldCell(5, 0, 0),
                new FieldCell(5, 0, 0)));

        assertEquals(List.of(new FieldCell(5, 0, 0), new FieldCell(0, 0, 1), new FieldCell(1, 0, 1),
                new FieldCell(0, 1, 0)), List.copyOf(grid.cells()));
        assertEquals(4, grid.size());
    }

    @Test
    void anEmptyGridHasNoCells() {
        FieldGrid grid = FieldDrawing.grid("###", "###");

        assertTrue(grid.isEmpty());
        assertFalse(grid.contains(new FieldCell(0, 0, 0)));
        assertThrows(IllegalArgumentException.class, () -> grid.ring(new FieldCell(0, 0, 0)));
    }
}
