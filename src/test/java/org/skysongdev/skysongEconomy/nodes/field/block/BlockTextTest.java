package org.skysongdev.skysongEconomy.nodes.field.block;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockTextTest {
    @Test
    void aBareNameIsAVanillaBlock() {
        BlockText dirt = BlockText.parse(" Dirt ");

        assertEquals(new BlockText(BlockText.VANILLA, "dirt", Map.of()), dirt);
        assertTrue(dirt.isVanilla());
        assertEquals(dirt, BlockText.parse("minecraft:dirt"));
        assertEquals("dirt", dirt.toString());
    }

    @Test
    void statesAreReadAndWrittenSorted() {
        BlockText trapdoor = BlockText.parse("spruce_trapdoor[open=true, facing=west]");

        assertEquals(Map.of("facing", "west", "open", "true"), trapdoor.states());
        assertEquals("spruce_trapdoor[facing=west,open=true]", trapdoor.toString());
        assertEquals(trapdoor, BlockText.parse(trapdoor.toString()));
    }

    @Test
    void aThreePartNameIsACustomBlock() {
        BlockText log = BlockText.parse("ce:default:palm_log[axis=y]");

        assertEquals(BlockText.CRAFT_ENGINE, log.source());
        assertEquals("default:palm_log", log.id());
        assertFalse(log.isVanilla());
        assertEquals("ce:default:palm_log[axis=y]", log.toString());
    }

    @Test
    void aBlockWithoutStatesCoversEveryState() {
        BlockText farmland = BlockText.parse("farmland");
        BlockText wet = BlockText.parse("farmland[moisture=7]");

        assertTrue(farmland.covers(wet));
        assertTrue(wet.covers(wet));
        assertFalse(wet.covers(BlockText.parse("farmland[moisture=0]")));
        assertFalse(wet.covers(farmland));
        assertFalse(farmland.covers(BlockText.parse("dirt")));
        assertFalse(BlockText.parse("ce:default:dirt").covers(BlockText.parse("dirt")));
        assertEquals(farmland, wet.anyState());
    }

    @Test
    void textThatIsNotABlockIsRefusedWithAReason() {
        assertTrue(error("").contains("required"));
        assertTrue(error("wheat[age=7").contains("without closing"));
        assertTrue(error("wheat[age]").contains("name=value"));
        assertTrue(error("wheat[age=1,age=2]").contains("twice"));
        assertTrue(error("default:palm_log").contains("ce:<namespace>:<id>"));
        assertTrue(error("a:b:c:d").contains("too many colons"));
        assertTrue(error("oak planks").contains("not a block name"));
    }

    private static String error(String text) {
        return assertThrows(IllegalArgumentException.class, () -> BlockText.parse(text)).getMessage();
    }

    @Test
    void aCustomBlockIsWrittenForItsOwnPluginWithoutThePrefix() {
        assertEquals("default:palm_log[axis=y]", BlockText.parse("ce:default:palm_log[axis=y]").inSource());
        assertEquals("default:rich_soil", BlockText.parse("ce:default:rich_soil").inSource());
        assertEquals("wheat[age=7]", BlockText.parse("minecraft:wheat[age=7]").inSource());
    }

    @Test
    void theSameBlockInAnotherStateIsStillTheSameBlock() {
        assertTrue(BlockText.parse("wheat[age=7]").sameBlock(BlockText.parse("wheat[age=2]")));
        assertTrue(BlockText.parse("ce:default:corn[age=3]").sameBlock(BlockText.parse("ce:default:corn")));
        assertFalse(BlockText.parse("wheat").sameBlock(BlockText.parse("carrots")));
        assertFalse(BlockText.parse("ce:default:corn").sameBlock(BlockText.parse("ce:other:corn")));
    }
}
