package org.skysongdev.skysongEconomy.nodes.field.plan;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.look.AnimalSpec;

import java.util.Objects;

/**
 * One animal of a plan and the cell it starts on, which is also where it is put back.
 *
 * @param cell the cell it stands on
 * @param spec what it is and how it moves
 * @param baby whether it is a baby
 */
public record AnimalSeat(FieldCell cell, AnimalSpec spec, boolean baby) {
    public AnimalSeat {
        Objects.requireNonNull(cell, "cell");
        Objects.requireNonNull(spec, "spec");
    }
}
