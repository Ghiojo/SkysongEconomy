package org.skysongdev.skysongEconomy.nodes.field.render;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldJournalTest {
    private static FieldJournal.Entry entry(int x, int y, int z, String before, String after, int piece) {
        return new FieldJournal.Entry(x, y, z, BlockText.parse(before), BlockText.parse(after), piece);
    }

    @Test
    void aJournalReadsBackExactlyAsWritten() {
        FieldJournal journal = new FieldJournal("world_the_end", List.of(
                entry(-120, 64, 3000, "farmland[moisture=7]", "coarse_dirt", 0),
                entry(-120, 65, 3000, "air", "wheat[age=7]", 1),
                entry(-119, 65, 3000, "air", "ce:default:palm_log[axis=y]", 2),
                entry(-119, -60, 3001, "short_grass", "oak_fence[east=true,north=false,south=false,waterlogged=false,west=true]", 2)));

        assertEquals(journal, FieldJournal.fromBytes(journal.toBytes()));
    }

    @Test
    void anEmptyJournalReadsBackToo() {
        FieldJournal journal = new FieldJournal("world", List.of());

        assertEquals(journal, FieldJournal.fromBytes(journal.toBytes()));
        assertEquals(0, journal.size());
    }

    @Test
    void aLargeWheatFieldStaysSmall() {
        // 2,500 cells: the ground swapped and one wheat on each, 5,000 entries.
        List<FieldJournal.Entry> entries = new ArrayList<>();
        for (int x = 0; x < 50; x++) {
            for (int z = 0; z < 50; z++) {
                entries.add(entry(x, 64, z, "dirt", "farmland[moisture=7]", 0));
            }
        }
        int piece = 1;
        for (int x = 0; x < 50; x++) {
            for (int z = 0; z < 50; z++) {
                entries.add(entry(x, 65, z, "air", "wheat[age=7]", piece++));
            }
        }
        FieldJournal journal = new FieldJournal("world", entries);

        byte[] bytes = journal.toBytes();

        assertEquals(5_000, journal.size());
        assertTrue(bytes.length < 32 * 1024, "5,000 entries took " + bytes.length + " bytes");
        assertEquals(journal, FieldJournal.fromBytes(bytes));
    }

    @Test
    void aValueThatIsNoJournalIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> FieldJournal.fromBytes(new byte[] {1, 2, 3}));

        byte[] whole = new FieldJournal("world", List.of(entry(1, 2, 3, "air", "wheat", 1))).toBytes();
        assertThrows(IllegalArgumentException.class, () -> FieldJournal.fromBytes(Arrays.copyOf(whole, whole.length / 2)));
    }
}
