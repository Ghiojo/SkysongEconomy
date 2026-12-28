package org.skysongdev.skysongEconomy.nodes.field.render;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JournalIndexTest {
    private final JournalIndex index = new JournalIndex();

    private static FieldJournal.Entry entry(int x, int y, int z) {
        return new FieldJournal.Entry(x, y, z, BlockText.parse("air"), BlockText.parse("wheat"), 1);
    }

    private static FieldJournal journal(String world, FieldJournal.Entry... entries) {
        return new FieldJournal(world, List.of(entries));
    }

    @Test
    void aJournaledBlockIsFoundAtItsExactPlaceAndWorld() {
        FieldJournal.Entry wheat = entry(5, 65, -3);
        index.add(journal("world", wheat));

        assertTrue(index.contains("world", 5, 65, -3));
        assertEquals(Optional.of(wheat), index.entryAt("world", 5, 65, -3));
        assertFalse(index.contains("world", 5, 66, -3));
        assertFalse(index.contains("world", 6, 65, -3));
        assertFalse(index.contains("world_nether", 5, 65, -3));
        assertEquals(Optional.empty(), index.entryAt("world", 5, 64, -3));
    }

    @Test
    void chunksAreCountedAcrossNegativeCoordinates() {
        // x -1 and x 0 are in different chunks; x -16 and x -1 share one.
        index.add(journal("world", entry(-1, 65, 0), entry(0, 65, 0), entry(-16, 65, 15)));

        assertEquals(2, index.chunkCount());
        assertTrue(index.contains("world", -16, 65, 15));
        assertFalse(index.contains("world", -17, 65, 15));
    }

    @Test
    void removingAJournalFreesItsChunksOnlyWhenTheyAreEmpty() {
        FieldJournal north = journal("world", entry(1, 65, 1), entry(2, 65, 1));
        FieldJournal south = journal("world", entry(3, 65, 1), entry(40, 65, 1));
        index.add(north);
        index.add(south);
        assertEquals(2, index.chunkCount());

        index.remove(south);

        assertEquals(1, index.chunkCount());
        assertTrue(index.contains("world", 1, 65, 1));
        assertFalse(index.contains("world", 3, 65, 1));
        assertFalse(index.contains("world", 40, 65, 1));

        index.remove(north);
        assertEquals(0, index.chunkCount());
        assertFalse(index.contains("world", 1, 65, 1));
    }

    @Test
    void removingTwiceOrAddingTwiceKeepsTheCountsRight() {
        FieldJournal north = journal("world", entry(1, 65, 1));
        index.add(north);
        index.add(north);
        index.remove(north);

        assertEquals(0, index.chunkCount());
        index.remove(north);
        assertEquals(0, index.chunkCount());
    }

    @Test
    void clearingForgetsEverything() {
        index.add(journal("world", entry(1, 65, 1)));

        index.clear();

        assertFalse(index.contains("world", 1, 65, 1));
        assertEquals(0, index.chunkCount());
    }
}
