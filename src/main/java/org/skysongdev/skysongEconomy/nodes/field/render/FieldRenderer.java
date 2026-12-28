package org.skysongdev.skysongEconomy.nodes.field.render;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.FieldWorld;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.look.AnimalSpec;
import org.skysongdev.skysongEconomy.nodes.field.plan.FieldPlan;
import org.skysongdev.skysongEconomy.nodes.field.plan.Placement;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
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
 * Populating and clearing take a {@link Pace}. An instant pace does everything within the call.
 * Any other pace splits the work into steps (see {@link WaveSchedule}) and {@link #tick} does one
 * step of every field at work each server tick.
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
    private final FieldEffects effects;
    private final Map<String, PlantedField> planted = new TreeMap<>();
    private final JournalIndex index = new JournalIndex();
    /** The fields that are filling or emptying step by step, by node id, oldest first. */
    private final Map<String, Work> working = new LinkedHashMap<>();
    private final List<Listener> listeners = new ArrayList<>();

    /**
     * @param canvas  the world to draw in
     * @param isEmpty whether a block in the world counts as empty space, which pieces may go into
     * @param effects the sounds and particles of pieces appearing and going
     */
    public FieldRenderer(FieldCanvas canvas, Predicate<BlockText> isEmpty, PlantedFieldRepository repository,
                         FieldEffects effects) {
        this.canvas = canvas;
        this.isEmpty = isEmpty;
        this.repository = repository;
        this.effects = effects;
    }

    /** A renderer without sounds or particles. */
    public FieldRenderer(FieldCanvas canvas, Predicate<BlockText> isEmpty, PlantedFieldRepository repository) {
        this(canvas, isEmpty, repository, FieldEffects.NONE);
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

    /** Told when a field has finished filling or emptying, at once or after its last step. */
    public interface Listener {
        /** The last block of a field was placed. */
        default void populated(PlantedField field, Result result) {
        }

        /** A field started to empty, at once or step by step; its blocks are still there. */
        default void clearing(PlantedField field) {
        }

        /** The last block of a field was put back, and the field forgotten. */
        default void cleared(PlantedField field, Result result) {
        }
    }

    /** A field filling or emptying step by step. */
    private static final class Work {
        private final PlantedField field;
        private final boolean filling;
        private final Deque<WaveSchedule.Step> steps;
        private final int skipped;
        private int changed;
        private int leftAlone;

        Work(PlantedField field, boolean filling, List<WaveSchedule.Step> steps, int skipped) {
            this.field = field;
            this.filling = filling;
            this.steps = new ArrayDeque<>(steps);
            this.skipped = skipped;
        }

        Result result() {
            return new Result(changed, leftAlone, skipped);
        }
    }

    public void addListener(Listener listener) {
        listeners.add(listener);
    }

    /**
     * Loads every saved planted field, replacing what is in memory.
     *
     * @return how many there are
     */
    public int loadAll() {
        planted.clear();
        index.clear();
        working.clear();
        for (PlantedField field : repository.loadAll()) {
            remember(field);
        }
        return planted.size();
    }

    private void remember(PlantedField field) {
        planted.put(field.nodeId(), field);
        index.add(field.journal());
    }

    private void forget(PlantedField field) {
        planted.remove(field.nodeId());
        index.remove(field.journal());
    }

    /**
     * @param world the world's name
     * @return the journal entry of the block there, empty when no planted field changed that block
     */
    public Optional<FieldJournal.Entry> entryAt(String world, int x, int y, int z) {
        return index.entryAt(world, x, y, z);
    }

    /**
     * Whether a planted field changed that block, from the moment its journal is saved until the
     * field is cleared. Cheap enough to ask for every block update on the server.
     *
     * @param world the world's name
     */
    public boolean isFieldBlock(String world, int x, int y, int z) {
        return index.contains(world, x, y, z);
    }

    /**
     * The world with every planted field thought away: where a block the plugin placed still
     * stands, the block that was there before is read. Fields are scanned through this, so a
     * field has the same cells whether or not something is drawn in it.
     */
    public FieldWorld underneath() {
        return (world, x, y, z) -> {
            BlockText now = canvas.blockAt(world, x, y, z);
            return index.entryAt(world, x, y, z).filter(entry -> now.sameBlock(entry.after()))
                    .map(FieldJournal.Entry::before).orElse(now);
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

    /** @return whether that node's field is filling or emptying step by step right now */
    public boolean isWorking(String nodeId) {
        return working.containsKey(nodeId);
    }

    /** Draws a plan into the node's field at once. See {@link #populate(String, String, String, long, String, FieldPlan, Pace)}. */
    public Result populate(String nodeId, String resourceId, String lookId, long seed, String world, FieldPlan plan) {
        return populate(nodeId, resourceId, lookId, seed, world, plan, Pace.INSTANT);
    }

    /**
     * Draws a plan into the node's field. The journal is written and saved first; if saving fails
     * the exception leaves here and no block has changed.
     *
     * @param world the name of the world the field is in
     * @param seed  the seed the plan was made with, kept so the same field can be drawn again
     * @param pace  at once, or step by step with {@link #tick}
     * @return what was done within this call: everything for an instant pace, otherwise only how
     *         many pieces were left out; listeners get the full result when the last block is placed
     * @throws IllegalStateException when the node's field already has something drawn; clear it first
     */
    public Result populate(String nodeId, String resourceId, String lookId, long seed, String world, FieldPlan plan,
                           Pace pace) {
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
        List<FieldJournal.Furniture> furniture = new ArrayList<>();
        for (Placement placement : plan.placements()) {
            Optional<List<FieldJournal.Entry>> blocks = entriesOf(world, placement, piece + 1);
            if (blocks.isPresent()) {
                entries.addAll(blocks.get());
                placement.furniture().forEach(item -> furniture.add(new FieldJournal.Furniture(item.x(), item.y(),
                        item.z(), item.yaw(), item.id(), item.variant())));
                piece++;
            } else {
                skipped++;
            }
        }
        List<FieldJournal.Animal> animals = plan.animals().stream().map(seat -> new FieldJournal.Animal(seat.cell(),
                seat.spec().entity(), seat.baby(), seat.spec().silent(),
                seat.spec().movement() == AnimalSpec.Movement.STILL)).toList();
        PlantedField field = new PlantedField(nodeId, resourceId, lookId, seed, PlantedField.State.POPULATING,
                new FieldJournal(world, entries, animals, plan.range(), furniture));
        repository.save(field);
        remember(field);
        return start(new Work(field, true, WaveSchedule.steps(field.journal(), pace, true), skipped), pace);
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
        // A furniture needs the block it stands in to be empty too.
        for (Placement.PlacedFurniture item : placement.furniture()) {
            if (!isEmpty.test(canvas.blockAt(world, (int) Math.floor(item.x()), (int) Math.floor(item.y()),
                    (int) Math.floor(item.z())))) {
                return Optional.empty();
            }
        }
        return Optional.of(entries);
    }

    /** Takes out what is drawn in the node's field at once. See {@link #clear(String, Pace)}. */
    public Result clear(String nodeId) {
        return clear(nodeId, Pace.INSTANT);
    }

    /**
     * Takes out what is drawn in the node's field and forgets it. A field that is still filling
     * stops filling and empties from where it is.
     *
     * @param pace at once, or step by step with {@link #tick}
     * @return what was done within this call: everything for an instant pace, otherwise
     *         {@link Result#NOTHING}; listeners get the full result when the last block is back
     */
    public Result clear(String nodeId, Pace pace) {
        PlantedField field = planted.get(nodeId);
        if (field == null) {
            return Result.NOTHING;
        }
        working.remove(nodeId);
        if (field.state() != PlantedField.State.CLEARING) {
            field = reached(field, PlantedField.State.CLEARING);
        }
        PlantedField clearing = field;
        listeners.forEach(listener -> listener.clearing(clearing));
        return start(new Work(field, false, WaveSchedule.steps(field.journal(), pace, false), 0), pace);
    }

    /** Does the work now for an instant pace, and otherwise leaves it to {@link #tick}. */
    private Result start(Work work, Pace pace) {
        if (pace.isInstant()) {
            return finish(work);
        }
        working.put(work.field.nodeId(), work);
        return work.result();
    }

    /**
     * Does one step of every field that is filling or emptying. Call it once every server tick.
     * If a step fails, that field's work stops and the exception leaves here; its state stays
     * saved, so the next start finishes it.
     */
    public void tick() {
        for (Work work : List.copyOf(working.values())) {
            try {
                step(work);
            } catch (RuntimeException e) {
                working.remove(work.field.nodeId());
                throw e;
            }
            if (work.steps.isEmpty()) {
                working.remove(work.field.nodeId());
                complete(work);
            }
        }
    }

    /** Does the rest of that node's field's work at once; nothing when it has none. */
    public void finish(String nodeId) {
        Work work = working.remove(nodeId);
        if (work != null) {
            finish(work);
        }
    }

    /** Does the rest of every field's work at once, for example before the server stops. */
    public void finishAll() {
        List.copyOf(working.keySet()).forEach(this::finish);
    }

    private Result finish(Work work) {
        while (!work.steps.isEmpty()) {
            step(work);
        }
        complete(work);
        return work.result();
    }

    private void step(Work work) {
        WaveSchedule.Step step = work.steps.peek();
        if (step == null) {
            return;
        }
        String world = work.field.journal().world();
        for (FieldJournal.Entry entry : step.entries()) {
            BlockText from = work.filling ? entry.before() : entry.after();
            BlockText to = work.filling ? entry.after() : entry.before();
            BlockText now = canvas.blockAt(world, entry.x(), entry.y(), entry.z());
            // The same block in another state is still the one expected: a crop that grew, soil that dried.
            if (now.sameBlock(from) && !now.equals(to)) {
                canvas.set(world, entry.x(), entry.y(), entry.z(), to);
                work.changed++;
            } else if (!now.equals(to)) {
                // Someone changed it since: it is theirs and stays.
                work.leftAlone++;
            }
        }
        work.steps.remove();
        if (!step.pieces().isEmpty()) {
            effects.changed(world, step.pieces(), work.filling);
        }
    }

    private void complete(Work work) {
        Result result = work.result();
        if (work.filling) {
            PlantedField done = reached(work.field, PlantedField.State.PLANTED);
            listeners.forEach(listener -> listener.populated(done, result));
        } else {
            forget(work.field);
            repository.delete(work.field.nodeId());
            listeners.forEach(listener -> listener.cleared(work.field, result));
        }
    }

    /**
     * Finishes what a restart or crash interrupted, at once: a field caught while populating gets
     * the rest of its blocks, one caught while clearing is cleared. Call it once after {@link #loadAll}.
     *
     * @return the ids of the nodes whose fields were finished
     */
    public List<String> recover() {
        List<String> finished = new ArrayList<>();
        for (PlantedField field : List.copyOf(planted.values())) {
            switch (field.state()) {
                case POPULATING -> {
                    finish(new Work(field, true, WaveSchedule.steps(field.journal(), Pace.INSTANT, true), 0));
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
}
