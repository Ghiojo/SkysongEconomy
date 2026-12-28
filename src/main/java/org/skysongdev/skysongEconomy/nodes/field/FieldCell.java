package org.skysongdev.skysongEconomy.nodes.field;

/**
 * One usable floor block of a field: a base block inside the field's region with empty space
 * directly above it. Things are only ever placed above cells.
 *
 * @param x the block's x
 * @param y the block's y, which is the floor height; pieces start at {@code y + 1}
 * @param z the block's z
 */
public record FieldCell(int x, int y, int z) implements Comparable<FieldCell> {
    /** @return the cell {@code dx} east and {@code dz} south of this one, at the same floor height */
    public FieldCell offset(int dx, int dz) {
        return new FieldCell(x + dx, y, z + dz);
    }

    /** Orders cells floor by floor from the lowest, then row by row from the north, then west to east. */
    @Override
    public int compareTo(FieldCell other) {
        if (y != other.y) {
            return Integer.compare(y, other.y);
        }
        if (z != other.z) {
            return Integer.compare(z, other.z);
        }
        return Integer.compare(x, other.x);
    }
}
