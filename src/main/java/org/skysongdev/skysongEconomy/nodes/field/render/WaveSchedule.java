package org.skysongdev.skysongEconomy.nodes.field.render;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Splits a journal into the steps a field fills or empties in, one step per tick.
 * <p>
 * The journal is first cut into <em>units</em> that change as a whole: each piece is one unit,
 * each swapped ground block is one. Units are put in order by the {@link Pace}'s style: a ripple
 * by distance from its origin, a sweep row by row from the north. Steps are then filled in that
 * order, each with at most {@code piecesPerTick} pieces. Ground travels with the wave for free,
 * up to {@link #GROUND_PER_PIECE} ground blocks per piece allowed, so the floor changes under the
 * pieces as they arrive and a look with only ground still animates.
 * <p>
 * Filling places the ground before the piece on it, and a piece from its first block to its last.
 * Emptying does both the other way round.
 */
final class WaveSchedule {
    /** How many ground blocks may change in a step for each piece the step may hold. */
    static final int GROUND_PER_PIECE = 4;

    private WaveSchedule() {
    }

    /**
     * One tick's work.
     *
     * @param entries the blocks to change, in order
     * @param pieces  where a piece changes in this step, for sounds and particles: the first block of each
     */
    record Step(List<FieldJournal.Entry> entries, List<FieldCell> pieces) {
        Step {
            entries = List.copyOf(entries);
            pieces = List.copyOf(pieces);
        }
    }

    /** Blocks that change as a whole: one piece, or one ground block. */
    private record Unit(boolean ground, List<FieldJournal.Entry> entries, double x, double z) {
        FieldJournal.Entry first() {
            return entries.get(0);
        }
    }

    /**
     * @param filling whether the field fills; {@code false} when it empties
     * @return the steps, first to last; none for an empty journal. An instant pace gives one step
     *         with every block and no piece positions, so thousands of sounds don't play at once.
     */
    static List<Step> steps(FieldJournal journal, Pace pace, boolean filling) {
        if (journal.entries().isEmpty()) {
            return List.of();
        }
        if (pace.isInstant()) {
            return List.of(new Step(filling ? journal.entries() : reversed(journal.entries()), List.of()));
        }
        List<Unit> units = units(journal);
        units.sort(order(units, pace, filling));
        List<Step> steps = new ArrayList<>();
        List<FieldJournal.Entry> entries = new ArrayList<>();
        List<FieldCell> pieces = new ArrayList<>();
        int ground = 0;
        for (Unit unit : units) {
            boolean full = unit.ground() ? ground >= GROUND_PER_PIECE * pace.piecesPerTick()
                    : pieces.size() >= pace.piecesPerTick();
            if (full) {
                steps.add(new Step(entries, pieces));
                entries = new ArrayList<>();
                pieces = new ArrayList<>();
                ground = 0;
            }
            entries.addAll(filling ? unit.entries() : reversed(unit.entries()));
            if (unit.ground()) {
                ground++;
            } else {
                pieces.add(new FieldCell(unit.first().x(), unit.first().y(), unit.first().z()));
            }
        }
        steps.add(new Step(entries, pieces));
        return steps;
    }

    private static List<Unit> units(FieldJournal journal) {
        List<Unit> units = new ArrayList<>();
        Map<Integer, List<FieldJournal.Entry>> pieces = new LinkedHashMap<>();
        for (FieldJournal.Entry entry : journal.entries()) {
            if (entry.piece() == 0) {
                units.add(new Unit(true, List.of(entry), entry.x(), entry.z()));
            } else {
                pieces.computeIfAbsent(entry.piece(), piece -> new ArrayList<>()).add(entry);
            }
        }
        for (List<FieldJournal.Entry> piece : pieces.values()) {
            units.add(new Unit(false, piece,
                    piece.stream().mapToInt(FieldJournal.Entry::x).average().orElseThrow(),
                    piece.stream().mapToInt(FieldJournal.Entry::z).average().orElseThrow()));
        }
        return units;
    }

    private static Comparator<Unit> order(List<Unit> units, Pace pace, boolean filling) {
        Comparator<Unit> wave = switch (pace.style()) {
            case RIPPLE -> {
                double originX = pace.origin().map(cell -> (double) cell.x())
                        .orElseGet(() -> units.stream().mapToDouble(Unit::x).average().orElseThrow());
                double originZ = pace.origin().map(cell -> (double) cell.z())
                        .orElseGet(() -> units.stream().mapToDouble(Unit::z).average().orElseThrow());
                yield Comparator.comparingDouble(unit -> Math.round(Math.hypot(unit.x() - originX, unit.z() - originZ)));
            }
            case SWEEP -> Comparator.comparingDouble(unit -> Math.floor(unit.z()));
            case INSTANT -> (first, second) -> 0;
        };
        // Within the same ring or row: when filling, the ground comes before the piece on it.
        Comparator<Unit> groundFirst = Comparator.comparing(unit -> unit.ground() != filling);
        return wave.thenComparing(groundFirst)
                .thenComparingDouble(Unit::z).thenComparingDouble(Unit::x)
                .thenComparingInt(unit -> unit.first().y());
    }

    private static List<FieldJournal.Entry> reversed(List<FieldJournal.Entry> entries) {
        List<FieldJournal.Entry> reversed = new ArrayList<>(entries);
        Collections.reverse(reversed);
        return reversed;
    }
}
