package org.skysongdev.skysongEconomy.nodes.field.plan;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.FieldDrawing;
import org.skysongdev.skysongEconomy.nodes.field.FieldGrid;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.look.AnimalSpec;
import org.skysongdev.skysongEconomy.nodes.field.look.Feature;
import org.skysongdev.skysongEconomy.nodes.field.look.FieldLook;
import org.skysongdev.skysongEconomy.nodes.field.look.Fill;
import org.skysongdev.skysongEconomy.nodes.field.look.GroundBlock;
import org.skysongdev.skysongEconomy.nodes.field.look.Piece;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceCount;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceShape;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.skysongdev.skysongEconomy.nodes.field.plan.PlanDrawing.box;
import static org.skysongdev.skysongEconomy.nodes.field.plan.PlanDrawing.cellsOf;
import static org.skysongdev.skysongEconomy.nodes.field.plan.PlanDrawing.draw;
import static org.skysongdev.skysongEconomy.nodes.field.plan.PlanDrawing.feature;
import static org.skysongdev.skysongEconomy.nodes.field.plan.PlanDrawing.piece;
import static org.skysongdev.skysongEconomy.nodes.field.plan.PlanDrawing.variant;

class FieldPlannerTest {
    /** The test field of the design document: a 14 x 9 floor with a pond and one covered block. */
    private static final String[] PEN = {
            "################",
            "#..............#",
            "#..............#",
            "#.........oo...#",
            "#.........oo...#",
            "#..............#",
            "#......xx......#",
            "#..............#",
            "#..............#",
            "#..............#",
            "################"};
    private static final FieldGrid GRID = FieldDrawing.grid(PEN);
    private static final PieceShape TALL = box("tall", 1, 1, 1);
    private static final PieceShape SHORT = box("short", 1, 1, 1);
    private static final PieceShape HAY = box("hay", 2, 1, 2);
    private static final PieceShape TROUGH = box("Trough", 3, 1, 1);
    private static final PieceShape SHELTER = box("Roof", 3, 2, 3);
    private static final AnimalSpec SHEEP = new AnimalSpec("sheep", 12, 1, 16, AnimalSpec.Movement.WANDER, 0, false);

    private final FieldPlanner planner = new FieldPlanner(16, 24);

    private static FieldLook look(List<Feature> features, Fill fill, List<AnimalSpec> animals) {
        return new FieldLook("test", List.of(), features, fill, animals);
    }

    private static FieldLook sheepPen() {
        return look(List.of(feature(SHELTER, 1, Feature.Where.CORNER),
                        new Feature(piece(TROUGH), new PieceCount.PerAnimals(4, 3), Feature.Where.EDGE)),
                new Fill(Fill.Order.SCATTERED, List.of(
                        new Fill.Variant(new Piece(List.of(box("grass", 1, 1, 1)), true, 0, true), 30),
                        variant(HAY, 6))),
                List.of(SHEEP));
    }

    /** Every piece stands on cells of the field, and no two pieces share a cell or a block. */
    private static void assertSound(FieldGrid grid, FieldPlan plan) {
        Set<FieldCell> cells = new HashSet<>();
        Set<List<Integer>> blocks = new HashSet<>();
        for (Placement placement : plan.placements()) {
            for (FieldCell cell : placement.cells()) {
                assertTrue(grid.contains(cell), placement.shape().id() + " stands off the field at " + cell);
                assertTrue(cells.add(cell), "two pieces share " + cell);
            }
            for (Placement.PlacedBlock block : placement.blocks()) {
                assertTrue(grid.contains(new FieldCell(block.x(), placement.floor(), block.z())),
                        placement.shape().id() + " overhangs at " + block);
                assertTrue(blocks.add(List.of(block.x(), block.y(), block.z())), "two blocks at " + block);
            }
        }
        for (AnimalSeat seat : plan.animals()) {
            assertTrue(grid.contains(seat.cell()), "an animal is off the field at " + seat.cell());
        }
    }

    @Test
    void theSheepPenOfTheDesignIsSound() {
        FieldPlan plan = planner.plan(GRID, sheepPen(), FieldSurvey.OPEN, 7);

        assertSound(GRID, plan);
        assertEquals(120, GRID.size());
        // 120 cells at one sheep per 12 is 10 sheep, and one trough per 4 sheep, rounded up, is 3.
        assertEquals(10, plan.animals().size());
        assertEquals(9, cellsOf(plan, "Roof"));
        assertEquals(9, cellsOf(plan, "Trough"));
        // The fill has 102 cells left: 30% of them is about 31, 6% is about 6 (hay comes in fours).
        assertEquals(31, cellsOf(plan, "grass"), 4);
        assertEquals(6, cellsOf(plan, "hay"), 4);
    }

    @Test
    void theSameSeedGivesTheSamePlanAndAnotherSeedAnotherPlan() {
        FieldPlan first = planner.plan(GRID, sheepPen(), FieldSurvey.OPEN, 7);

        assertEquals(first, planner.plan(GRID, sheepPen(), FieldSurvey.OPEN, 7));
        assertNotEquals(first, planner.plan(GRID, sheepPen(), FieldSurvey.OPEN, 8));
    }

    @Test
    void anEdgeFeatureLiesAlongTheBorderAndCopiesSpreadOut() {
        FieldGrid grid = FieldDrawing.grid(
                ".......",
                ".......",
                ".......",
                ".......",
                ".......");
        FieldPlan plan = planner.plan(grid, look(List.of(feature(TROUGH, 2, Feature.Where.EDGE)), Fill.NONE, List.of()),
                FieldSurvey.OPEN, 1);

        assertEquals(2, plan.placements().size());
        for (Placement trough : plan.placements()) {
            assertTrue(trough.cells().stream().allMatch(cell -> grid.ring(cell) == 0),
                    "a trough sticks into the field: " + draw(grid, plan, 7, 5));
        }
        Placement first = plan.placements().get(0);
        Placement second = plan.placements().get(1);
        assertTrue(Math.abs(first.centreX() - second.centreX()) + Math.abs(first.centreZ() - second.centreZ()) >= 6,
                "the troughs are side by side: " + draw(grid, plan, 7, 5));
    }

    @Test
    void aCornerFeatureGoesIntoACornerAndACentreFeatureIntoTheMiddle() {
        FieldGrid grid = FieldDrawing.grid(
                ".......",
                ".......",
                ".......",
                ".......",
                ".......",
                ".......",
                ".......");
        FieldPlan plan = planner.plan(grid, look(List.of(feature(box("Corner", 2, 1, 2), 1, Feature.Where.CORNER),
                feature(box("Middle", 1, 1, 1), 1, Feature.Where.CENTER)), Fill.NONE, List.of()), FieldSurvey.OPEN, 3);

        Placement corner = plan.placements().get(0);
        assertTrue(Set.of(0, 5).contains(corner.x()) && Set.of(0, 5).contains(corner.z()), draw(grid, plan, 7, 7).toString());
        assertEquals(List.of(new FieldCell(3, 0, 3)), plan.placements().get(1).cells());
    }

    @Test
    void aFeatureThatFitsNowhereIsLeftOut() {
        FieldGrid grid = FieldDrawing.grid("..", "..");

        FieldPlan plan = planner.plan(grid, look(List.of(feature(SHELTER, 1, Feature.Where.CENTER),
                feature(TALL, 1, Feature.Where.CENTER)), Fill.NONE, List.of()), FieldSurvey.OPEN, 1);

        assertEquals(List.of("tall"), plan.placements().stream().map(placement -> placement.shape().id()).toList());
    }

    @Test
    void fullDensityFillsEveryCellAndKeepsTheShares() {
        FieldLook wheat = look(List.of(), new Fill(Fill.Order.ROWS,
                List.of(variant(TALL, 55), variant(SHORT, 25), variant(HAY, 20))), List.of());

        FieldPlan plan = planner.plan(GRID, wheat, FieldSurvey.OPEN, 7);

        assertSound(GRID, plan);
        assertEquals(120, cellsOf(plan, "tall") + cellsOf(plan, "short") + cellsOf(plan, "hay"));
        assertEquals(66, cellsOf(plan, "tall"), 8);
        assertEquals(30, cellsOf(plan, "short"), 8);
        assertEquals(24, cellsOf(plan, "hay"), 8);
    }

    @Test
    void aSparseFillIsSpreadEvenlyNotPackedAtOneEnd() {
        FieldGrid grid = FieldDrawing.grid(
                "....................",
                "....................",
                "....................",
                "....................",
                "....................",
                "....................",
                "....................",
                "....................",
                "....................",
                "....................");
        for (Fill.Order order : Fill.Order.values()) {
            FieldPlan plan = planner.plan(grid, look(List.of(), new Fill(order, List.of(variant(TALL, 30))), List.of()),
                    FieldSurvey.OPEN, 5);

            assertEquals(60, plan.placements().size(), 3);
            long north = plan.placements().stream().filter(placement -> placement.z() < 5).count();
            long west = plan.placements().stream().filter(placement -> placement.x() < 10).count();
            assertEquals(30, north, 8, order + " packs one end: " + draw(grid, plan, 20, 10));
            assertEquals(30, west, 8, order + " packs one side: " + draw(grid, plan, 20, 10));
        }
    }

    @Test
    void aVariantWithAGapKeepsItsCopiesApart() {
        FieldGrid grid = FieldDrawing.grid(".........", ".........", ".........", ".........", ".........");
        Piece tree = new Piece(List.of(TALL), true, 1, false);

        FieldPlan plan = planner.plan(grid, look(List.of(), new Fill(Fill.Order.ROWS, List.of(new Fill.Variant(tree, 100))),
                List.of()), FieldSurvey.OPEN, 2);

        assertEquals(List.of(
                "t.t.t.t.t",
                ".........",
                "t.t.t.t.t",
                ".........",
                "t.t.t.t.t"), draw(grid, plan, 9, 5));
    }

    @Test
    void aPieceThatMayNotTurnKeepsItsDirection() {
        FieldGrid grid = FieldDrawing.grid("...", "...", "...", "...", "...", "...");
        Piece fixed = new Piece(List.of(box("row", 3, 1, 1)), false, 0, false);

        FieldPlan plan = planner.plan(grid, look(List.of(), new Fill(Fill.Order.ROWS, List.of(new Fill.Variant(fixed, 100))),
                List.of()), FieldSurvey.OPEN, 4);

        assertEquals(6, plan.placements().size());
        assertTrue(plan.placements().stream().allMatch(placement -> placement.shape().sizeX() == 3));
    }

    @Test
    void piecesAreNeverPlacedWhereTheSpaceIsTaken() {
        FieldGrid grid = FieldDrawing.grid(".....");
        // A beam two blocks above the floor over the two east cells: only one block of room there.
        FieldSurvey beam = (x, y, z) -> !(y == 2 && x >= 3);
        PieceShape post = box("post", 1, 2, 1);

        FieldPlan plan = planner.plan(grid, look(List.of(), new Fill(Fill.Order.ROWS, List.of(variant(post, 100))), List.of()),
                beam, 1);

        assertEquals(List.of("ppp.."), draw(grid, plan, 5, 1));
    }

    @Test
    void aPieceTallerThanTheHeightLimitIsNeverPlaced() {
        FieldGrid grid = FieldDrawing.grid("...");

        FieldPlan plan = new FieldPlanner(2, 24).plan(grid, look(List.of(feature(box("Tower", 1, 3, 1), 1, Feature.Where.ANYWHERE)),
                Fill.NONE, List.of()), FieldSurvey.OPEN, 1);

        assertTrue(plan.placements().isEmpty());
    }

    @Test
    void aCanopyMayNotReachOverAnythingThatIsNotACell() {
        // A trunk with leaves one block out on every side needs a 3 x 3 patch of cells.
        PieceShape tree = new PieceShape("oak", 3, 2, 3, PieceShape.Footprint.COLUMNS, List.of(
                new PieceShape.Block(1, 0, 1, BlockText.parse("oak_log"), 0),
                new PieceShape.Block(0, 1, 1, BlockText.parse("oak_leaves"), 0),
                new PieceShape.Block(1, 1, 0, BlockText.parse("oak_leaves"), 0),
                new PieceShape.Block(1, 1, 1, BlockText.parse("oak_leaves"), 0),
                new PieceShape.Block(1, 1, 2, BlockText.parse("oak_leaves"), 0),
                new PieceShape.Block(2, 1, 1, BlockText.parse("oak_leaves"), 0)), List.of());
        FieldGrid grid = FieldDrawing.grid(
                "#####",
                "#...#",
                "#...#",
                "#...#",
                "#####");

        FieldPlan plan = planner.plan(grid, look(List.of(), new Fill(Fill.Order.ROWS, List.of(variant(tree, 100))), List.of()),
                FieldSurvey.OPEN, 1);

        assertSound(grid, plan);
        assertEquals(1, plan.placements().size());
        assertEquals(new FieldCell(2, 0, 2), new FieldCell(plan.placements().get(0).x() + 1, 0, plan.placements().get(0).z() + 1));
    }

    @Test
    void animalsAreSpreadOverTheCellsTheyCanWalkOn() {
        FieldGrid grid = FieldDrawing.grid(".........", ".........", ".........");
        AnimalSpec four = new AnimalSpec("cow", 1, 4, 4, AnimalSpec.Movement.STILL, 100, false);
        Piece hedge = new Piece(List.of(box("hedge", 9, 1, 1)), false, 0, false);
        FieldLook look = look(List.of(new Feature(hedge, new PieceCount.Fixed(1), Feature.Where.CENTER)), Fill.NONE, List.of(four));

        FieldPlan plan = planner.plan(grid, look, FieldSurvey.OPEN, 9);

        assertEquals(4, plan.animals().size());
        assertTrue(plan.animals().stream().allMatch(AnimalSeat::baby));
        assertTrue(plan.animals().stream().noneMatch(seat -> seat.cell().z() == 1), "an animal stands in the hedge");
        // The range is where they may walk: every cell but the hedge's, and every animal starts in it.
        assertEquals(18, plan.range().size());
        assertTrue(plan.range().stream().noneMatch(cell -> cell.z() == 1));
        assertTrue(plan.animals().stream().allMatch(seat -> plan.range().contains(seat.cell())));
        // Four animals on two rows of nine: no two of them close together.
        for (AnimalSeat a : plan.animals()) {
            for (AnimalSeat b : plan.animals()) {
                assertTrue(a == b || Math.abs(a.cell().x() - b.cell().x()) + Math.abs(a.cell().z() - b.cell().z()) >= 2);
            }
        }
    }

    @Test
    void theServerLimitCutsTheLaterAnimalsFirst() {
        AnimalSpec sheep = new AnimalSpec("sheep", 10, 0, 100, AnimalSpec.Movement.WANDER, 0, false);
        AnimalSpec cows = new AnimalSpec("cow", 10, 0, 100, AnimalSpec.Movement.WANDER, 0, false);

        FieldPlan plan = new FieldPlanner(16, 15).plan(GRID, look(List.of(), Fill.NONE, List.of(sheep, cows)), FieldSurvey.OPEN, 1);

        assertEquals(12, plan.animals().stream().filter(seat -> seat.spec() == sheep).count());
        assertEquals(3, plan.animals().stream().filter(seat -> seat.spec() == cows).count());
    }

    @Test
    void theGroundIsPaintedByWeightOnEveryCell() {
        FieldLook look = new FieldLook("test", List.of(new GroundBlock(BlockText.parse("grass_block"), 3),
                new GroundBlock(BlockText.parse("coarse_dirt"), 1)), List.of(), Fill.NONE, List.of());

        FieldPlan plan = planner.plan(GRID, look, FieldSurvey.OPEN, 7);

        assertEquals(GRID.cells(), plan.ground().keySet());
        long grass = plan.ground().values().stream().filter(BlockText.parse("grass_block")::equals).count();
        assertEquals(90, grass, 15);
        assertFalse(plan.isEmpty());
    }

    @Test
    void swappingOnlyTheBlocksKeepsEveryPieceOnItsCell() {
        // A winter look with the same shapes and densities as the summer one, in other blocks.
        FieldLook summer = look(List.of(feature(TROUGH, 1, Feature.Where.EDGE)),
                new Fill(Fill.Order.ROWS, List.of(variant(TALL, 60), variant(HAY, 20))), List.of());
        FieldLook winter = look(List.of(feature(box("Frozen", 3, 1, 1), 1, Feature.Where.EDGE)),
                new Fill(Fill.Order.ROWS, List.of(variant(box("dead", 1, 1, 1), 60), variant(box("snowy", 2, 1, 2), 20))),
                List.of());

        List<List<FieldCell>> summerCells = planner.plan(GRID, summer, FieldSurvey.OPEN, 11).placements().stream()
                .map(Placement::cells).toList();
        List<List<FieldCell>> winterCells = planner.plan(GRID, winter, FieldSurvey.OPEN, 11).placements().stream()
                .map(Placement::cells).toList();

        assertEquals(summerCells, winterCells);
    }

    @Test
    void anEmptyFieldOrAnEmptyLookPlansNothing() {
        assertTrue(planner.plan(FieldDrawing.grid("###"), sheepPen(), FieldSurvey.OPEN, 1).isEmpty());
        assertTrue(planner.plan(GRID, look(List.of(), Fill.NONE, List.of()), FieldSurvey.OPEN, 1).isEmpty());
    }
}
