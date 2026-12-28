package org.skysongdev.skysongEconomy.nodes.field.look;

import java.util.List;

/**
 * Something a look places on a field's cells: one or more shapes to pick from for each copy, and
 * how copies may be placed.
 *
 * @param shapes   the shapes a copy is picked from; at least one
 * @param rotate   whether a copy may be turned in quarter turns to fit
 * @param gap      how many cells around each copy stay empty
 * @param walkable whether animals may stand on the cells it takes, as on a tuft of grass
 */
public record Piece(List<PieceShape> shapes, boolean rotate, int gap, boolean walkable) {
    public Piece {
        shapes = List.copyOf(shapes);
        if (shapes.isEmpty()) {
            throw new IllegalArgumentException("a piece needs a shape");
        }
        if (gap < 0) {
            throw new IllegalArgumentException("gap must be 0 or more");
        }
    }

    /** @return the cells its largest shape reserves, which is what its density is counted in */
    public int area() {
        return shapes.stream().mapToInt(PieceShape::area).max().orElseThrow();
    }
}
