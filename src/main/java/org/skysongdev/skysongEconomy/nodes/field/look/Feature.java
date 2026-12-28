package org.skysongdev.skysongEconomy.nodes.field.look;

import java.util.Objects;

/**
 * A counted piece of a look, placed before the fill: a shelter, a scarecrow, troughs.
 *
 * @param piece what to place
 * @param count how many copies
 * @param where the part of the field it prefers
 */
public record Feature(Piece piece, PieceCount count, Where where) {
    /** The part of a field a feature prefers. It is a preference: a feature goes wherever it fits best. */
    public enum Where {
        /** Along the border, lying against it. */
        EDGE,
        /** Where the most of its sides touch the border. */
        CORNER,
        /** As far from the border as the floor allows. */
        CENTER,
        /** No preference. */
        ANYWHERE
    }

    public Feature {
        Objects.requireNonNull(piece, "piece");
        Objects.requireNonNull(count, "count");
        Objects.requireNonNull(where, "where");
    }
}
