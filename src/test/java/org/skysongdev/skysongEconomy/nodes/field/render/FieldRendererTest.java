package org.skysongdev.skysongEconomy.nodes.field.render;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.nodes.field.DrawnWorld;
import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.FieldSettings;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.look.AnimalSpec;
import org.skysongdev.skysongEconomy.nodes.field.plan.AnimalSeat;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceShape;
import org.skysongdev.skysongEconomy.nodes.field.plan.FieldPlan;
import org.skysongdev.skysongEconomy.nodes.field.plan.Placement;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A 4 by 1 strip of dirt at y 64, x 0 to 3, with air above it. */
class FieldRendererTest {
    private static final BlockText AIR = BlockText.parse("air");

    private final DrawnWorld world = new DrawnWorld().floor(0, 0, 3, 0, 64, "dirt");
    private final MemoryPlantedFieldRepository repository = new MemoryPlantedFieldRepository();
    private final FieldRenderer renderer = newRenderer();

    private FieldRenderer newRenderer() {
        return new FieldRenderer(world, AIR::covers, repository);
    }

    /** @return a plan that turns every cell to farmland and puts the given pieces down */
    private static FieldPlan plan(String ground, Placement... placements) {
        Map<FieldCell, BlockText> swaps = new LinkedHashMap<>();
        if (ground != null) {
            for (int x = 0; x <= 3; x++) {
                swaps.put(new FieldCell(x, 64, 0), BlockText.parse(ground));
            }
        }
        return new FieldPlan(swaps, List.of(placements), List.of());
    }

    private static Placement wheat(int x) {
        return new Placement(PieceShape.ofBlock(BlockText.parse("wheat[age=7]")), x, 64, 0, false, true);
    }

    /** A two-block-high post: a fence with a lantern on it, turned a quarter. */
    private static Placement post(int x) {
        PieceShape shape = new PieceShape("post", 1, 2, 1, PieceShape.Footprint.COLUMNS, List.of(
                new PieceShape.Block(0, 0, 0, BlockText.parse("oak_fence"), 1),
                new PieceShape.Block(0, 1, 0, BlockText.parse("lantern"), 1)), List.of());
        return new Placement(shape, x, 64, 0, true, false);
    }

    private FieldRenderer.Result populate(FieldPlan plan) {
        return renderer.populate("north", "wheat", "wheat_field", 42L, DrawnWorld.WORLD, plan);
    }

    @Test
    void populatingSwapsTheGroundAndPlacesThePieces() {
        FieldRenderer.Result result = populate(plan("farmland", wheat(0), post(2)));

        assertEquals(new FieldRenderer.Result(7, 0, 0), result);
        assertEquals("farmland", world.at(0, 64, 0));
        assertEquals("wheat[age=7]", world.at(0, 65, 0));
        assertEquals("oak_fence[turned=1]", world.at(2, 65, 0));
        assertEquals("lantern[turned=1]", world.at(2, 66, 0));
        assertEquals("air", world.at(1, 65, 0));
    }

    @Test
    void theJournalIsSavedBeforeTheFirstBlockChangesAndEachStateAfterIt() {
        world.crashAfter(0);

        assertThrows(IllegalStateException.class, () -> populate(plan("farmland", wheat(0))));

        assertEquals(List.of("save north POPULATING"), repository.writes());
        assertEquals(5, repository.saved().get("north").journal().size());
        assertEquals(0, world.sets());
    }

    @Test
    void whenTheJournalCantBeSavedNothingIsPlaced() {
        repository.fail();

        assertThrows(IllegalStateException.class, () -> populate(plan("farmland", wheat(0))));

        assertEquals(0, world.sets());
        assertTrue(renderer.find("north").isEmpty());
    }

    @Test
    void thePlantedFieldRemembersWhatWasDrawn() {
        populate(plan("farmland", wheat(0), wheat(1)));

        PlantedField planted = renderer.find("north").orElseThrow();
        assertEquals("wheat", planted.resourceId());
        assertEquals("wheat_field", planted.lookId());
        assertEquals(42L, planted.seed());
        assertEquals(PlantedField.State.PLANTED, planted.state());
        assertEquals(List.of("save north POPULATING", "state north PLANTED"), repository.writes());
        // Ground is piece 0, then each piece in the order it was placed.
        assertEquals(List.of(0, 0, 0, 0, 1, 2), planted.journal().entries().stream().map(FieldJournal.Entry::piece).toList());
    }

    @Test
    void groundThatAlreadyIsWhatTheLookAsksForIsLeftAloneAndNotWrittenDown() {
        world.fill(1, 64, 0, 1, 64, 0, "farmland[moisture=3]");

        populate(plan("farmland"));

        assertEquals(3, renderer.find("north").orElseThrow().journal().size());
        assertEquals("farmland[moisture=3]", world.at(1, 64, 0));
        renderer.clear("north");
        // Clearing can't turn it into the base block: it was never the plugin's.
        assertEquals("farmland[moisture=3]", world.at(1, 64, 0));
        assertEquals("dirt", world.at(0, 64, 0));
    }

    @Test
    void aPieceWhoseSpaceIsNoLongerEmptyIsLeftOutWhole() {
        // Something stands where the post's lantern would go.
        world.fill(2, 66, 0, 2, 66, 0, "oak_leaves");

        FieldRenderer.Result result = populate(plan(null, post(2), wheat(0)));

        assertEquals(new FieldRenderer.Result(1, 0, 1), result);
        assertEquals("air", world.at(2, 65, 0));
        assertEquals("oak_leaves", world.at(2, 66, 0));
        assertEquals("wheat[age=7]", world.at(0, 65, 0));
        // The piece left out takes no piece number.
        assertEquals(List.of(1), renderer.find("north").orElseThrow().journal().entries().stream()
                .map(FieldJournal.Entry::piece).toList());
    }

    @Test
    void clearingPutsBackExactlyWhatWasThere() {
        world.fill(0, 64, 0, 0, 64, 0, "dirt_path");
        world.fill(3, 64, 0, 3, 64, 0, "coarse_dirt");
        populate(plan("farmland", wheat(0), post(2)));

        FieldRenderer.Result result = renderer.clear("north");

        assertEquals(new FieldRenderer.Result(7, 0, 0), result);
        assertEquals(List.of("dirt_path", "dirt", "dirt", "coarse_dirt"),
                List.of(world.at(0, 64, 0), world.at(1, 64, 0), world.at(2, 64, 0), world.at(3, 64, 0)));
        for (int x = 0; x <= 3; x++) {
            assertEquals("air", world.at(x, 65, 0));
            assertEquals("air", world.at(x, 66, 0));
        }
        assertTrue(renderer.find("north").isEmpty());
        assertTrue(repository.saved().isEmpty());
        assertEquals(List.of("save north POPULATING", "state north PLANTED", "state north CLEARING", "delete north"),
                repository.writes());
    }

    @Test
    void clearingLeavesBlocksSomeoneChangedSince() {
        populate(plan("farmland", wheat(0), wheat(1)));
        // Staff replaced one wheat with a chest and dug one farmland out.
        world.fill(1, 65, 0, 1, 65, 0, "chest");
        world.fill(3, 64, 0, 3, 64, 0, "air");

        FieldRenderer.Result result = renderer.clear("north");

        assertEquals(new FieldRenderer.Result(4, 2, 0), result);
        assertEquals("chest", world.at(1, 65, 0));
        assertEquals("air", world.at(3, 64, 0));
        assertEquals("air", world.at(0, 65, 0));
        assertEquals("dirt", world.at(0, 64, 0));
    }

    @Test
    void aPlacedBlockThatChangedItsStateIsStillTakenAway() {
        populate(plan("farmland", wheat(0), wheat(1)));
        // Something the guard does not see changed their states: a custom crop grew, the soil dried.
        world.fill(1, 65, 0, 1, 65, 0, "wheat[age=3]");
        world.fill(0, 64, 0, 0, 64, 0, "farmland[moisture=0]");

        assertTrue(renderer.isFieldBlock(DrawnWorld.WORLD, 1, 65, 0));
        FieldRenderer.Result result = renderer.clear("north");

        assertEquals(0, result.leftAlone());
        assertEquals("air", world.at(1, 65, 0));
        assertEquals("dirt", world.at(0, 64, 0));
    }

    @Test
    void aBlockAlreadyBackIsNotCountedAsSomeoneElses() {
        populate(plan(null, wheat(0), wheat(1)));
        world.fill(1, 65, 0, 1, 65, 0, "air");

        assertEquals(new FieldRenderer.Result(1, 0, 0), renderer.clear("north"));
    }

    @Test
    void clearingAFieldWithNothingDrawnDoesNothing() {
        assertEquals(FieldRenderer.Result.NOTHING, renderer.clear("north"));
        assertTrue(repository.writes().isEmpty());
    }

    @Test
    void aFieldCantBePopulatedTwice() {
        populate(plan(null, wheat(0)));

        assertThrows(IllegalStateException.class, () -> populate(plan(null, wheat(1))));
        assertEquals("air", world.at(1, 65, 0));
    }

    @Test
    void aCrashWhilePopulatingIsFinishedAfterTheRestart() {
        world.crashAfter(3);
        assertThrows(IllegalStateException.class, () -> populate(plan("farmland", wheat(0), post(2))));
        assertEquals("air", world.at(0, 65, 0));
        world.crashAfter(-1);

        FieldRenderer restarted = newRenderer();
        assertEquals(1, restarted.loadAll());
        assertEquals(List.of("north"), restarted.recover());

        assertEquals("farmland", world.at(3, 64, 0));
        assertEquals("wheat[age=7]", world.at(0, 65, 0));
        assertEquals("lantern[turned=1]", world.at(2, 66, 0));
        assertEquals(PlantedField.State.PLANTED, restarted.find("north").orElseThrow().state());
        assertEquals(PlantedField.State.PLANTED, repository.saved().get("north").state());
        // 7 blocks in all: 3 before the crash, 4 after it, none twice.
        assertEquals(7, world.sets());
    }

    @Test
    void aCrashWhileClearingIsFinishedAfterTheRestart() {
        populate(plan("farmland", wheat(0), post(2)));
        world.crashAfter(2);
        assertThrows(IllegalStateException.class, () -> renderer.clear("north"));
        assertEquals(PlantedField.State.CLEARING, repository.saved().get("north").state());
        world.crashAfter(-1);

        FieldRenderer restarted = newRenderer();
        restarted.loadAll();
        assertEquals(List.of("north"), restarted.recover());

        for (int x = 0; x <= 3; x++) {
            assertEquals("dirt", world.at(x, 64, 0));
            assertEquals("air", world.at(x, 65, 0));
        }
        assertEquals("air", world.at(2, 66, 0));
        assertTrue(restarted.find("north").isEmpty());
        assertTrue(repository.saved().isEmpty());
    }

    @Test
    void aPlantedFieldSurvivesARestartUntouched() {
        populate(plan("farmland", wheat(0)));
        int setsBefore = world.sets();

        FieldRenderer restarted = newRenderer();
        restarted.loadAll();

        assertEquals(List.of(), restarted.recover());
        assertEquals(setsBefore, world.sets());
        assertEquals(1, restarted.all().size());

        restarted.clear("north");
        assertEquals("dirt", world.at(0, 64, 0));
        assertEquals("air", world.at(0, 65, 0));
    }

    @Test
    void clearingReadsOnlyTheJournal() {
        // The look, the schematic and the region can all be gone: a new renderer with nothing but
        // the saved journal still clears.
        populate(plan("farmland", post(1)));

        FieldRenderer restarted = newRenderer();
        restarted.loadAll();
        restarted.clear("north");

        assertEquals("dirt", world.at(1, 64, 0));
        assertEquals("air", world.at(1, 65, 0));
        assertEquals("air", world.at(1, 66, 0));
    }

    @Test
    void atAPaceTheFieldFillsOneStepPerTickAndTellsItsListenersAtTheEnd() {
        List<String> told = new ArrayList<>();
        List<String> effects = new ArrayList<>();
        FieldRenderer paced = new FieldRenderer(world, AIR::covers, repository,
                (worldName, pieces, appeared) -> effects.add((appeared ? "+" : "-") + pieces.size()));
        paced.addListener(new FieldRenderer.Listener() {
            @Override
            public void populated(PlantedField field, FieldRenderer.Result result) {
                told.add("populated " + field.state() + " " + result.changed());
            }

            @Override
            public void cleared(PlantedField field, FieldRenderer.Result result) {
                told.add("cleared " + result.changed());
            }
        });
        Pace sweep = new Pace(FieldSettings.Style.SWEEP, 1, Optional.empty());

        paced.populate("north", "wheat", "wheat_field", 42L, DrawnWorld.WORLD, plan(null, wheat(0), wheat(1), wheat(2)), sweep);
        assertEquals(0, world.sets());
        assertTrue(paced.isWorking("north"));

        paced.tick();
        assertEquals(1, world.sets());
        assertEquals(PlantedField.State.POPULATING, paced.find("north").orElseThrow().state());
        paced.tick();
        paced.tick();

        assertEquals(List.of("populated PLANTED 3"), told);
        assertEquals(List.of("+1", "+1", "+1"), effects);
        assertEquals(PlantedField.State.PLANTED, repository.saved().get("north").state());
        assertFalse(paced.isWorking("north"));

        paced.clear("north", sweep);
        paced.tick();
        // The wave passes over the field the same way it came.
        assertEquals("air", world.at(0, 65, 0));
        assertEquals("wheat[age=7]", world.at(2, 65, 0));
        paced.finish("north");

        assertEquals(List.of("populated PLANTED 3", "cleared 3"), told);
        assertTrue(repository.saved().isEmpty());
    }

    @Test
    void aStepThatFailsStopsThatFieldsWorkUntilTheNextStart() {
        Pace sweep = new Pace(FieldSettings.Style.SWEEP, 1, Optional.empty());
        renderer.populate("north", "wheat", "wheat_field", 42L, DrawnWorld.WORLD, plan(null, wheat(0), wheat(1)), sweep);
        renderer.tick();
        world.crashAfter(0);

        assertThrows(IllegalStateException.class, renderer::tick);
        assertFalse(renderer.isWorking("north"));
        world.crashAfter(-1);
        renderer.tick();
        assertEquals("air", world.at(1, 65, 0));

        FieldRenderer restarted = newRenderer();
        restarted.loadAll();
        restarted.recover();
        assertEquals("wheat[age=7]", world.at(1, 65, 0));
    }

    @Test
    void theJournalKeepsThePlansAnimalsAndTheirRange() {
        AnimalSpec sheep = new AnimalSpec("sheep", 4, 1, 8, AnimalSpec.Movement.WANDER, 0, false);
        AnimalSpec cow = new AnimalSpec("cow", 4, 1, 8, AnimalSpec.Movement.STILL, 100, true);
        List<FieldCell> range = List.of(new FieldCell(1, 64, 0), new FieldCell(2, 64, 0), new FieldCell(3, 64, 0));
        FieldPlan plan = new FieldPlan(Map.of(), List.of(wheat(0)),
                List.of(new AnimalSeat(new FieldCell(1, 64, 0), sheep, false), new AnimalSeat(new FieldCell(3, 64, 0), cow, true)),
                range);

        renderer.populate("north", "sheep", "pasture", 42L, DrawnWorld.WORLD, plan);

        FieldJournal journal = repository.saved().get("north").journal();
        assertEquals(List.of(new FieldJournal.Animal(new FieldCell(1, 64, 0), "sheep", false, false, false),
                new FieldJournal.Animal(new FieldCell(3, 64, 0), "cow", true, true, true)), journal.animals());
        assertEquals(range, journal.range());
    }

    @Test
    void listenersHearWhenAFieldStartsToEmptyBeforeAnyBlockIsBack() {
        List<String> heard = new ArrayList<>();
        renderer.addListener(new FieldRenderer.Listener() {
            @Override
            public void clearing(PlantedField field) {
                heard.add("clearing with wheat " + world.at(0, 65, 0));
            }

            @Override
            public void cleared(PlantedField field, FieldRenderer.Result result) {
                heard.add("cleared");
            }
        });
        populate(plan(null, wheat(0)));

        renderer.clear("north");

        assertEquals(List.of("clearing with wheat wheat[age=7]", "cleared"), heard);
    }

    private static Placement bench(int x) {
        return new Placement(PieceShape.ofFurniture("default:bench", null, 1, 1, 1), x, 64, 0, true, false);
    }

    @Test
    void theJournalKeepsTheFurnitureOfThePiecesThatWerePlaced() {
        // A lantern hangs where the second bench would stand.
        world.fill(3, 65, 0, 3, 65, 0, "lantern");

        FieldRenderer.Result result = populate(plan(null, bench(1), wheat(2), bench(3)));

        assertEquals(1, result.skipped());
        assertEquals(List.of(new FieldJournal.Furniture(1.5, 65, 0.5, 0, "default:bench", "")),
                repository.saved().get("north").journal().furniture());
    }

    @Test
    void anEmptyPlanStillCountsAsPlanted() {
        assertEquals(FieldRenderer.Result.NOTHING, populate(plan(null)));

        assertEquals(PlantedField.State.PLANTED, renderer.find("north").orElseThrow().state());
    }
}
