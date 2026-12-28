package org.skysongdev.skysongEconomy.nodes.field.look;

import java.util.List;
import java.util.Objects;

/**
 * The pieces packed over the floor the features left, each variant with the share it should cover.
 *
 * @param order    the order cells are visited in
 * @param variants the pieces; none for a look without fill
 */
public record Fill(Order order, List<Variant> variants) {
    /** A look without fill. */
    public static final Fill NONE = new Fill(Order.ROWS, List.of());

    /** The order the fill visits cells in. */
    public enum Order {
        /** Row by row, which suits crops. */
        ROWS,
        /** Shuffled, which suits loose decoration. */
        SCATTERED
    }

    /**
     * One variant of the fill.
     *
     * @param piece   what to place
     * @param density the share of the floor it should cover, in percent, above 0 and up to 100
     */
    public record Variant(Piece piece, double density) {
        public Variant {
            Objects.requireNonNull(piece, "piece");
            if (!(density > 0 && density <= 100)) {
                throw new IllegalArgumentException("density must be above 0 and at most 100");
            }
        }
    }

    public Fill {
        Objects.requireNonNull(order, "order");
        variants = List.copyOf(variants);
        if (totalDensity(variants) > 100.0001) {
            throw new IllegalArgumentException("the densities add up to more than 100");
        }
    }

    /** @return the share of the floor all variants should cover together, in percent */
    public double totalDensity() {
        return totalDensity(variants);
    }

    private static double totalDensity(List<Variant> variants) {
        return variants.stream().mapToDouble(Variant::density).sum();
    }
}
