package org.skysongdev.skysongEconomy.business.craftyield;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Function;

/**
 * Works out which changes a business's craft yield rules ask for on one craft. It knows nothing about
 * who is crafting: the caller only asks once it knows the crafter may get the business's bonuses.
 */
public final class CraftYieldCalculator {
    private CraftYieldCalculator() {
    }

    /**
     * One craft as the rules see it.
     *
     * @param recipeTags the recipe's tags, groups included
     * @param benchType  the bench's SkysongCrafting type id
     * @param scaleOf    the numbers of this craft for a skill: the business's tier in it, the business's
     *                   tier and the crafter's level in it
     */
    public record Craft(Set<String> recipeTags, String benchType, Function<String, CraftScale> scaleOf) {
        public Craft {
            recipeTags = Set.copyOf(recipeTags);
            Objects.requireNonNull(benchType, "benchType");
            Objects.requireNonNull(scaleOf, "scaleOf");
        }
    }

    /**
     * @param rules the rules that may apply: the file's, then the business's module effects
     * @return the changes to how much the craft makes, in rule order; empty when none apply
     */
    public static List<YieldRequest> yields(List<CraftYieldRule> rules, Craft craft) {
        return requests(rules, craft, false);
    }

    /**
     * @param rules the rules that may apply: the file's, then the business's module effects
     * @return the changes to how a random output rolls, in rule order; empty when none apply
     */
    public static List<YieldRequest> rolls(List<CraftYieldRule> rules, Craft craft) {
        return requests(rules, craft, true);
    }

    private static List<YieldRequest> requests(List<CraftYieldRule> rules, Craft craft, boolean rollEffects) {
        List<YieldRequest> requests = new ArrayList<>();
        for (CraftYieldRule rule : rules) {
            if (!rule.matches(craft.recipeTags(), craft.benchType())) {
                continue;
            }
            CraftScale scale = craft.scaleOf().apply(rule.skill());
            for (Map.Entry<YieldEffect, YieldValue> entry : rule.effects().entrySet()) {
                YieldEffect effect = entry.getKey();
                if (effect.isRoll() != rollEffects) {
                    continue;
                }
                OptionalDouble value = entry.getValue().at(scale);
                if (value.isEmpty()) {
                    continue;
                }
                double usable = usable(effect, value.getAsDouble());
                if (usable != effect.neutral()) {
                    requests.add(new YieldRequest(rule, effect, usable, scale));
                }
            }
        }
        return List.copyOf(requests);
    }

    /** Keeps a formula's result within what SkysongCrafting accepts. */
    private static double usable(YieldEffect effect, double value) {
        if (!Double.isFinite(value)) {
            return effect.neutral();
        }
        return switch (effect) {
            case YIELD_MULTIPLY, WEIGHT_FACTOR -> Math.max(0, value);
            case ROLLS -> (double) (long) value;
            case YIELD_PERCENT, YIELD_FLAT -> value;
        };
    }
}
