package org.skysongdev.skysongEconomy.nodes.field.animal;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.nodes.field.FieldCell;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cells at y 64: x 0 to 2 at z 0, and x -1 at z -1. Feet stand at y 65. */
class FieldBorderTest {
    private final FieldBorder border = new FieldBorder(List.of(new FieldCell(0, 64, 0), new FieldCell(1, 64, 0),
            new FieldCell(2, 64, 0), new FieldCell(-1, 64, -1)));

    @Test
    void feetOverACellAreInside() {
        assertTrue(border.holds(0.5, 65, 0.5));
        assertTrue(border.holds(2.99, 65, 0.99));
        assertTrue(border.holds(0.0, 65, 0.0));
    }

    @Test
    void oneStepOffTheCellsIsOutside() {
        assertFalse(border.holds(3.01, 65, 0.5), "east of the last cell");
        assertFalse(border.holds(0.5, 65, 1.01), "south of the row");
        assertFalse(border.holds(0.5, 65, -0.01), "north of the row");
        assertFalse(border.holds(-0.01, 65, 0.5), "west of the first cell");
    }

    @Test
    void negativeCoordinatesFallInTheRightCell() {
        assertTrue(border.holds(-0.5, 65, -0.5));
        assertFalse(border.holds(-1.5, 65, -0.5));
        assertFalse(border.holds(-0.5, 65, -1.5));
    }

    @Test
    void anAnimalMayHopAndSinkButNotLeaveByHeight() {
        assertTrue(border.holds(0.5, 66.2, 0.5), "a jump");
        assertTrue(border.holds(0.5, 64.9375, 0.5), "sunk into farmland");
        assertFalse(border.holds(0.5, 68, 0.5), "on a roof above the field");
        assertFalse(border.holds(0.5, 63, 0.5), "in a cellar below it");
    }

    @Test
    void aColumnWithTwoFloorsHoldsBoth() {
        FieldBorder terraced = new FieldBorder(List.of(new FieldCell(0, 64, 0), new FieldCell(0, 70, 0)));

        assertTrue(terraced.holds(0.5, 65, 0.5));
        assertTrue(terraced.holds(0.5, 71, 0.5));
        assertFalse(terraced.holds(0.5, 68.5, 0.5));
    }

    @Test
    void aFieldWithoutRangeHoldsNothing() {
        assertFalse(new FieldBorder(List.of()).holds(0.5, 65, 0.5));
    }
}
