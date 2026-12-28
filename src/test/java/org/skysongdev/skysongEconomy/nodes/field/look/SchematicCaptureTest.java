package org.skysongdev.skysongEconomy.nodes.field.look;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.skysongdev.skysongEconomy.config.YamlFiles;
import org.skysongdev.skysongEconomy.nodes.field.DrawnWorld;
import org.skysongdev.skysongEconomy.nodes.field.FieldSpace;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Capturing a box of the world, writing it as a file and reading the file back. */
class SchematicCaptureTest {
    private static final BlockText AIR = BlockText.parse("air");

    @TempDir
    Path dataFolder;

    private final DrawnWorld world = new DrawnWorld().floor(0, 0, 4, 4, 64, "dirt");
    private final SchematicCapture capture = new SchematicCapture(world, AIR::covers);

    private static SchematicCapture.Box box(int x1, int y1, int z1, int x2, int y2, int z2) {
        return new SchematicCapture.Box(DrawnWorld.WORLD, new FieldSpace.Corner(x1, y1, z1), new FieldSpace.Corner(x2, y2, z2));
    }

    private static PieceShape read(String id, String text) {
        return new SchematicParser(BlockChecker.ANY).parse(id, YamlFiles.parse(id + ".yml", new StringReader(text)));
    }

    @Test
    void everyBlockThatIsNotEmptyIsCapturedAtItsPlaceInTheBox() {
        world.fill(1, 65, 1, 1, 66, 1, "oak_fence[east=false,north=false,south=false,waterlogged=false,west=false]");
        world.fill(3, 65, 2, 3, 65, 2, "hay_block[axis=y]");

        SchematicCapture.Captured captured = capture.capture("post", box(1, 65, 1, 3, 67, 2), PieceShape.Footprint.COLUMNS);

        PieceShape shape = captured.shape().orElseThrow();
        assertEquals(0, captured.leftOut());
        assertEquals(List.of(3, 3, 2), List.of(shape.sizeX(), shape.sizeY(), shape.sizeZ()));
        assertEquals(List.of(
                        new PieceShape.Block(0, 0, 0, BlockText.parse("oak_fence[east=false,north=false,south=false,waterlogged=false,west=false]"), 0),
                        new PieceShape.Block(2, 0, 1, BlockText.parse("hay_block[axis=y]"), 0),
                        new PieceShape.Block(0, 1, 0, BlockText.parse("oak_fence[east=false,north=false,south=false,waterlogged=false,west=false]"), 0)),
                shape.blocks());
        // Only the two columns that hold a block are reserved on the floor.
        assertEquals(2, shape.columns().size());
    }

    @Test
    void furnitureInTheBoxIsCapturedAtItsExactPlaceAndSurvivesTheFile() {
        world.fill(1, 65, 1, 1, 65, 1, "hay_block[axis=y]");
        SchematicCapture withFurniture = new SchematicCapture(world, AIR::covers, box -> List.of(
                new FurnitureFinder.Found(3.5, 65.0, 2.5, 90, "default:salt_lick", "ground"),
                new FurnitureFinder.Found(1.5, 66.0, 1.5, 0, "default:bucket", "ground")));

        PieceShape shape = withFurniture.capture("trough", box(1, 65, 1, 3, 66, 2), PieceShape.Footprint.COLUMNS)
                .shape().orElseThrow();

        assertEquals(List.of(new PieceShape.Furniture(2.5, 0.0, 1.5, 90, "default:salt_lick", "ground"),
                new PieceShape.Furniture(0.5, 1.0, 0.5, 0, "default:bucket", "ground")), shape.furniture());
        assertEquals(shape, read("trough", SchematicWriter.write(shape)));
    }

    @Test
    void aBoxWithOnlyFurnitureIsASchematicToo() {
        SchematicCapture withFurniture = new SchematicCapture(world, AIR::covers, box -> List.of(
                new FurnitureFinder.Found(0.5, 65.0, 0.5, 0, "default:scarecrow", "ground")));

        PieceShape shape = withFurniture.capture("scarecrow", box(0, 65, 0, 0, 67, 0), PieceShape.Footprint.BOX)
                .shape().orElseThrow();

        assertTrue(shape.blocks().isEmpty());
        assertEquals(1, shape.furniture().size());
    }

    @Test
    void aBoxOfEmptySpaceGivesNoShape() {
        assertTrue(capture.capture("nothing", box(0, 65, 0, 2, 66, 2), PieceShape.Footprint.COLUMNS).shape().isEmpty());
    }

    @Test
    void blocksOfAnUnknownSourceAreLeftOutAndCounted() {
        world.fill(0, 65, 0, 0, 65, 0, "hay_block");
        world.set(DrawnWorld.WORLD, 1, 65, 0, new BlockText("otherplugin", "thing", Map.of()));
        world.set(DrawnWorld.WORLD, 2, 65, 0, BlockText.parse("ce:default:feed_box"));

        SchematicCapture.Captured captured = capture.capture("mixed", box(0, 65, 0, 2, 65, 0), PieceShape.Footprint.COLUMNS);

        assertEquals(1, captured.leftOut());
        assertEquals(List.of("hay_block", "ce:default:feed_box"),
                captured.shape().orElseThrow().blocks().stream().map(block -> block.block().toString()).toList());
    }

    @Test
    void aBoxThatIsTooLargeIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> capture.capture("huge", box(0, 0, 0, 40, 40, 40), PieceShape.Footprint.COLUMNS));
    }

    @Test
    void aSavedSchematicReadsBackTheSame() {
        world.fill(1, 65, 1, 1, 66, 1, "spruce_trapdoor[facing=west,half=bottom,open=true,powered=false,waterlogged=false]");
        world.fill(2, 65, 1, 2, 65, 1, "hay_block[axis=x]");
        PieceShape captured = capture.capture("trough", box(1, 65, 1, 3, 66, 1), PieceShape.Footprint.BOX).shape().orElseThrow();

        assertEquals(captured, read("trough", SchematicWriter.write(captured)));
    }

    @Test
    void furnitureAndQuotesSurviveTheFile() {
        PieceShape shape = new PieceShape("lick", 2, 1, 1, PieceShape.Footprint.BOX,
                List.of(new PieceShape.Block(0, 0, 0, BlockText.parse("ce:default:feed_box[facing=north]"), 0)),
                List.of(new PieceShape.Furniture(1.5, 0, 0.5, 90, "default:salt_lick", "ground"),
                        new PieceShape.Furniture(0.25, 0.0625, 0.5, -45.5f, "default:bench", null)));

        String text = SchematicWriter.write(shape);

        assertEquals(shape, read("lick", text));
        assertTrue(text.contains("{at: [1.5, 0, 0.5], yaw: 90, id: \"default:salt_lick\", variant: \"ground\"}"), text);
    }

    @Test
    void aTurnedShapeCantBeWritten() {
        PieceShape turned = PieceShape.ofBlock(BlockText.parse("oak_stairs")).rotated(1);

        assertThrows(IllegalArgumentException.class, () -> SchematicWriter.write(turned));
    }

    @Test
    void theFolderSavesListsAndDeletesByFile() throws Exception {
        SchematicFolder folder = new SchematicFolder(dataFolder);
        PieceShape hay = PieceShape.ofBlock(BlockText.parse("hay_block"));
        PieceShape named = new PieceShape("hay_bale", hay.sizeX(), hay.sizeY(), hay.sizeZ(), hay.footprint(), hay.blocks(),
                hay.furniture());
        assertFalse(folder.exists("hay_bale"));

        folder.save(named);

        assertTrue(folder.exists("hay_bale"));
        List<String> warnings = new ArrayList<>();
        FieldFiles.Loaded loaded = new FieldFiles(dataFolder, BlockChecker.ANY, entity -> true, warnings::add).load();
        assertEquals(named, loaded.schematics().find("hay_bale").orElseThrow());
        assertTrue(warnings.isEmpty(), warnings.toString());

        assertTrue(folder.delete("hay_bale"));
        assertFalse(folder.delete("hay_bale"));
        assertFalse(Files.exists(dataFolder.resolve(SchematicParser.FOLDER).resolve("hay_bale.yml")));
    }

    @Test
    void onlyPlainIdsAreAccepted() {
        SchematicFolder folder = new SchematicFolder(dataFolder);

        assertTrue(SchematicFolder.isValidId("trough_a-2"));
        assertFalse(SchematicFolder.isValidId("../settings"));
        assertFalse(SchematicFolder.isValidId("Trough"));
        assertFalse(SchematicFolder.isValidId(""));
        assertThrows(IllegalArgumentException.class, () -> folder.delete("../settings"));
        assertFalse(folder.exists("../settings"));
    }

    @Test
    void aLookSaysWhichShapesItPlaces() {
        PieceShape trough = new PieceShape("trough", 1, 1, 1, PieceShape.Footprint.COLUMNS,
                List.of(new PieceShape.Block(0, 0, 0, BlockText.parse("cauldron"), 0)), List.of());
        Piece troughs = new Piece(List.of(trough), true, 0, false);
        Piece wheat = new Piece(List.of(PieceShape.ofBlock(BlockText.parse("wheat"))), false, 0, true);
        FieldLook asFeature = new FieldLook("pasture", List.of(),
                List.of(new Feature(troughs, new PieceCount.Fixed(1), Feature.Where.EDGE)), Fill.NONE, List.of());
        FieldLook asFill = new FieldLook("troughs", List.of(), List.of(),
                new Fill(Fill.Order.ROWS, List.of(new Fill.Variant(troughs, 10), new Fill.Variant(wheat, 50))), List.of());

        assertTrue(asFeature.places("trough"));
        assertTrue(asFill.places("trough"));
        assertTrue(asFill.places("wheat"));
        assertFalse(asFeature.places("wheat"));
    }
}
