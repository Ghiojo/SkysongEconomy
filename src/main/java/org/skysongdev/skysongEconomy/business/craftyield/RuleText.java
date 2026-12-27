package org.skysongdev.skysongEconomy.business.craftyield;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** How a rule's tags and values are written for staff, in {@code /skyeco business bench info}. */
public final class RuleText {
    private RuleText() {
    }

    /** @return the tags the rule names: recipe tags, then output tags as {@code entries: a, b} */
    public static String tags(CraftYieldRule rule) {
        List<String> parts = new ArrayList<>();
        if (!rule.recipeTags().isEmpty()) {
            parts.add(String.join(", ", new TreeSet<>(rule.recipeTags())));
        }
        if (!rule.outputTags().isEmpty()) {
            parts.add("entries: " + String.join(", ", new TreeSet<>(rule.outputTags())));
        }
        return String.join("; ", parts);
    }

    /** @return the value without trailing zeros, with a + for changes that add (percent, items, rolls) */
    public static String number(YieldEffect effect, double value) {
        String plain = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
        boolean signed = effect == YieldEffect.YIELD_PERCENT || effect == YieldEffect.YIELD_FLAT || effect == YieldEffect.ROLLS;
        return signed && value > 0 ? "+" + plain : plain;
    }
}
