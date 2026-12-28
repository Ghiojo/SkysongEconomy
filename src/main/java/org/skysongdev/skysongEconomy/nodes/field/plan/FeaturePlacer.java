package org.skysongdev.skysongEconomy.nodes.field.plan;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.FieldGrid;
import org.skysongdev.skysongEconomy.nodes.field.look.Feature;
import org.skysongdev.skysongEconomy.nodes.field.look.Piece;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceShape;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Places a look's counted features, before the fill. For each copy it looks at every place and
 * quarter turn where the piece fits and takes the best one for the feature's
 * {@link Feature.Where}:
 * <ul>
 *   <li>{@code EDGE}: the lowest average ring under the piece, so a long piece lies along the border;</li>
 *   <li>{@code CORNER}: the most sides touching something that is not a cell;</li>
 *   <li>{@code CENTER}: the highest average ring;</li>
 *   <li>{@code ANYWHERE}: no preference.</li>
 * </ul>
 * Equal places are told apart by how far they are from the features already placed, so copies
 * spread out, and then by the seed. A copy that fits nowhere is left out.
 */
final class FeaturePlacer {
    private final FieldGrid grid;
    private final Occupancy occupancy;
    private final Random random;
    private final List<Placement> placed = new ArrayList<>();

    FeaturePlacer(FieldGrid grid, Occupancy occupancy, Random random) {
        this.grid = grid;
        this.occupancy = occupancy;
        this.random = random;
    }

    /**
     * @param animals how many animals the field gets, for features counted per animal
     * @return the features placed, in order
     */
    List<Placement> place(List<Feature> features, int animals) {
        for (Feature feature : features) {
            int copies = feature.count().copies(grid.size(), animals);
            for (int copy = 0; copy < copies; copy++) {
                if (!placeOne(feature)) {
                    break;
                }
            }
        }
        return placed;
    }

    /** A place a copy could go, and how good it is. */
    private record Candidate(PieceShape shape, int x, int floor, int z, double bias, double spread, double tieBreak) {
        boolean betterThan(Candidate other) {
            if (bias != other.bias) {
                return bias > other.bias;
            }
            if (spread != other.spread) {
                return spread > other.spread;
            }
            return tieBreak > other.tieBreak;
        }
    }

    private boolean placeOne(Feature feature) {
        Piece piece = feature.piece();
        PieceShape picked = piece.shapes().get(random.nextInt(piece.shapes().size()));
        Candidate best = null;
        for (int turns = 0; turns < (piece.rotate() ? 4 : 1); turns++) {
            PieceShape shape = picked.rotated(turns);
            PieceShape.Column first = shape.columns().iterator().next();
            // Each place is tried once: with the shape's first column on each free cell.
            for (FieldCell cell : occupancy.free()) {
                int x = cell.x() - first.x();
                int z = cell.z() - first.z();
                if (!occupancy.fits(shape, x, cell.y(), z)) {
                    continue;
                }
                Placement place = new Placement(shape, x, cell.y(), z, true, piece.walkable());
                Candidate candidate = new Candidate(shape, x, cell.y(), z, bias(feature.where(), place), spread(place),
                        random.nextDouble());
                if (best == null || candidate.betterThan(best)) {
                    best = candidate;
                }
            }
        }
        if (best == null) {
            return false;
        }
        placed.add(occupancy.place(piece, best.shape(), best.x(), best.floor(), best.z(), true));
        return true;
    }

    private double bias(Feature.Where where, Placement place) {
        List<FieldCell> cells = place.cells();
        return switch (where) {
            case EDGE -> -cells.stream().mapToInt(grid::ring).average().orElse(0);
            case CENTER -> cells.stream().mapToInt(grid::ring).average().orElse(0);
            case CORNER -> cells.stream().mapToInt(grid::openSides).sum();
            case ANYWHERE -> 0;
        };
    }

    /** @return how far the place is from the nearest feature already placed; 0 for the first */
    private double spread(Placement place) {
        double nearest = Double.MAX_VALUE;
        for (Placement other : placed) {
            nearest = Math.min(nearest, Math.abs(place.centreX() - other.centreX())
                    + Math.abs(place.centreZ() - other.centreZ()) + Math.abs(place.floor() - other.floor()));
        }
        return placed.isEmpty() ? 0 : nearest;
    }
}
