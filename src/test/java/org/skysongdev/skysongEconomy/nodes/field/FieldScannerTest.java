package org.skysongdev.skysongEconomy.nodes.field;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldScannerTest {
    private final FieldScanner scanner = new FieldScanner(FieldLimits.DEFAULT);

    @Test
    void onlyBaseBlocksWithFreeSpaceAboveAreCells() {
        // A 5 x 5 claim: a fence ring on grass around a 3 x 3 dirt floor.
        DrawnSpace space = new DrawnSpace()
                .layer("ggggg", "gdddg", "gdddg", "gdddg", "ggggg")
                .layer("fffff", "f   f", "f   f", "f   f", "fffff")
                .layer("     ", "     ", "     ", "     ", "     ");

        FieldGrid grid = scanner.scan(space);

        assertEquals(FieldDrawing.gridAt(0, "#####", "#...#", "#...#", "#...#", "#####"), grid);
        assertEquals(9, grid.size());
    }

    @Test
    void coveredAndBuriedBaseBlocksAreNotCells() {
        DrawnSpace space = new DrawnSpace()
                .layer("ddd")      // buried: dirt under dirt
                .layer("ddd")
                .layer(" s ")      // a stone on the middle block
                .layer("   ");

        assertEquals(List.of(new FieldCell(0, 1, 0), new FieldCell(2, 1, 0)), List.copyOf(scanner.scan(space).cells()));
    }

    @Test
    void baseBlocksOutsideTheRegionAreNotCells() {
        DrawnSpace space = new DrawnSpace().layer("dddd").layer("    ").without(3, 0);

        assertEquals(FieldDrawing.gridAt(0, "...#"), scanner.scan(space));
    }

    @Test
    void theTopLayerOfTheRegionHoldsNoCells() {
        // The space above the dirt is free in the world, but outside the region.
        DrawnSpace space = new DrawnSpace().layer("ddd");

        assertTrue(scanner.scan(space).isEmpty());
    }

    @Test
    void floorsAtSeveralHeightsAreAllFound() {
        DrawnSpace space = new DrawnSpace()
                .layer("dd##")
                .layer("  dd")
                .layer("    ");

        FieldGrid grid = scanner.scan(space);

        assertEquals(List.of(0, 1), grid.floors());
        assertEquals(4, grid.size());
    }

    @Test
    void aRegionPastTheBlockLimitIsRefusedBeforeScanning() {
        DrawnSpace space = new DrawnSpace().layer("ddd", "ddd").layer("   ", "   ");

        FieldTooLargeException refused = assertThrows(FieldTooLargeException.class,
                () -> new FieldScanner(new FieldLimits(11, 100)).scan(space));

        assertEquals(FieldTooLargeException.Kind.REGION, refused.kind());
        assertEquals(12, refused.found());
        assertEquals(11, refused.allowed());
    }

    @Test
    void aFloorPastTheCellLimitIsRefused() {
        DrawnSpace space = new DrawnSpace().layer("ddd", "ddd").layer("   ", "   ");

        FieldTooLargeException refused = assertThrows(FieldTooLargeException.class,
                () -> new FieldScanner(new FieldLimits(100, 5)).scan(space));

        assertEquals(FieldTooLargeException.Kind.CELLS, refused.kind());
        assertEquals(5, refused.allowed());
    }
}
