package org.skysongdev.skysongEconomy.nodes.field.look;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PieceCountTest {
    @Test
    void aFixedCountIgnoresTheField() {
        assertEquals(1, new PieceCount.Fixed(1).copies(500, 20));
    }

    @Test
    void perAnimalsRoundsUpAndStopsAtItsMax() {
        PieceCount troughs = new PieceCount.PerAnimals(4, 3);

        assertEquals(0, troughs.copies(120, 0));
        assertEquals(1, troughs.copies(120, 1));
        assertEquals(1, troughs.copies(120, 4));
        assertEquals(2, troughs.copies(120, 5));
        assertEquals(3, troughs.copies(120, 10));
        assertEquals(3, troughs.copies(120, 40));
    }

    @Test
    void perCellsRoundsToTheNearestBetweenItsBounds() {
        PieceCount scarecrows = new PieceCount.PerCells(50, 1, 4);

        assertEquals(1, scarecrows.copies(10, 0));
        assertEquals(2, scarecrows.copies(120, 0));
        assertEquals(4, scarecrows.copies(1000, 0));
    }

    @Test
    void animalsAreCountedFromTheFloor() {
        AnimalSpec sheep = new AnimalSpec("sheep", 12, 2, 16, AnimalSpec.Movement.WANDER, 0, false);

        assertEquals(2, sheep.count(9));
        assertEquals(10, sheep.count(120));
        assertEquals(16, sheep.count(4000));
    }

    @Test
    void countsBelowOneAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new PieceCount.Fixed(0));
        assertThrows(IllegalArgumentException.class, () -> new PieceCount.PerAnimals(0, 3));
        assertThrows(IllegalArgumentException.class, () -> new PieceCount.PerCells(50, 3, 2));
    }
}
