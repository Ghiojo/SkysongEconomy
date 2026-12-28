package org.skysongdev.skysongEconomy.nodes.field.plan;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.look.Fill;
import org.skysongdev.skysongEconomy.nodes.field.look.Piece;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceShape;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Packs a look's fill over the cells the features left, in one sweep with a running tally.
 * <ol>
 *   <li>The cells are visited row by row, or shuffled by the seed.</li>
 *   <li>Every variant keeps a tally of the floor it is <em>owed</em>. At each cell, each tally
 *       grows by the variant's density.</li>
 *   <li>If the cell is free, the most-owed variant that fits there is placed and its tally drops by
 *       the cells it took. A random threshold keeps regular stripes from forming.</li>
 *   <li>A variant that doesn't fit stays owed, so it catches up later.</li>
 *   <li>A second pass offers each cell still free to the variants still owed floor; when the
 *       densities add up to 100, to every variant, so the only gaps left are ones no piece can enter.</li>
 * </ol>
 * The tally keeps densities honest and thins a sparse field evenly instead of filling one end.
 */
final class FillPlacer {
    /** Densities adding up to this share or more ask for a field packed as tightly as possible. */
    private static final double FULL = 0.999;

    private final Occupancy occupancy;
    private final Random random;
    private final List<Placement> placed = new ArrayList<>();

    FillPlacer(Occupancy occupancy, Random random) {
        this.occupancy = occupancy;
        this.random = random;
    }

    /** @return the fill pieces placed, in order */
    List<Placement> place(Fill fill) {
        if (fill.variants().isEmpty()) {
            return placed;
        }
        List<FieldCell> cells = new ArrayList<>(occupancy.free());
        if (fill.order() == Fill.Order.SCATTERED) {
            Collections.shuffle(cells, random);
        }
        List<Tally> tallies = fill.variants().stream().map(Tally::new).toList();
        boolean rows = fill.order() == Fill.Order.ROWS;
        for (FieldCell cell : cells) {
            tallies.forEach(Tally::accrue);
            if (!occupancy.isFree(cell)) {
                continue;
            }
            double threshold = random.nextDouble();
            for (Tally tally : mostOwedFirst(tallies)) {
                if (tally.owed >= tally.area * threshold && tryPlace(cell, tally, !rows)) {
                    break;
                }
            }
        }
        boolean full = fill.totalDensity() / 100 >= FULL;
        for (FieldCell cell : cells) {
            if (!occupancy.isFree(cell)) {
                continue;
            }
            for (Tally tally : mostOwedFirst(tallies)) {
                if ((full || tally.owed >= tally.area / 2.0) && tryPlace(cell, tally, true)) {
                    break;
                }
            }
        }
        return placed;
    }

    /** What one variant is owed. */
    private static final class Tally {
        private final Piece piece;
        private final double share;
        private final int area;
        private double owed;

        Tally(Fill.Variant variant) {
            this.piece = variant.piece();
            this.share = variant.density() / 100;
            this.area = variant.piece().area();
        }

        void accrue() {
            owed += share;
        }
    }

    private static List<Tally> mostOwedFirst(List<Tally> tallies) {
        List<Tally> sorted = new ArrayList<>(tallies);
        // A stable sort, so variants owed the same keep the file's order.
        sorted.sort(Comparator.comparingDouble((Tally tally) -> tally.owed).reversed());
        return sorted;
    }

    /**
     * Places one copy of the variant so that it covers the cell, if it fits.
     *
     * @param anyColumn whether any column of the shape may sit on the cell; otherwise only its
     *                  first, which is enough when every earlier cell of the sweep was already offered
     */
    private boolean tryPlace(FieldCell cell, Tally tally, boolean anyColumn) {
        Piece piece = tally.piece;
        PieceShape picked = piece.shapes().get(random.nextInt(piece.shapes().size()));
        int firstTurn = piece.rotate() ? random.nextInt(4) : 0;
        for (int turn = 0; turn < (piece.rotate() ? 4 : 1); turn++) {
            PieceShape shape = picked.rotated(firstTurn + turn);
            for (PieceShape.Column column : shape.columns()) {
                int x = cell.x() - column.x();
                int z = cell.z() - column.z();
                if (occupancy.fits(shape, x, cell.y(), z)) {
                    placed.add(occupancy.place(piece, shape, x, cell.y(), z, false));
                    tally.owed -= shape.area();
                    return true;
                }
                if (!anyColumn) {
                    break;
                }
            }
        }
        return false;
    }
}
