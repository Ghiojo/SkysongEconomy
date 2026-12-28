package org.skysongdev.skysongEconomy.nodes.field.render;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Every journaled block of every planted field, by where it is. Two questions are asked of it:
 * "what did the plugin do to this block" and, far more often, "is this block a field's". The
 * second is asked for every block update on the server, so it first looks the block's chunk up in
 * a small map and stops there for the many chunks that hold no field.
 */
final class JournalIndex {
    private final Map<Spot, FieldJournal.Entry> spots = new HashMap<>();
    /** How many journaled blocks each chunk holds; chunks with none are not in it. */
    private final Map<Chunk, Integer> chunks = new HashMap<>();

    /** A block position in a named world. */
    private record Spot(String world, int x, int y, int z) {
    }

    /** A chunk, 16 by 16 blocks, in a named world. */
    private record Chunk(String world, int x, int z) {
        static Chunk of(String world, int blockX, int blockZ) {
            return new Chunk(world, blockX >> 4, blockZ >> 4);
        }
    }

    /** Forgets everything. */
    void clear() {
        spots.clear();
        chunks.clear();
    }

    /** Adds every block of the journal. */
    void add(FieldJournal journal) {
        for (FieldJournal.Entry entry : journal.entries()) {
            if (spots.put(new Spot(journal.world(), entry.x(), entry.y(), entry.z()), entry) == null) {
                chunks.merge(Chunk.of(journal.world(), entry.x(), entry.z()), 1, Integer::sum);
            }
        }
    }

    /** Takes every block of the journal out again. */
    void remove(FieldJournal journal) {
        for (FieldJournal.Entry entry : journal.entries()) {
            if (spots.remove(new Spot(journal.world(), entry.x(), entry.y(), entry.z())) != null) {
                chunks.computeIfPresent(Chunk.of(journal.world(), entry.x(), entry.z()),
                        (chunk, count) -> count > 1 ? count - 1 : null);
            }
        }
    }

    /** @return the journal entry of the block there, empty when no planted field changed that block */
    Optional<FieldJournal.Entry> entryAt(String world, int x, int y, int z) {
        return Optional.ofNullable(spots.get(new Spot(world, x, y, z)));
    }

    /** @return whether a planted field changed that block */
    boolean contains(String world, int x, int y, int z) {
        return chunks.containsKey(Chunk.of(world, x, z)) && spots.containsKey(new Spot(world, x, y, z));
    }

    /** @return how many chunks hold at least one journaled block */
    int chunkCount() {
        return chunks.size();
    }
}
