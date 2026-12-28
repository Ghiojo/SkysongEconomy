package org.skysongdev.skysongEconomy.nodes.field.render;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;

import java.util.List;

/**
 * The sounds and particles of a field filling or emptying. The server's implementation plays the
 * ones {@code nodes/fields/settings.yml} names; tests write them down.
 */
@FunctionalInterface
public interface FieldEffects {
    /** No sound, no particles. */
    FieldEffects NONE = (world, pieces, appeared) -> {
    };

    /**
     * Pieces changed in one tick.
     *
     * @param world    the world's name
     * @param pieces   where each piece stands, never empty
     * @param appeared whether they appeared; {@code false} when they went
     */
    void changed(String world, List<FieldCell> pieces, boolean appeared);
}
