package org.skysongdev.skysongEconomy.nodes.field.render;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.FieldSettings;

import java.util.Objects;
import java.util.Optional;

/**
 * How fast and in what order a field fills or empties.
 *
 * @param style         the order pieces change in
 * @param piecesPerTick how many pieces change each tick, 1 or more; not used by {@link FieldSettings.Style#INSTANT}
 * @param origin        where a ripple starts, usually the node's block; empty to start at the middle of the field
 */
public record Pace(FieldSettings.Style style, int piecesPerTick, Optional<FieldCell> origin) {
    /** Everything at once, within the call. */
    public static final Pace INSTANT = new Pace(FieldSettings.Style.INSTANT, 1, Optional.empty());

    public Pace {
        Objects.requireNonNull(style, "style");
        Objects.requireNonNull(origin, "origin");
        if (piecesPerTick < 1) {
            throw new IllegalArgumentException("piecesPerTick must be 1 or more");
        }
    }

    /** @return whether everything changes at once */
    public boolean isInstant() {
        return style == FieldSettings.Style.INSTANT;
    }
}
