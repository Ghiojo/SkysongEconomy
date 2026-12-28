package org.skysongdev.skysongEconomy.nodes.field.look;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.YamlFiles;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.io.StringReader;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchematicParserTest {
    private static final String TROUGH = """
            size: {x: 3, y: 1, z: 1}
            blocks:
              - {at: [0, 0, 0], block: "spruce_trapdoor[facing=west,open=true]"}
              - {at: [1, 0, 0], block: "water_cauldron[level=3]"}
              - {at: [2, 0, 0], block: "ce:default:feed_box"}
            furniture:
              - {at: [1.5, 1.0, 0.5], yaw: 90, id: "Default:Salt_Lick", variant: ground}
            """;

    private static PieceShape parse(String text, BlockChecker checker) {
        return new SchematicParser(checker).parse("trough", YamlFiles.parse("nodes/fields/schematics/trough.yml",
                new StringReader(text)));
    }

    private static String error(String text) {
        return assertThrows(ConfigException.class, () -> parse(text, BlockChecker.ANY)).getMessage();
    }

    @Test
    void readsBlocksAndFurniture() {
        PieceShape trough = parse(TROUGH, BlockChecker.ANY);

        assertEquals("trough", trough.id());
        assertEquals(3, trough.sizeX());
        assertEquals(PieceShape.Footprint.COLUMNS, trough.footprint());
        assertEquals(new PieceShape.Block(2, 0, 0, BlockText.parse("ce:default:feed_box"), 0), trough.blocks().get(2));
        assertEquals(List.of(new PieceShape.Furniture(1.5, 1.0, 0.5, 90f, "default:salt_lick", "ground")),
                trough.furniture());
        assertTrue(trough.hasCustomBlocks());
        assertEquals(3, trough.area());
    }

    @Test
    void aBoxFootprintCanBeAsked() {
        assertEquals(PieceShape.Footprint.BOX,
                parse("size: {x: 2, y: 1, z: 2}\nfootprint: box\nblocks: [{at: [0, 0, 0], block: hay_block}]",
                        BlockChecker.ANY).footprint());
    }

    @Test
    void aBlockTheServerLacksIsRefusedWithTheCheckersReason() {
        BlockChecker checker = block -> block.id().equals("default:feed_box") ? Optional.of("CraftEngine has no such block")
                : Optional.empty();

        String message = assertThrows(ConfigException.class, () -> parse(TROUGH, checker)).getMessage();

        assertTrue(message.contains("blocks[2]"), message);
        assertTrue(message.contains("CraftEngine has no such block"), message);
    }

    @Test
    void mistakesNameTheKeyAtFault() {
        assertTrue(error("blocks: [{at: [0, 0, 0], block: dirt}]").contains("size is required"));
        assertTrue(error("size: {x: 1, y: 1, z: 1}\nblocks: [{at: [0, 0], block: dirt}]").contains("blocks[0].at"));
        assertTrue(error("size: {x: 1, y: 1, z: 1}\nblocks: [{at: [0.5, 0, 0], block: dirt}]").contains("whole numbers"));
        assertTrue(error("size: {x: 1, y: 1, z: 1}\nblocks: [{at: [3, 0, 0], block: dirt}]").contains("outside the size"));
        assertTrue(error("size: {x: 1, y: 1, z: 1}\nblocks: [{at: [0, 0, 0], block: 'wheat[age'}]").contains("without closing"));
        assertTrue(error("size: {x: 1, y: 1, z: 1}").contains("no block and no furniture"));
        assertTrue(error("size: {x: 1, y: 1, z: 1}\nfootprint: round\nblocks: [{at: [0, 0, 0], block: dirt}]")
                .contains("columns or box"));
    }
}
