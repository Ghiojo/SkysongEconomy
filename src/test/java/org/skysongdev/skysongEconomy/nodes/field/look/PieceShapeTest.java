package org.skysongdev.skysongEconomy.nodes.field.look;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PieceShapeTest {
    private static final BlockText LOG = BlockText.parse("oak_log");
    private static final BlockText LEAVES = BlockText.parse("oak_leaves");

    private static PieceShape.Block block(int x, int y, int z, BlockText text) {
        return new PieceShape.Block(x, y, z, text, 0);
    }

    /** A trunk in the middle of a 3 x 3 box, with leaves over the trunk and to its east. */
    private static PieceShape tree(PieceShape.Footprint footprint) {
        return new PieceShape("tree", 3, 2, 3, footprint,
                List.of(block(1, 0, 1, LOG), block(1, 1, 1, LEAVES), block(2, 1, 1, LEAVES)), List.of());
    }

    @Test
    void theFootprintIsTheColumnsThatHoldSomething() {
        PieceShape tree = tree(PieceShape.Footprint.COLUMNS);

        assertEquals(Set.of(new PieceShape.Column(1, 1), new PieceShape.Column(2, 1)), tree.columns());
        assertEquals(2, tree.area());
    }

    @Test
    void aBoxFootprintReservesEveryColumn() {
        assertEquals(9, tree(PieceShape.Footprint.BOX).area());
    }

    @Test
    void aQuarterTurnMovesBlocksClockwise() {
        // Seen from above, x to the right and z down: a trough lying west to east...
        PieceShape trough = new PieceShape("trough", 3, 1, 1, PieceShape.Footprint.COLUMNS,
                List.of(block(0, 0, 0, LOG), block(1, 0, 0, LEAVES), block(2, 0, 0, LEAVES)), List.of());

        PieceShape turned = trough.rotated(1);

        // ...now runs north to south, with its west end at the north.
        assertEquals(1, turned.sizeX());
        assertEquals(3, turned.sizeZ());
        assertEquals(List.of(new PieceShape.Block(0, 0, 0, LOG, 1), new PieceShape.Block(0, 0, 1, LEAVES, 1),
                new PieceShape.Block(0, 0, 2, LEAVES, 1)), turned.blocks());
    }

    @Test
    void fourQuarterTurnsGiveTheSameShape() {
        PieceShape tree = tree(PieceShape.Footprint.COLUMNS);

        assertSame(tree, tree.rotated(4));
        assertSame(tree, tree.rotated(0));
        PieceShape full = tree.rotated(1).rotated(1).rotated(1).rotated(1);
        assertEquals(tree.columns(), full.columns());
        assertEquals(tree.rotated(3).columns(), tree.rotated(-1).columns());
        assertEquals(Set.of(new PieceShape.Column(1, 1), new PieceShape.Column(1, 2)), tree.rotated(1).columns());
    }

    @Test
    void furnitureTurnsItsPlaceAndItsFacing() {
        PieceShape shape = new PieceShape("bench", 2, 1, 1, PieceShape.Footprint.COLUMNS, List.of(),
                List.of(new PieceShape.Furniture(1.5, 0, 0.5, 0, "default:bench", null)));

        PieceShape.Furniture turned = shape.rotated(1).furniture().get(0);

        assertEquals(0.5, turned.x());
        assertEquals(1.5, turned.z());
        assertEquals(90f, turned.yaw());
        assertEquals(Set.of(new PieceShape.Column(1, 0)), shape.columns());
        assertEquals(Set.of(new PieceShape.Column(0, 1)), shape.rotated(1).columns());
    }

    @Test
    void aSingleBlockAndASingleFurnitureAreShapes() {
        PieceShape wheat = PieceShape.ofBlock(BlockText.parse("wheat[age=7]"));
        PieceShape bench = PieceShape.ofFurniture("default:bench", "ground", 2, 1, 1);

        assertEquals("wheat[age=7]", wheat.id());
        assertEquals(1, wheat.area());
        assertFalse(wheat.hasCustomBlocks());
        assertEquals(2, bench.area());
        assertEquals(new PieceShape.Furniture(1.0, 0, 0.5, 0, "default:bench", "ground"), bench.furniture().get(0));
        assertTrue(PieceShape.ofBlock(BlockText.parse("ce:default:corn")).hasCustomBlocks());
    }

    @Test
    void brokenShapesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new PieceShape("a", 1, 1, 1, PieceShape.Footprint.COLUMNS,
                List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new PieceShape("a", 1, 1, 1, PieceShape.Footprint.COLUMNS,
                List.of(block(1, 0, 0, LOG)), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new PieceShape("a", 1, 1, 1, PieceShape.Footprint.COLUMNS,
                List.of(block(0, 0, 0, LOG), block(0, 0, 0, LEAVES)), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new PieceShape("a", 0, 1, 1, PieceShape.Footprint.COLUMNS,
                List.of(block(0, 0, 0, LOG)), List.of()));
    }
}
