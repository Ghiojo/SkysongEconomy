package org.skysongdev.skysongEconomy.nodes.field.render;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.business.BlockPosition;
import org.skysongdev.skysongEconomy.nodes.Node;
import org.skysongdev.skysongEconomy.nodes.NodeKind;
import org.skysongdev.skysongEconomy.nodes.field.DrawnWorld;
import org.skysongdev.skysongEconomy.nodes.field.FieldException;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;
import org.skysongdev.skysongEconomy.nodes.field.FieldSettings;
import org.skysongdev.skysongEconomy.nodes.field.MemoryFieldRepository;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.look.FieldLook;
import org.skysongdev.skysongEconomy.nodes.field.look.Fill;
import org.skysongdev.skysongEconomy.nodes.field.look.GroundBlock;
import org.skysongdev.skysongEconomy.nodes.field.look.Piece;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceShape;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A farm node "north" with a 4 by 1 dirt field at y 64. The resource "wheat" names the look
 * "wheat_field": farmland with wheat on every cell. "carrot" names "carrot_field"; "reeds" names
 * no look.
 */
class FieldDisplayTest {
    private static final BlockText AIR = BlockText.parse("air");
    private static final List<BlockText> DIRT = List.of(BlockText.parse("dirt"));

    private final DrawnWorld world = new DrawnWorld().floor(0, 0, 3, 0, 64, "dirt").region("field", 0, 60, 0, 3, 70, 0);
    private final MemoryPlantedFieldRepository journals = new MemoryPlantedFieldRepository();
    private final MemoryFieldRepository savedFields = new MemoryFieldRepository();
    private final Map<String, String> planted = new HashMap<>();
    private final Map<String, String> lookOfResource = new HashMap<>(Map.of("wheat", "wheat_field", "carrot", "carrot_field"));
    private final Map<String, FieldLook> looks = new HashMap<>();
    private final List<String> log = new ArrayList<>();
    private long nextSeed = 1;
    /** Everything at once, so most tests see the result right after the call. */
    private FieldSettings settings = withAnimation(FieldSettings.Style.INSTANT, 1);
    private BlockPosition nodeBlock;
    /** The look the season asks for instead of the named one; {@code null} outside any season. */
    private String seasonalLook;
    /** Whether players are near the field. */
    private boolean near = true;

    private FieldRenderer renderer;
    private FieldService fields;
    private FieldDisplay display;

    /** @return a look that turns the ground into {@code ground} and puts {@code crop} on every cell */
    private static FieldLook look(String id, String ground, String crop) {
        Piece piece = new Piece(List.of(PieceShape.ofBlock(BlockText.parse(crop))), false, 0, true);
        return new FieldLook(id, List.of(new GroundBlock(BlockText.parse(ground), 1)), List.of(),
                new Fill(Fill.Order.ROWS, List.of(new Fill.Variant(piece, 100))), List.of());
    }

    private static FieldSettings withAnimation(FieldSettings.Style style, int piecesPerTick) {
        FieldSettings base = FieldSettings.DEFAULT;
        FieldSettings.Animation animation = base.animation();
        return new FieldSettings(base.enabled(), base.baseSets(), base.emptyBlocks(), base.limits(), base.maxHeight(),
                base.maxAnimals(), new FieldSettings.Animation(style, piecesPerTick, animation.seasonChange(),
                animation.populateSound(), animation.clearSound(), animation.volume(), animation.populateParticle(),
                animation.clearParticle()), base.playersMayBreak(), base.animals());
    }

    private static Node farm(String id) {
        return Node.create(id, NodeKind.FARM, "crops", null);
    }

    /** Builds everything on the same world and saved rows, as a server start does. */
    @BeforeEach
    void startServer() {
        renderer = new FieldRenderer(world, AIR::covers, journals);
        renderer.loadAll();
        fields = new FieldService(world, renderer.underneath(), () -> FieldSettings.DEFAULT, BlockChecker.ANY,
                savedFields);
        fields.loadAll();
        display = new FieldDisplay(fields, renderer, () -> settings,
                new FieldDisplay.Sources(node -> Optional.ofNullable(planted.get(node)),
                        resource -> Optional.ofNullable(lookOfResource.get(resource)),
                        id -> Optional.ofNullable(looks.get(id)),
                        node -> Optional.ofNullable(nodeBlock),
                        (node, named) -> seasonalLook == null ? named : looks.get(seasonalLook),
                        drawn -> near),
                () -> nextSeed++, log::add);
        fields.addListener(display::redraw);
        looks.putIfAbsent("wheat_field", look("wheat_field", "farmland", "wheat[age=7]"));
        looks.putIfAbsent("carrot_field", look("carrot_field", "farmland", "carrots[age=7]"));
    }

    private void declareField() {
        fields.declare(farm("north"), DrawnWorld.WORLD, "field", DIRT);
    }

    private void plant(String resource) {
        planted.put("north", resource);
        display.sync("north");
    }

    private void takeOut() {
        planted.remove("north");
        display.sync("north");
    }

    private List<String> crops() {
        return List.of(world.at(0, 65, 0), world.at(1, 65, 0), world.at(2, 65, 0), world.at(3, 65, 0));
    }

    private List<String> ground() {
        return List.of(world.at(0, 64, 0), world.at(1, 64, 0), world.at(2, 64, 0), world.at(3, 64, 0));
    }

    private static List<String> four(String block) {
        return List.of(block, block, block, block);
    }

    @Test
    void plantingDrawsTheResourcesLook() {
        declareField();

        plant("wheat");

        assertEquals(four("farmland"), ground());
        assertEquals(four("wheat[age=7]"), crops());
        PlantedField drawn = renderer.find("north").orElseThrow();
        assertEquals("wheat", drawn.resourceId());
        assertEquals("wheat_field", drawn.lookId());
        assertEquals(1L, drawn.seed());
        assertTrue(log.isEmpty());
    }

    @Test
    void takingThePrimerOutClearsTheField() {
        declareField();
        plant("wheat");

        takeOut();

        assertEquals(four("dirt"), ground());
        assertEquals(four("air"), crops());
        assertTrue(renderer.find("north").isEmpty());
    }

    @Test
    void aNodeWithoutAFieldShowsNothing() {
        plant("wheat");

        assertEquals(four("air"), crops());
        assertTrue(log.isEmpty());
    }

    @Test
    void aResourceWithoutALookShowsNothing() {
        declareField();

        plant("reeds");

        assertEquals(four("air"), crops());
        assertTrue(log.isEmpty());
    }

    @Test
    void aLookThatIsNotLoadedShowsNothingAndSaysSo() {
        declareField();
        looks.remove("wheat_field");

        plant("wheat");

        assertEquals(four("air"), crops());
        assertEquals(1, log.size());
        assertTrue(log.get(0).contains("'wheat_field'"), log.get(0));
    }

    @Test
    void anotherResourceReplacesTheDrawing() {
        declareField();
        plant("wheat");

        plant("carrot");

        assertEquals(four("carrots[age=7]"), crops());
        assertEquals("carrot", renderer.find("north").orElseThrow().resourceId());
    }

    @Test
    void aDrawnFieldKeepsWhatItShowsUntilItIsRedrawn() {
        declareField();
        plant("wheat");
        looks.put("wheat_field", look("wheat_field", "coarse_dirt", "dead_bush"));

        display.sync("north");
        assertEquals(four("wheat[age=7]"), crops());
        assertEquals(8, world.sets());

        display.redraw("north");
        assertEquals(four("dead_bush"), crops());
        assertEquals(four("coarse_dirt"), ground());
    }

    @Test
    void aLookThatAppearsAfterAReloadIsDrawnThen() {
        declareField();
        FieldLook wheat = looks.remove("wheat_field");
        plant("wheat");
        assertEquals(four("air"), crops());

        looks.put("wheat_field", wheat);
        display.syncAll();

        assertEquals(four("wheat[age=7]"), crops());
    }

    @Test
    void declaringAFieldOnAPlantedNodeDrawsAtOnce() {
        planted.put("north", "wheat");

        declareField();

        assertEquals(four("wheat[age=7]"), crops());
    }

    @Test
    void takingTheFieldAwayClearsItFirst() {
        declareField();
        plant("wheat");

        fields.unset("north");

        assertEquals(four("dirt"), ground());
        assertEquals(four("air"), crops());
        assertTrue(journals.saved().isEmpty());
    }

    @Test
    void deletingTheNodeClearsItsField() {
        declareField();
        plant("wheat");

        // The farm system gives the primer back, then the node is gone.
        planted.remove("north");
        fields.deleted(farm("north"));

        assertEquals(four("air"), crops());
        assertEquals(four("dirt"), ground());
    }

    @Test
    void aPlantedFieldHasTheSameCellsAsAnEmptyOne() {
        declareField();
        plant("wheat");

        // Wheat stands on every cell and the ground is farmland, yet the field still has 4 dirt cells.
        assertEquals(4, fields.scan(fields.find("north").orElseThrow()).size());
    }

    @Test
    void aFieldCanBeDeclaredAgainWhileItIsPlanted() {
        world.floor(4, 0, 5, 0, 64, "dirt").region("wider", 0, 60, 0, 5, 70, 0);
        declareField();
        plant("wheat");

        fields.declare(farm("north"), DrawnWorld.WORLD, "wider", DIRT);

        assertEquals("wheat[age=7]", world.at(5, 65, 0));
        assertEquals("wheat[age=7]", world.at(0, 65, 0));
        assertEquals(6, renderer.find("north").orElseThrow().journal().entries().stream()
                .filter(entry -> entry.piece() == 0).count());
    }

    @Test
    void aPlantedFieldStillBlocksAnOverlappingOne() {
        world.region("same", 0, 60, 0, 3, 70, 0);
        declareField();
        plant("wheat");

        FieldException refused = assertThrows(FieldException.class,
                () -> fields.declare(farm("south"), DrawnWorld.WORLD, "same", DIRT));

        assertEquals("node.field.overlaps", refused.messageKey());
    }

    @Test
    void aFieldWhoseRegionIsGoneIsNotDrawnButStillClears() {
        declareField();
        plant("wheat");
        world.removeRegion("field");

        takeOut();
        assertEquals(four("air"), crops());
        assertEquals(four("dirt"), ground());

        plant("wheat");
        assertEquals(four("air"), crops());
        assertEquals(1, log.size());
        assertTrue(log.get(0).contains("node.field.region-not-found"), log.get(0));
    }

    @Test
    void whenTheJournalCantBeSavedNothingIsDrawn() {
        declareField();
        journals.fail();

        plant("wheat");

        assertEquals(four("air"), crops());
        assertEquals(four("dirt"), ground());
        assertEquals(1, log.size());
    }

    @Test
    void piecesThatDontFitAreLeftOutNotCutShort() {
        declareField();
        // A two-high crop under a ceiling one block up at x 1.
        PieceShape tall = new PieceShape("corn", 1, 2, 1, PieceShape.Footprint.COLUMNS, List.of(
                new PieceShape.Block(0, 0, 0, BlockText.parse("bamboo"), 0),
                new PieceShape.Block(0, 1, 0, BlockText.parse("bamboo"), 0)), List.of());
        looks.put("wheat_field", new FieldLook("wheat_field", List.of(), List.of(),
                new Fill(Fill.Order.ROWS, List.of(new Fill.Variant(new Piece(List.of(tall), false, 0, true), 100))),
                List.of()));
        world.fill(1, 66, 0, 1, 66, 0, "oak_planks");

        plant("wheat");

        assertEquals(List.of("bamboo", "air", "bamboo", "bamboo"), crops());
        assertEquals("oak_planks", world.at(1, 66, 0));
    }

    @Test
    void aFieldFillsFromTheNodesBlockOutwardAFewPiecesPerTick() {
        settings = withAnimation(FieldSettings.Style.RIPPLE, 1);
        nodeBlock = new BlockPosition(DrawnWorld.WORLD, 4, 65, 0);
        declareField();

        plant("wheat");
        assertEquals(four("air"), crops());
        assertEquals(PlantedField.State.POPULATING, renderer.find("north").orElseThrow().state());

        renderer.tick();
        assertEquals(List.of("air", "air", "air", "wheat[age=7]"), crops());
        renderer.tick();
        assertEquals(List.of("air", "air", "wheat[age=7]", "wheat[age=7]"), crops());
        renderer.tick();
        renderer.tick();

        assertEquals(four("wheat[age=7]"), crops());
        assertEquals(four("farmland"), ground());
        assertEquals(PlantedField.State.PLANTED, renderer.find("north").orElseThrow().state());
    }

    @Test
    void takingThePrimerOutMidFillEmptiesFromWhereItIs() {
        settings = withAnimation(FieldSettings.Style.SWEEP, 1);
        declareField();
        plant("wheat");
        renderer.tick();
        renderer.tick();

        takeOut();
        while (renderer.isWorking("north")) {
            renderer.tick();
        }

        assertEquals(four("air"), crops());
        assertEquals(four("dirt"), ground());
        assertTrue(renderer.find("north").isEmpty());
        assertTrue(journals.saved().isEmpty());
    }

    @Test
    void plantingAgainWhileTheFieldEmptiesFinishesTheEmptyingAtOnce() {
        settings = withAnimation(FieldSettings.Style.SWEEP, 1);
        declareField();
        plant("wheat");
        renderer.finishAll();
        takeOut();
        renderer.tick();
        assertEquals(PlantedField.State.CLEARING, renderer.find("north").orElseThrow().state());

        plant("carrot");
        renderer.finishAll();

        assertEquals(four("carrots[age=7]"), crops());
        assertEquals("carrot", renderer.find("north").orElseThrow().resourceId());
    }

    @Test
    void aFieldThatIsEmptyingIsNotStartedOverBySyncingAgain() {
        settings = withAnimation(FieldSettings.Style.SWEEP, 1);
        declareField();
        plant("wheat");
        renderer.finishAll();
        takeOut();
        renderer.tick();
        int sets = world.sets();

        display.sync("north");

        assertEquals(sets, world.sets());
        assertTrue(renderer.isWorking("north"));
    }

    @Test
    void aBlockTakenWhileTheFieldFillsIsLeftAloneAndNoted() {
        settings = withAnimation(FieldSettings.Style.SWEEP, 1);
        declareField();
        plant("wheat");
        world.fill(3, 65, 0, 3, 65, 0, "chest");

        renderer.finishAll();

        assertEquals("chest", world.at(3, 65, 0));
        assertEquals(1, log.size());
    }

    @Test
    void aRestartLeavesPlantedFieldsAsTheyAre() {
        declareField();
        plant("wheat");
        int sets = world.sets();

        startServer();
        display.start();

        assertEquals(sets, world.sets());
        assertEquals(four("wheat[age=7]"), crops());
        assertTrue(log.isEmpty());
    }

    @Test
    void aRestartFinishesAnInterruptedDrawing() {
        declareField();
        world.crashAfter(5);
        plant("wheat");
        assertEquals(List.of("wheat[age=7]", "air", "air", "air"), crops());
        assertEquals(1, log.size());
        world.crashAfter(-1);

        startServer();
        display.start();

        assertEquals(four("wheat[age=7]"), crops());
        assertEquals(four("farmland"), ground());
        assertEquals(2, log.size());
    }

    @Test
    void aRestartDrawsWhatWasPlantedAndClearsWhatWasTakenOutWhileItWasOff() {
        declareField();
        plant("wheat");
        // The primer went back while the field code was not running, e.g. WorldGuard was missing.
        planted.remove("north");

        startServer();
        display.start();
        assertEquals(four("air"), crops());

        planted.put("north", "carrot");
        startServer();
        display.start();
        assertEquals(four("carrots[age=7]"), crops());
    }

    @Test
    void aNewSeasonRedrawsTheFieldWithItsSeasonalLookAndTheSameSeed() {
        looks.put("wheat_winter", look("wheat_winter", "coarse_dirt", "dead_bush"));
        declareField();
        plant("wheat");
        long seed = renderer.find("north").orElseThrow().seed();

        seasonalLook = "wheat_winter";
        display.seasonChanged();

        assertEquals(List.of("dead_bush", "dead_bush", "dead_bush", "dead_bush"), crops());
        assertEquals("coarse_dirt", world.at(0, 64, 0));
        PlantedField drawn = renderer.find("north").orElseThrow();
        assertEquals("wheat_winter", drawn.lookId());
        assertEquals("wheat", drawn.resourceId());
        assertEquals(seed, drawn.seed());

        // And back when the season ends.
        seasonalLook = null;
        display.seasonChanged();
        assertEquals("wheat_field", renderer.find("north").orElseThrow().lookId());
        assertEquals("wheat[age=7]", world.at(0, 65, 0));
    }

    @Test
    void aDayThatBringsNoOtherLookLeavesTheFieldUntouched() {
        declareField();
        plant("wheat");
        int sets = world.sets();

        display.seasonChanged();

        assertEquals(sets, world.sets());
    }

    @Test
    void aFieldNobodyIsNearChangesWhenSomeoneComesNear() {
        looks.put("wheat_winter", look("wheat_winter", "coarse_dirt", "dead_bush"));
        declareField();
        plant("wheat");
        near = false;
        seasonalLook = "wheat_winter";

        display.seasonChanged();
        display.redrawWaiting();

        assertEquals("wheat[age=7]", world.at(0, 65, 0));
        assertEquals(1, display.waiting());

        near = true;
        display.redrawWaiting();

        assertEquals("dead_bush", world.at(0, 65, 0));
        assertEquals(0, display.waiting());
    }

    @Test
    void aWaitingFieldWhoseSeasonPassedBeforeAnyoneCameIsLeftAsItIs() {
        looks.put("wheat_winter", look("wheat_winter", "coarse_dirt", "dead_bush"));
        declareField();
        plant("wheat");
        near = false;
        seasonalLook = "wheat_winter";
        display.seasonChanged();
        int sets = world.sets();

        seasonalLook = null;
        near = true;
        display.redrawWaiting();

        assertEquals(sets, world.sets());
        assertEquals(0, display.waiting());
    }

    @Test
    void plantingInASeasonDrawsTheSeasonalLookAtOnce() {
        looks.put("wheat_winter", look("wheat_winter", "coarse_dirt", "dead_bush"));
        declareField();
        seasonalLook = "wheat_winter";

        plant("wheat");

        assertEquals("dead_bush", world.at(0, 65, 0));
        assertEquals("wheat_winter", renderer.find("north").orElseThrow().lookId());
    }

    @Test
    void aPreviewDrawsAResourcesLookWithoutAnythingPlanted() {
        declareField();

        PlantedField preview = display.preview("north", "carrot").orElseThrow();

        assertEquals("carrot_field", preview.lookId());
        assertEquals("carrots[age=7]", world.at(0, 65, 0));
        assertTrue(planted.isEmpty());

        // Another preview replaces it, and clearing leaves the floor as it was.
        display.preview("north", "wheat");
        assertEquals("wheat[age=7]", world.at(0, 65, 0));
        display.clearPreview("north");
        assertEquals(List.of("air", "air", "air", "air"), crops());
        assertEquals("dirt", world.at(0, 64, 0));
    }

    @Test
    void aPreviewIsRefusedWhileSomethingIsPlantedOrWithoutALook() {
        declareField();
        assertEquals("node.field.preview-no-look",
                assertThrows(FieldException.class, () -> display.preview("north", "turnip")).messageKey());
        plant("wheat");

        assertEquals("node.field.preview-planted",
                assertThrows(FieldException.class, () -> display.preview("north", "carrot")).messageKey());
        assertEquals("wheat[age=7]", world.at(0, 65, 0));
        assertEquals("node.field.none",
                assertThrows(FieldException.class, () -> display.preview("south", "carrot")).messageKey());
    }

    @Test
    void clearingAPreviewNeverTouchesAPlantedField() {
        declareField();
        plant("wheat");

        display.clearPreview("north");

        assertEquals("wheat[age=7]", world.at(0, 65, 0));
    }

    @Test
    void plantingSomethingElseReplacesThePreviewAndSyncingTakesAPreviewAway() {
        declareField();
        display.preview("north", "carrot");

        plant("wheat");
        assertEquals("wheat[age=7]", world.at(0, 65, 0));

        takeOut();
        display.preview("north", "carrot");
        display.syncAll();
        assertEquals(List.of("air", "air", "air", "air"), crops());
    }

    @Test
    void refreshingDrawsAPlantedFieldAgainFromTheFilesAsTheyAreNow() {
        declareField();
        plant("wheat");
        // The look file was edited: wheat is now shown half grown.
        looks.put("wheat_field", look("wheat_field", "farmland", "wheat[age=3]"));
        display.syncAll();
        assertEquals("wheat[age=7]", world.at(0, 65, 0));

        assertEquals(1, display.refreshAll());

        assertEquals("wheat[age=3]", world.at(0, 65, 0));
    }
}
