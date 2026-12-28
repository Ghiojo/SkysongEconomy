package org.skysongdev.skysongEconomy.data.database;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SqlFieldRepositoryTest {
    @Test
    void baseBlocksAreKeptOnePerLineAndReadBackTheSame() {
        List<BlockText> blocks = List.of(BlockText.parse("farmland[moisture=7]"), BlockText.parse("dirt"),
                BlockText.parse("ce:default:rich_soil[tilled=true,wet=true]"));

        String column = SqlFieldRepository.writeBlocks(blocks);

        assertEquals("farmland[moisture=7]\ndirt\nce:default:rich_soil[tilled=true,wet=true]", column);
        assertEquals(blocks, SqlFieldRepository.readBlocks(column));
    }

    @Test
    void aLineThatIsNoBlockIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> SqlFieldRepository.readBlocks("dirt\nnot a block"));
    }
}
