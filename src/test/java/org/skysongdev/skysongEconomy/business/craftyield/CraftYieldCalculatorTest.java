package org.skysongdev.skysongEconomy.business.craftyield;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CraftYieldCalculatorTest {
    private static CraftYieldRule rule(String id, String skill, Set<String> recipeTags, Set<String> outputTags,
                                       Set<String> tableTypes, YieldEffect effect, YieldValue value) {
        return new CraftYieldRule(id, skill, recipeTags, outputTags, tableTypes, Map.of(effect, value));
    }

    private static YieldValue fixed(double value) {
        return new YieldValue.Fixed(value);
    }

    private static YieldValue fromSkillTier(int row, double value) {
        return new YieldValue.Table(YieldBasis.SKILL_TIER, new TreeMap<>(Map.of(row, value)));
    }

    /** A smithy business: tier 3 in metalworking, tier 1 in tailoring, overall tier 5. */
    private static CraftYieldCalculator.Craft craft(Set<String> recipeTags, String bench) {
        return new CraftYieldCalculator.Craft(recipeTags, bench, skill -> switch (skill) {
            case "metalworking" -> new CraftScale(3, 5, 2);
            case "tailoring" -> new CraftScale(1, 5, 0);
            default -> new CraftScale(0, 5, 0);
        });
    }

    private static final CraftYieldRule NAILS = rule("nails", "metalworking", Set.of("bulk_goods"), Set.of(), Set.of(),
            YieldEffect.YIELD_PERCENT, fixed(50));

    @Test
    void aRuleAppliesToRecipesWithOneOfItsTagsFollowingItsSkillsBusinessTier() {
        List<YieldRequest> requests = CraftYieldCalculator.yields(List.of(NAILS), craft(Set.of("nails", "bulk_goods"), "smithy"));

        assertEquals(List.of(new YieldRequest(NAILS, YieldEffect.YIELD_PERCENT, 50, new CraftScale(3, 5, 2))), requests);
        assertEquals(List.of(), CraftYieldCalculator.yields(List.of(NAILS), craft(Set.of("swords"), "smithy")),
                "an untagged recipe never changes");
    }

    @Test
    void theSpecialistBeatsTheWideBusiness() {
        CraftYieldRule perTier = rule("per-tier", "metalworking", Set.of("bulk_goods"), Set.of(), Set.of(),
                YieldEffect.YIELD_PERCENT, fromSkillTier(3, 50));
        CraftYieldRule linen = rule("linen", "tailoring", Set.of("linen"), Set.of(), Set.of(),
                YieldEffect.YIELD_FLAT, fromSkillTier(3, 1));

        assertEquals(1, CraftYieldCalculator.yields(List.of(perTier), craft(Set.of("bulk_goods"), "smithy")).size(),
                "tier 3 in metalworking reaches the row");
        assertEquals(List.of(), CraftYieldCalculator.yields(List.of(linen), craft(Set.of("linen"), "loom")),
                "tier 1 in tailoring doesn't, whatever the overall tier");
    }

    @Test
    void tableTypesLimitTheBenches() {
        CraftYieldRule onlySmithies = rule("smithy-only", "metalworking", Set.of("bulk_goods"), Set.of(), Set.of("smithy"),
                YieldEffect.YIELD_FLAT, fixed(1));

        assertEquals(1, CraftYieldCalculator.yields(List.of(onlySmithies), craft(Set.of("bulk_goods"), "smithy")).size());
        assertEquals(0, CraftYieldCalculator.yields(List.of(onlySmithies), craft(Set.of("bulk_goods"), "anvil")).size());
    }

    @Test
    void anOutputTagRuleAppliesToAnyRecipeAndLeavesTheFilterToTheResults() {
        CraftYieldRule lessWaste = rule("waste", "farming", Set.of(), Set.of("undesirable"), Set.of(),
                YieldEffect.WEIGHT_FACTOR, fixed(0.5));

        List<YieldRequest> rolls = CraftYieldCalculator.rolls(List.of(lessWaste), craft(Set.of(), "loom"));

        assertEquals(1, rolls.size());
        assertEquals(Set.of("undesirable"), rolls.get(0).rule().outputTags());
    }

    @Test
    void yieldsAndRollsAreAskedForSeparately() {
        CraftYieldRule both = new CraftYieldRule("both", "metalworking", Set.of("bulk_goods"), Set.of("good"), Set.of(),
                Map.of(YieldEffect.YIELD_FLAT, fixed(1), YieldEffect.WEIGHT_FACTOR, fixed(2), YieldEffect.ROLLS, fixed(1)));
        CraftYieldCalculator.Craft craft = craft(Set.of("bulk_goods"), "smithy");

        assertEquals(List.of(YieldEffect.YIELD_FLAT),
                CraftYieldCalculator.yields(List.of(both), craft).stream().map(YieldRequest::effect).toList());
        assertEquals(List.of(YieldEffect.WEIGHT_FACTOR, YieldEffect.ROLLS),
                CraftYieldCalculator.rolls(List.of(both), craft).stream().map(YieldRequest::effect).toList());
    }

    @Test
    void valuesThatChangeNothingAskForNothing() {
        CraftYieldRule neutral = new CraftYieldRule("neutral", "metalworking", Set.of("bulk_goods"), Set.of("x"), Set.of(),
                Map.of(YieldEffect.YIELD_PERCENT, fixed(0), YieldEffect.YIELD_MULTIPLY, fixed(1),
                        YieldEffect.WEIGHT_FACTOR, fixed(1), YieldEffect.ROLLS, fixed(0.7)));
        CraftYieldCalculator.Craft craft = craft(Set.of("bulk_goods"), "smithy");

        assertEquals(List.of(), CraftYieldCalculator.yields(List.of(neutral), craft));
        assertEquals(List.of(), CraftYieldCalculator.rolls(List.of(neutral), craft), "0.7 rolls is cut to 0");
    }

    @Test
    void formulaResultsAreKeptWithinWhatSkysongCraftingAccepts() {
        CraftYieldRule negativeFactor = rule("neg", "metalworking", Set.of("bulk_goods"), Set.of(), Set.of(),
                YieldEffect.YIELD_MULTIPLY, fixed(-2));

        assertEquals(0, CraftYieldCalculator.yields(List.of(negativeFactor), craft(Set.of("bulk_goods"), "smithy"))
                .get(0).value());
    }

    @Test
    void rulesThatWouldTouchEveryRecipeCannotBeMade() {
        assertThrows(IllegalArgumentException.class, () -> rule("all", "metalworking", Set.of(), Set.of(), Set.of(),
                YieldEffect.YIELD_PERCENT, fixed(50)));
        assertThrows(IllegalArgumentException.class, () -> new CraftYieldRule("none", "metalworking", Set.of("a"),
                Set.of(), Set.of(), Map.of()));
        assertThrows(IllegalArgumentException.class, () -> rule("weight", "farming", Set.of("a"), Set.of(), Set.of(),
                YieldEffect.WEIGHT_FACTOR, fixed(0.5)));
    }
}
