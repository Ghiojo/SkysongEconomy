package org.skysongdev.skysongEconomy.nodes.field.look;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.FileRegistry;
import org.skysongdev.skysongEconomy.config.YamlFiles;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.io.StringReader;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldLookParserTest {
    private static final PieceShape SHELTER = shape("shelter", 3, 3, "oak_planks");
    private static final PieceShape TROUGH_A = shape("trough_a", 3, 1, "water_cauldron");
    private static final PieceShape TROUGH_B = shape("trough_b", 3, 1, "ce:default:feed_box");
    private static final PieceShape HAYSTACK = shape("haystack", 2, 2, "hay_block");

    private final FieldLookParser parser = new FieldLookParser(
            new FileRegistry<>(List.of(SHELTER, TROUGH_A, TROUGH_B, HAYSTACK)), BlockChecker.ANY,
            Set.of("sheep", "cow")::contains);

    private static PieceShape shape(String id, int sizeX, int sizeZ, String block) {
        return new PieceShape(id, sizeX, 1, sizeZ, PieceShape.Footprint.BOX,
                List.of(new PieceShape.Block(0, 0, 0, BlockText.parse(block), 0)), List.of());
    }

    private FieldLook parse(String text) {
        return parser.parse("pen", YamlFiles.parse("nodes/fields/looks/pen.yml", new StringReader(text)));
    }

    private String error(String text) {
        return assertThrows(ConfigException.class, () -> parse(text)).getMessage();
    }

    @Test
    void readsTheSheepPenOfTheDesign() {
        FieldLook pen = parse("""
                ground:
                  - {block: grass_block, weight: 7}
                  - {block: coarse_dirt, weight: 3}
                features:
                  - schematic: shelter
                    count: 1
                    where: corner
                  - schematic: [trough_a, Trough_B]
                    count: {per-animals: 4, max: 3}
                    where: edge
                fill:
                  order: scattered
                  pieces:
                    - {block: short_grass, density: 30, walkable: true}
                    - {schematic: haystack, density: 6, gap: 1}
                    - {furniture: "default:bucket", density: 2, size: {x: 1, y: 1, z: 1}, variant: ground}
                animals:
                  - entity: Sheep
                    count: {per-cells: 12, min: 2, max: 16}
                    movement: wander
                    baby-chance: 20
                """);

        assertEquals(List.of(new GroundBlock(BlockText.parse("grass_block"), 7),
                new GroundBlock(BlockText.parse("coarse_dirt"), 3)), pen.ground());

        Feature shelter = pen.features().get(0);
        assertEquals(List.of(SHELTER), shelter.piece().shapes());
        assertEquals(new PieceCount.Fixed(1), shelter.count());
        assertEquals(Feature.Where.CORNER, shelter.where());
        assertTrue(shelter.piece().rotate());

        Feature troughs = pen.features().get(1);
        assertEquals(List.of(TROUGH_A, TROUGH_B), troughs.piece().shapes());
        assertEquals(new PieceCount.PerAnimals(4, 3), troughs.count());
        assertEquals(Feature.Where.EDGE, troughs.where());
        // One of its shapes holds a custom block, which can't be turned with the piece.
        assertFalse(troughs.piece().rotate());

        assertEquals(Fill.Order.SCATTERED, pen.fill().order());
        assertEquals(38.0, pen.fill().totalDensity());
        Fill.Variant grass = pen.fill().variants().get(0);
        assertEquals(30.0, grass.density());
        assertTrue(grass.piece().walkable());
        assertEquals(1, pen.fill().variants().get(1).piece().gap());
        PieceShape bucket = pen.fill().variants().get(2).piece().shapes().get(0);
        assertEquals(new PieceShape.Furniture(0.5, 0, 0.5, 0, "default:bucket", "ground"), bucket.furniture().get(0));

        assertEquals(List.of(new AnimalSpec("sheep", 12, 2, 16, AnimalSpec.Movement.WANDER, 20, false)), pen.animals());
        assertFalse(pen.isEmpty());
    }

    @Test
    void everythingIsOptional() {
        FieldLook look = parse("ground: [{block: farmland}]");

        assertEquals(1, look.ground().get(0).weight());
        assertEquals(Fill.NONE, look.fill());
        assertTrue(look.features().isEmpty());
        assertTrue(parse("{}").isEmpty());
    }

    @Test
    void featureDefaultsAreOneCopyAnywhere() {
        Feature feature = parse("features: [{block: 'ce:default:scarecrow', rotate: true}]").features().get(0);

        assertEquals(new PieceCount.Fixed(1), feature.count());
        assertEquals(Feature.Where.ANYWHERE, feature.where());
        // Asked for by name, so it turns even with a custom block.
        assertTrue(feature.piece().rotate());
        assertEquals(new PieceCount.PerCells(50, 0, Integer.MAX_VALUE),
                parse("features: [{block: dirt, count: {per-cells: 50}}]").features().get(0).count());
    }

    @Test
    void mistakesNameTheKeyAtFault() {
        assertTrue(error("features: [{schematic: barn}]").contains("'barn' is not a schematic"));
        assertTrue(error("features: [{count: 1}]").contains("exactly one of schematic, block or furniture"));
        assertTrue(error("features: [{block: dirt, schematic: shelter}]").contains("exactly one of"));
        assertTrue(error("features: [{block: dirt, where: middle}]").contains("edge, corner, center or anywhere"));
        assertTrue(error("features: [{block: dirt, count: 0}]").contains("features[0].count"));
        assertTrue(error("features: [{block: dirt, count: {per-animals: 4, per-cells: 9}}]").contains("features[0].count"));
        assertTrue(error("fill: {pieces: [{block: wheat}]}").contains("density is required"));
        assertTrue(error("fill: {pieces: [{block: wheat, density: 120}]}").contains("at most 100"));
        assertTrue(error("fill: {pieces: [{block: wheat, density: 70}, {block: beetroots, density: 40}]}")
                .contains("more than 100"));
        assertTrue(error("fill: {order: spiral}").contains("rows or scattered"));
        assertTrue(error("animals: [{entity: dragon, count: {per-cells: 5}}]").contains("'dragon' is not an entity"));
        assertTrue(error("animals: [{entity: sheep}]").contains("count is required"));
        assertTrue(error("animals: [{entity: sheep, count: {per-cells: 5}, movement: fly}]").contains("wander or still"));
        assertTrue(error("animals: [{entity: sheep, count: {per-cells: 5}, baby-chance: 150}]").contains("0 to 100"));
        assertTrue(error("ground: [{block: 'dirt[', weight: 1}]").contains("ground[0].block"));
        assertTrue(error("ground: [{block: dirt, weight: 0}]").contains("1 or more"));
    }
}
