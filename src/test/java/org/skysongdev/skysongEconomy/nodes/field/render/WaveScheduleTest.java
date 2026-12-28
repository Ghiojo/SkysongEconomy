package org.skysongdev.skysongEconomy.nodes.field.render;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.FieldSettings;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaveScheduleTest {
    private static final BlockText AIR = BlockText.parse("air");
    private static final BlockText WHEAT = BlockText.parse("wheat");

    private static FieldJournal.Entry ground(int x, int z) {
        return new FieldJournal.Entry(x, 64, z, BlockText.parse("dirt"), BlockText.parse("farmland"), 0);
    }

    private static FieldJournal.Entry block(int x, int y, int z, int piece) {
        return new FieldJournal.Entry(x, y, z, AIR, WHEAT, piece);
    }

    /** A row of one-block pieces at z 0, x 0 to {@code length - 1}, numbered from 1. */
    private static FieldJournal row(int length) {
        List<FieldJournal.Entry> entries = new ArrayList<>();
        for (int x = 0; x < length; x++) {
            entries.add(block(x, 65, 0, x + 1));
        }
        return new FieldJournal("world", entries);
    }

    private static Pace pace(FieldSettings.Style style, int piecesPerTick, FieldCell origin) {
        return new Pace(style, piecesPerTick, Optional.ofNullable(origin));
    }

    /** @return the x of every piece in each step */
    private static List<List<Integer>> xs(List<WaveSchedule.Step> steps) {
        return steps.stream().map(step -> step.pieces().stream().map(FieldCell::x).toList()).toList();
    }

    @Test
    void anInstantPaceIsOneStepWithEveryBlockAndNoEffects() {
        FieldJournal journal = row(5);

        List<WaveSchedule.Step> filling = WaveSchedule.steps(journal, Pace.INSTANT, true);
        List<WaveSchedule.Step> emptying = WaveSchedule.steps(journal, Pace.INSTANT, false);

        assertEquals(1, filling.size());
        assertEquals(journal.entries(), filling.get(0).entries());
        assertTrue(filling.get(0).pieces().isEmpty());
        assertEquals(journal.entries().get(4), emptying.get(0).entries().get(0));
    }

    @Test
    void anEmptyJournalHasNoSteps() {
        assertEquals(List.of(), WaveSchedule.steps(new FieldJournal("world", List.of()),
                pace(FieldSettings.Style.RIPPLE, 3, null), true));
    }

    @Test
    void aRippleSpreadsOutwardFromItsOrigin() {
        List<WaveSchedule.Step> steps = WaveSchedule.steps(row(5), pace(FieldSettings.Style.RIPPLE, 2,
                new FieldCell(2, 65, 0)), true);

        assertEquals(List.of(List.of(2, 1), List.of(3, 0), List.of(4)), xs(steps));
    }

    @Test
    void aRippleWithoutAnOriginStartsInTheMiddleOfTheField() {
        List<WaveSchedule.Step> steps = WaveSchedule.steps(row(5), pace(FieldSettings.Style.RIPPLE, 1, null), true);

        assertEquals(2, steps.get(0).pieces().get(0).x());
        assertEquals(5, steps.size());
    }

    @Test
    void aSweepGoesRowByRowFromTheNorth() {
        FieldJournal journal = new FieldJournal("world", List.of(
                block(1, 65, 2, 1), block(0, 65, 0, 2), block(1, 65, 0, 3), block(0, 65, 2, 4), block(0, 65, 1, 5)));

        List<WaveSchedule.Step> steps = WaveSchedule.steps(journal, pace(FieldSettings.Style.SWEEP, 2, null), true);

        assertEquals(List.of(
                        List.of(new FieldCell(0, 65, 0), new FieldCell(1, 65, 0)),
                        List.of(new FieldCell(0, 65, 1), new FieldCell(0, 65, 2)),
                        List.of(new FieldCell(1, 65, 2))),
                steps.stream().map(WaveSchedule.Step::pieces).toList());
    }

    @Test
    void aPieceChangesAsAWholeInOneStep() {
        // A three-block tree and two wheat: the tree is never split over two ticks.
        FieldJournal journal = new FieldJournal("world", List.of(
                block(0, 65, 0, 1),
                block(1, 65, 0, 2), block(1, 66, 0, 2), block(1, 67, 0, 2),
                block(2, 65, 0, 3)));

        List<WaveSchedule.Step> steps = WaveSchedule.steps(journal, pace(FieldSettings.Style.SWEEP, 1, null), true);

        assertEquals(List.of(1, 3, 1), steps.stream().map(step -> step.entries().size()).toList());
        assertEquals(List.of(65, 66, 67), steps.get(1).entries().stream().map(FieldJournal.Entry::y).toList());
    }

    @Test
    void emptyingTakesAPieceDownFromTheTopAndTheGroundAfterIt() {
        FieldJournal journal = new FieldJournal("world", List.of(
                ground(0, 0), block(0, 65, 0, 1), block(0, 66, 0, 1)));

        List<FieldJournal.Entry> filling = WaveSchedule.steps(journal, pace(FieldSettings.Style.SWEEP, 1, null), true)
                .get(0).entries();
        List<FieldJournal.Entry> emptying = WaveSchedule.steps(journal, pace(FieldSettings.Style.SWEEP, 1, null), false)
                .get(0).entries();

        assertEquals(List.of(64, 65, 66), filling.stream().map(FieldJournal.Entry::y).toList());
        assertEquals(List.of(66, 65, 64), emptying.stream().map(FieldJournal.Entry::y).toList());
    }

    @Test
    void groundTravelsWithTheWaveAndALookWithOnlyGroundStillAnimates() {
        List<FieldJournal.Entry> entries = new ArrayList<>();
        for (int x = 0; x < 20; x++) {
            entries.add(ground(x, 0));
        }
        FieldJournal journal = new FieldJournal("world", entries);

        List<WaveSchedule.Step> steps = WaveSchedule.steps(journal, pace(FieldSettings.Style.SWEEP, 2, null), true);

        // 2 pieces per tick allow 8 ground blocks per tick.
        assertEquals(List.of(8, 8, 4), steps.stream().map(step -> step.entries().size()).toList());
        assertTrue(steps.stream().allMatch(step -> step.pieces().isEmpty()));
    }

    @Test
    void everyBlockIsInExactlyOneStep() {
        List<FieldJournal.Entry> entries = new ArrayList<>();
        int piece = 1;
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 7; z++) {
                entries.add(ground(x, z));
                entries.add(block(x, 65, z, piece));
                entries.add(block(x, 66, z, piece++));
            }
        }
        FieldJournal journal = new FieldJournal("world", entries);

        for (FieldSettings.Style style : FieldSettings.Style.values()) {
            for (boolean filling : new boolean[] {true, false}) {
                List<WaveSchedule.Step> steps = WaveSchedule.steps(journal, pace(style, 4, new FieldCell(-3, 65, 2)), filling);
                List<FieldJournal.Entry> all = steps.stream().flatMap(step -> step.entries().stream()).toList();
                assertEquals(entries.size(), all.size(), style + " " + filling);
                assertEquals(new HashSet<>(entries).size(), new HashSet<>(all).size());
                assertTrue(steps.stream().allMatch(step -> step.pieces().size() <= 4));
            }
        }
    }
}
