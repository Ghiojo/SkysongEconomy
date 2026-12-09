package org.skysongdev.skysongEconomy.business.craftyield;

import java.util.Objects;

/**
 * One change a rule asks SkysongCrafting for on one craft.
 *
 * @param rule   the rule asking; its output tags say which results or entries it changes
 * @param effect what kind of change
 * @param value  how much: a percentage, an amount of items, a factor (0 or more) or a whole number of
 *               rolls, never the effect's {@link YieldEffect#neutral() neutral} value
 * @param scale  the numbers the value was worked out from, for the label players see
 */
public record YieldRequest(CraftYieldRule rule, YieldEffect effect, double value, CraftScale scale) {
    public YieldRequest {
        Objects.requireNonNull(rule, "rule");
        Objects.requireNonNull(effect, "effect");
        Objects.requireNonNull(scale, "scale");
    }
}
