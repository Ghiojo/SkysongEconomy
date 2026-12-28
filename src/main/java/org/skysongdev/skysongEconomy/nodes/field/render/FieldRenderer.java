package org.skysongdev.skysongEconomy.nodes.field.render;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.FieldWorld;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.plan.FieldPlan;
import org.skysongdev.skysongEconomy.nodes.field.plan.Placement;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Draws planned fields into the world and takes them out again. A field goes through four states:
 * <pre>
 * empty -> POPULATING -> PLANTED -> CLEARING -> empty
 * </pre>
 * The journal is saved before the first block changes, and each later state is saved as it is
 * reached, so {@link #recover} can finish whatever a restart or crash interrupted.
 * <p>
 * Three rules keep the world safe:
 * <ul>
 * <li>a piece is only placed where every one of its blocks goes into empty space; otherwise the
 *     whole piece is left out, never cut short;</li>
 * <li>a ground block that already is what the look asks for is left alone and not written down;</li>
 * <li>clearing only puts a block back where the world still holds what the plugin placed. A block
 *     someone changed since is theirs and stays.</li>
 * </ul>
 * Run it on the server thread.
 */
public final class FieldRenderer {
    private final FieldCanvas canvas;
    private final Predicate<BlockText> isEmpty;
    private final PlantedFieldRepository repository;
    private final Map<String, PlantedField> planted = new TreeMap<>();
    /** Every journaled block of every planted field, by where it is, for {@link #entryAt}. */
    private final Map<Spot, FieldJournal.Entry> spots = new HashMap<>();

    /** A block position in a named world. */
    private record Spot(String world, int x, int y, int z) {
    }

    /**
     * @param canvas  the world to draw in
     * @param isEmpty whether a block in the world counts as empty space, which pieces may go into
     */
    public FieldRenderer(FieldCanvas canvas, Predicate<BlockText> isEmpty, PlantedFieldRepository repository) {
        this.canvas = canvas;
        this.isEmpty = isEmpty;
        this.repository = repository;
    }

    /**
     * What one populate or clear did.
     *
     * @param changed   blocks placed, or put back
     * @param leftAlone blocks not touched because the world no longer held what was expected there
     * @param skipped   pieces of the plan left out because their space was no longer empty
     */
    public record Result(int changed, int leftAlone, int skipped) {
        /** Nothing was done. */
        public static final Result NOTHING = new Result(0, 0, 0);
    }

    /**
     * Loads every saved planted field, replacing what is in memory.
     *
     * @return how many there are
     */
    public int loadAll() {
        planted.clear();
        spots.clear();
        for (PlantedField field : repository.loadAll()) {
            remember(field);
        }
        return planted.size();
    }

    private void remember(PlantedField field) {
        planted.put(field.nodeId(), field);
        FieldJournal journal = field.journal();
        for (FieldJournal.Entry entry : journal.entries()) {
            spots.put(new Spot(journal.world(), entry.x(), entry.y(), entry.z()), entry);
        }
    }

    private void forget(PlantedField field) {
        planted.remove(field.nodeId());
        FieldJournal journal = field.journal();
        for (FieldJournal.Entry entry : journal.entries()) {
            spots.remove(new Spot(journal.world(), entry.x(), entry.y(), entry.z()));
        }
    }

    /**
     * @param world the world's name
     * @return the journal entry of the block there, empty when no planted field changed that block
     */
    public Optional<FieldJournal.Entry> entryAt(String world, int x, int y, int z) {
        return Optional.ofNullable(spots.get(new Spot(world, x, y, z)));
    }

    /**
     * The world with every planted field thought away: where a block the plugin placed still
     * stands, the block that was there before is read. Fields are scanned through this, so a
     * field has the same cells whether or not something is drawn in it.
     */
    public FieldWorld underneath() {
        return (world, x, y, z) -> {
            BlockText now = canvas.blockAt(world, x, y, z);
            FieldJournal.Entry entry = spots.get(new Spot(world, x, y, z));
            return entry != null && now.equals(entry.after()) ? entry.before() : now;
        };
    }

    /** @return what is drawn in that node's field, empty when nothing is */
    public Optional<PlantedField> find(String nodeId) {
        return Optional.ofNullable(planted.get(nodeId));
    }

    /** @return every planted field, sorted by node id */
    public Collection<PlantedField> all() {
        return List.copyOf(planted.values());
    }

    /**
     * Draws a plan into the node's field. The journal is written and saved first; if saving fails
     * the exception leaves here and no block has changed.
     *
     * @param world the name of the world the field is in
     * @param seed  the seed the plan was made with, kept so the same field can be drawn again
     * @throws IllegalStateException when the node's field already has something drawn; clear it first
     */
    public Result populate(String nodeId, String resourceId, String lookId, long seed, String world, FieldPlan plan) {
        if (planted.containsKey(nodeId)) {
            throw new IllegalStateException("The field of node " + nodeId + " is already planted");
        }
        List<FieldJournal.Entry> entries = new ArrayList<>();
        for (Map.Entry<FieldCell, BlockText> ground : plan.ground().entrySet()) {
            FieldCell cell = ground.getKey();
            BlockText before = canvas.blockAt(world, cell.x(), cell.y(), cell.z());
            if (!ground.getValue().covers(before)) {
                entries.add(new FieldJournal.Entry(cell.x(), cell.y(), cell.z(), before,
                        canvas.exact(ground.getValue(), 0), 0));
            }
        }
        int piece = 0;
        int skipped = 0;
        for (Placement placement : plan.placements()) {
            Optional<List<FieldJournal.Entry>> blocks = entriesOf(world, placement, piece + 1);
            if (blocks.isPresent()) {
                entries.addAll(blocks.get());
                piece++;
            } else {
                skipped++;
            }
        }
        PlantedField field = new PlantedField(nodeId, resourceId, lookId, seed, PlantedField.State.POPULATING,
                new FieldJournal(world, entries));
        repository.save(field);
        remember(field);
        Result placed = place(field.journal());
        reached(field, PlantedField.State.PLANTED);
        return new Result(placed.changed(), placed.leftAlone(), skipped);
    }

    /** @return the piece's blocks as journal entries; empty when one of them would not go into empty space */
    private Optional<List<FieldJournal.Entry>> entriesOf(String world, Placement placement, int piece) {
        List<FieldJournal.Entry> entries = new ArrayList<>();
        for (Placement.PlacedBlock block : placement.blocks()) {
            BlockText before = canvas.blockAt(world, block.x(), block.y(), block.z());
            if (!isEmpty.test(before)) {
                return Optional.empty();
            }
            entries.add(new FieldJournal.Entry(block.x(), block.y(), block.z(), before,
                    canvas.exact(block.block(), block.turns()), piece));
        }
        return Optional.of(entries);
    }

    /**
     * Takes out what is drawn in the node's field and forgets it.
     *
     * @return what was done; {@link Result#NOTHING} when nothing was drawn
     */
    public Result clear(String nodeId) {
        PlantedField field = planted.get(nodeId);
        if (field == null) {
            return Result.NOTHING;
        }
        if (field.state() != PlantedField.State.CLEARING) {
            field = reached(field, PlantedField.State.CLEARING);
        }
        Result result = putBack(field.journal());
        forget(field);
        repository.delete(nodeId);
        return result;
    }

    /**
     * Finishes what a restart or crash interrupted: a field caught while populating gets the rest
     * of its blocks, one caught while clearing is cleared. Call it once after {@link #loadAll}.
     *
     * @return the ids of the nodes whose fields were finished
     */
    public List<String> recover() {
        List<String> finished = new ArrayList<>();
        for (PlantedField field : List.copyOf(planted.values())) {
            switch (field.state()) {
                case POPULATING -> {
                    place(field.journal());
                    reached(field, PlantedField.State.PLANTED);
                    finished.add(field.nodeId());
                }
                case CLEARING -> {
                    clear(field.nodeId());
                    finished.add(field.nodeId());
                }
                case PLANTED -> {
                }
            }
        }
        return finished;
    }

    private PlantedField reached(PlantedField field, PlantedField.State state) {
        PlantedField next = field.in(state);
        planted.put(next.nodeId(), next);
        repository.saveState(next.nodeId(), state);
        return next;
    }

    /**
     * Places the journal's blocks, in order. A block already placed is skipped, so this also
     * finishes a populate that was interrupted. A spot that holds neither what was there before
     * nor the plugin's block was changed by someone else and is left alone.
     */
    private Result place(FieldJournal journal) {
        int changed = 0;
        int leftAlone = 0;
        for (FieldJournal.Entry entry : journal.entries()) {
            BlockText now = canvas.blockAt(journal.world(), entry.x(), entry.y(), entry.z());
            if (now.equals(entry.before())) {
                canvas.set(journal.world(), entry.x(), entry.y(), entry.z(), entry.after());
                changed++;
            } else if (!now.equals(entry.after())) {
                leftAlone++;
            }
        }
        return new Result(changed, leftAlone, 0);
    }

    /**
     * Puts the journal's blocks back, last placed first, so a block that rests on another goes
     * before the one below it.
     */
    private Result putBack(FieldJournal journal) {
        int changed = 0;
        int leftAlone = 0;
        List<FieldJournal.Entry> entries = journal.entries();
        for (int i = entries.size() - 1; i >= 0; i--) {
            FieldJournal.Entry entry = entries.get(i);
            BlockText now = canvas.blockAt(journal.world(), entry.x(), entry.y(), entry.z());
            if (now.equals(entry.after())) {
                canvas.set(journal.world(), entry.x(), entry.y(), entry.z(), entry.before());
                changed++;
            } else if (!now.equals(entry.before())) {
                leftAlone++;
            }
        }
        return new Result(changed, leftAlone, 0);
    }
}
