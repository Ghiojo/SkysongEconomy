package org.skysongdev.skysongEconomy.nodes.field.server;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockTextsTest {
    @Test
    void theServersSpellingReadsAsTheSameBlockAFileNames() {
        assertEquals(BlockText.parse("wheat[age=7]"), BlockTexts.of("minecraft:wheat[age=7]"));
        assertEquals(BlockText.parse("dirt"), BlockTexts.of("minecraft:dirt"));
        assertEquals(BlockText.parse("oak_fence[east=true,north=false,south=false,waterlogged=false,west=true]"),
                BlockTexts.of("minecraft:oak_fence[east=true,north=false,south=false,waterlogged=false,west=true]"));
    }

    @Test
    void aFileTextWithoutStatesCoversTheBlockInTheWorld() {
        assertTrue(BlockText.parse("farmland").covers(BlockTexts.of("minecraft:farmland[moisture=3]")));
        assertFalse(BlockText.parse("farmland[moisture=7]").covers(BlockTexts.of("minecraft:farmland[moisture=3]")));
    }

    @Test
    void anotherPluginsBlockMatchesNoVanillaText() {
        BlockText custom = BlockTexts.of("craftengine:custom_12[waterlogged=false]");

        assertEquals(new BlockText("craftengine", "custom_12", Map.of("waterlogged", "false")), custom);
        assertFalse(custom.isVanilla());
        assertFalse(BlockText.parse("air").covers(custom));
    }
}
