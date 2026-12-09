package org.skysongdev.skysongEconomy.business.craftyield;

import org.skysongdev.skysongEconomy.expression.Formula;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.TreeMap;

/**
 * One number of a craft yield rule, such as its percentage, that may follow the business's tier in
 * the rule's skill. Unlike an {@link org.skysongdev.skysongEconomy.business.scale.Amount} it may have
 * decimals and be negative; each rule key says which values it accepts.
 * <p>
 * Written as a fixed number ({@code 25}), a formula ({@code "10 * ({skill-tier} - 1)"}) or a table
 * ({@code {by: skill-tier, 3: 50}}); {@link YieldValueParser} reads all three.
 */
public sealed interface YieldValue permits YieldValue.Fixed, YieldValue.Computed, YieldValue.Table {

    /**
     * @param scale the numbers of this craft for the rule's skill
     * @return the value there; empty below a table's first row, where the rule gives nothing
     */
    OptionalDouble at(CraftScale scale);

    /** @return whether the value depends on the crafting character's own level ({@code player-skill}) */
    boolean followsCrafter();

    /** The same number whatever the scale. */
    record Fixed(double value) implements YieldValue {
        /** @throws IllegalArgumentException when the value isn't a finite number */
        public Fixed {
            if (!Double.isFinite(value)) {
                throw new IllegalArgumentException("A value must be a finite number, not " + value);
            }
        }

        @Override
        public OptionalDouble at(CraftScale scale) {
            return OptionalDouble.of(value);
        }

        @Override
        public boolean followsCrafter() {
            return false;
        }
    }

    /**
     * A formula over {@code {skill-tier}}, {@code {business-tier}} and {@code {player-skill}}.
     *
     * @param formula the formula; {@link YieldValueParser} makes sure it only uses those placeholders
     *                (kept under {@link YieldBasis#key()}) and never divides by zero
     */
    record Computed(Formula formula) implements YieldValue {
        public Computed {
            Objects.requireNonNull(formula, "formula");
        }

        @Override
        public OptionalDouble at(CraftScale scale) {
            BigDecimal exact = formula.evaluate(placeholder ->
                    BigDecimal.valueOf(scale.value(YieldBasis.fromKey(placeholder).orElseThrow())));
            return OptionalDouble.of(exact.doubleValue());
        }

        @Override
        public boolean followsCrafter() {
            return formula.placeholders().contains(YieldBasis.PLAYER_SKILL.key());
        }
    }

    /**
     * A table: a row applies from its number upward, until a later row takes over. Below the first
     * row it gives nothing.
     *
     * @param basis which number the rows follow
     * @param rows  the value from each number upward; not empty, numbers 0 or more; kept sorted, lowest first
     */
    record Table(YieldBasis basis, NavigableMap<Integer, Double> rows) implements YieldValue {
        /** @throws IllegalArgumentException when there is no row, a row's number is negative or its value isn't finite */
        public Table {
            Objects.requireNonNull(basis, "basis");
            TreeMap<Integer, Double> sorted = new TreeMap<>(rows);
            if (sorted.isEmpty()) {
                throw new IllegalArgumentException("A table needs at least one row");
            }
            if (sorted.firstKey() < 0) {
                throw new IllegalArgumentException("Rows start at 0 or more, not " + sorted.firstKey());
            }
            sorted.values().forEach(value -> {
                if (value == null || !Double.isFinite(value)) {
                    throw new IllegalArgumentException("A row's value must be a finite number, not " + value);
                }
            });
            rows = Collections.unmodifiableNavigableMap(sorted);
        }

        @Override
        public OptionalDouble at(CraftScale scale) {
            Map.Entry<Integer, Double> row = rows.floorEntry(scale.value(basis));
            return row == null ? OptionalDouble.empty() : OptionalDouble.of(row.getValue());
        }

        @Override
        public boolean followsCrafter() {
            return basis == YieldBasis.PLAYER_SKILL;
        }
    }
}
