package org.skysongdev.skysongEconomy.business.craftyield;

/**
 * What a craft yield rule can change. Each one becomes one kind of SkysongCrafting modifier; a rule
 * has at least one.
 */
public enum YieldEffect {
    /** A percentage more (or less) of each result: SkysongCrafting's {@code percent} yield modifier. */
    YIELD_PERCENT("yield-percent", YieldValueParser.Range.ANY, 0),
    /** Items more (or fewer) of each result: SkysongCrafting's {@code flat} yield modifier. */
    YIELD_FLAT("yield-flat", YieldValueParser.Range.ANY, 0),
    /** A factor on each result: SkysongCrafting's {@code multiply} yield modifier. */
    YIELD_MULTIPLY("yield-multiply", YieldValueParser.Range.NOT_NEGATIVE, 1),
    /**
     * A factor on the chance of the random output entries with the rule's output tags:
     * SkysongCrafting's {@code weight} roll modifier. Needs {@code output-tags}.
     */
    WEIGHT_FACTOR("weight-factor", YieldValueParser.Range.NOT_NEGATIVE, 1),
    /**
     * Rolls more (or fewer) of a random output, added to both its fewest and its most rolls:
     * SkysongCrafting's {@code rolls} roll modifier. Decimals are cut off.
     */
    ROLLS("rolls", YieldValueParser.Range.ANY, 0);

    private final String key;
    private final YieldValueParser.Range range;
    private final double neutral;

    YieldEffect(String key, YieldValueParser.Range range, double neutral) {
        this.key = key;
        this.range = range;
        this.neutral = neutral;
    }

    /** @return the rule key, such as {@code yield-percent} */
    public String key() {
        return key;
    }

    /** @return the numbers the key accepts */
    public YieldValueParser.Range range() {
        return range;
    }

    /** @return the value that changes nothing, so no modifier is asked for: 0, or 1 for factors */
    public double neutral() {
        return neutral;
    }

    /** @return whether this effect changes how a random output rolls, rather than how much a craft makes */
    public boolean isRoll() {
        return this == WEIGHT_FACTOR || this == ROLLS;
    }
}
