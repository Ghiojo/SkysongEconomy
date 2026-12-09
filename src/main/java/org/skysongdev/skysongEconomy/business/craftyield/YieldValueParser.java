package org.skysongdev.skysongEconomy.business.craftyield;

import org.skysongdev.skysongEconomy.business.Business;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.ConfigSection;
import org.skysongdev.skysongEconomy.expression.Formula;
import org.skysongdev.skysongEconomy.expression.FormulaException;
import org.skysongdev.skysongEconomy.expression.Placeholders;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.DoublePredicate;

/**
 * Reads a {@link YieldValue} from a config key, in any of its three forms:
 * <pre>
 * yield-percent: 25                               # a fixed number
 * yield-percent: "10 * ({skill-tier} - 1)"        # a formula with {skill-tier}, {business-tier}, {player-skill}
 * yield-percent: {by: skill-tier, 3: 50}          # a table; a row applies from its number upward
 * </pre>
 * A table follows {@code skill-tier} unless it says otherwise. A formula is checked here at every
 * number it can meet, so a value that was read never fails later.
 */
public final class YieldValueParser {
    /** The key of a table that says which number its rows follow. */
    public static final String BY = "by";

    private final int highestPlayerSkill;

    /**
     * @param highestPlayerSkill the highest {@code {player-skill}} a character can have (the number of
     *                           SkysongStats levels minus one), to check formulas at every level
     */
    public YieldValueParser(int highestPlayerSkill) {
        this.highestPlayerSkill = Math.max(0, highestPlayerSkill);
    }

    /**
     * What a rule key accepts, checked on fixed numbers and on every table row. Formulas are only
     * checked for division by zero: a formula result outside the range is clamped by the caller.
     *
     * @param test        whether a number is allowed
     * @param description completes "must be a number ..." in error messages, such as {@code 0 or more}
     */
    public record Range(DoublePredicate test, String description) {
        /** Any finite number, negative ones included. */
        public static final Range ANY = new Range(value -> true, "");
        /** 0 or more. */
        public static final Range NOT_NEGATIVE = new Range(value -> value >= 0, "0 or more");
    }

    /**
     * @param section the section holding the key
     * @param key     the key to read
     * @param range   which numbers the key accepts
     * @return the value, empty when the key is missing
     * @throws ConfigException when the value is none of the three forms or out of range, a formula
     *                         uses another placeholder or divides by zero somewhere, or a table is wrong
     */
    public Optional<YieldValue> read(ConfigSection section, String key, Range range) {
        Object raw = section.raw(key);
        if (raw == null) {
            return Optional.empty();
        }
        if (raw instanceof Map<?, ?>) {
            return Optional.of(table(section.section(key), range));
        }
        if (raw instanceof Number number) {
            return Optional.of(new YieldValue.Fixed(number(section, key, number, range)));
        }
        if (raw instanceof String text) {
            return Optional.of(computed(section, key, text));
        }
        throw section.error(key, "must be a number, a formula like \"10 * {skill-tier}\", or a table like"
                + " {by: skill-tier, 3: 50}");
    }

    private static double number(ConfigSection section, String key, Number number, Range range) {
        double value = new BigDecimal(number.toString()).doubleValue();
        if (!Double.isFinite(value) || !range.test().test(value)) {
            throw section.error(key, "must be a number" + (range.description().isEmpty() ? "" : ", " + range.description()));
        }
        return value;
    }

    private YieldValue computed(ConfigSection section, String key, String text) {
        Formula formula;
        try {
            formula = Formula.parse(text, YieldValueParser::placeholder);
        } catch (FormulaException e) {
            throw section.error(key, "isn't a valid value: '" + e.formula() + "' " + e.problem());
        }
        YieldValue value = new YieldValue.Computed(formula);
        checkEverywhere(section, key, value);
        return value;
    }

    /** Works the formula out at every number it can meet, so a division by zero shows up on load. */
    private void checkEverywhere(ConfigSection section, String key, YieldValue value) {
        for (int skillTier = 0; skillTier <= Business.MAX_TIER; skillTier++) {
            for (int businessTier = Business.MIN_TIER; businessTier <= Business.MAX_TIER; businessTier++) {
                for (int playerSkill = 0; playerSkill <= highestPlayerSkill; playerSkill++) {
                    try {
                        value.at(new CraftScale(skillTier, businessTier, playerSkill));
                    } catch (FormulaException e) {
                        throw section.error(key, "isn't a valid value: '" + e.formula() + "' " + e.problem()
                                + " at skill tier " + skillTier + ", business tier " + businessTier
                                + ", player skill " + playerSkill);
                    }
                }
            }
        }
    }

    private static YieldValue table(ConfigSection table, Range range) {
        String written = table.string(BY, YieldBasis.SKILL_TIER.key());
        YieldBasis basis = YieldBasis.fromKey(written).orElseThrow(() -> table.error(BY,
                "must be skill-tier, business-tier or player-skill, not '" + written + "'"));
        TreeMap<Integer, Double> rows = new TreeMap<>();
        for (String key : table.keys()) {
            if (key.equals(BY)) {
                continue;
            }
            Object raw = table.raw(key);
            if (!(raw instanceof Number number)) {
                throw table.error(key, "must be a number");
            }
            rows.put(rowNumber(table, key), number(table, key, number, range));
        }
        if (rows.isEmpty()) {
            throw new ConfigException(table.path() + " needs at least one row, like 3: 50");
        }
        return new YieldValue.Table(basis, rows);
    }

    private static int rowNumber(ConfigSection table, String key) {
        try {
            int number = Integer.parseInt(key.strip());
            if (number >= 0) {
                return number;
            }
        } catch (NumberFormatException e) {
            // Explained below.
        }
        throw table.error(key, "isn't a row: rows are whole numbers, 0 or more");
    }

    /** The placeholders a value may use, kept under their {@link YieldBasis#key()}. */
    private static String placeholder(String written) {
        return YieldBasis.fromKey(written).map(YieldBasis::key).orElseThrow(() ->
                new Placeholders.Unknown("has {" + written + "}: use {skill-tier}, {business-tier} or {player-skill}"));
    }
}
