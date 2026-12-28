package org.skysongdev.skysongEconomy.nodes.field.look;

import java.util.Objects;

/**
 * One kind of animal a look puts on a field, counted from the floor's area.
 *
 * @param entity     the entity type's name in lower case, such as {@code sheep}
 * @param perCells   how many cells of floor one animal takes
 * @param min        the fewest animals
 * @param max        the most animals, before the server-wide limit
 * @param movement   whether it walks around the field or stays put
 * @param babyChance the chance, in percent, that one is a baby
 * @param silent     whether it makes no sound
 */
public record AnimalSpec(String entity, int perCells, int min, int max, Movement movement, int babyChance,
                         boolean silent) {
    /** How a field animal moves. Either way it can never leave the field's cells. */
    public enum Movement {
        /** It walks normally, inside the field's cells. */
        WANDER,
        /** It stays on its cell, with a movement speed of 0. */
        STILL
    }

    public AnimalSpec {
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(movement, "movement");
        if (perCells < 1 || min < 0 || max < min) {
            throw new IllegalArgumentException("per-cells must be 1 or more, and max at least min");
        }
        if (babyChance < 0 || babyChance > 100) {
            throw new IllegalArgumentException("baby-chance must be 0 to 100");
        }
    }

    /** @return how many of it a field with that many cells gets, before the server-wide limit */
    public int count(int cells) {
        return Math.max(min, Math.min(max, Math.round((float) cells / perCells)));
    }
}
