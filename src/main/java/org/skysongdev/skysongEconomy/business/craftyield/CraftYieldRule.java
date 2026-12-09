package org.skysongdev.skysongEconomy.business.craftyield;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * One rule of {@code craft-yields.yml}: on which crafts it applies, which skill's business tier it
 * follows, and what it changes.
 * <p>
 * A rule names recipe tags, output tags or both, so it can never touch every recipe: with recipe
 * tags it only applies to recipes having at least one of them; with output tags it only changes the
 * results (or random entries) having at least one of them.
 *
 * @param id         the rule's key in the file, or {@code module:<module id>} for a module effect
 * @param skill      the SkysongStats skill whose business tier (and player level) it follows
 * @param recipeTags the recipe needs at least one of these; empty for any recipe
 * @param outputTags only results with at least one of these change; empty for every result
 * @param tableTypes only on these SkysongCrafting bench types; empty for any bench
 * @param effects    what it changes; not empty
 */
public record CraftYieldRule(String id, String skill, Set<String> recipeTags, Set<String> outputTags,
                             Set<String> tableTypes, Map<YieldEffect, YieldValue> effects) {
    /**
     * @throws IllegalArgumentException when the rule names no tags, has no effect, or changes rolls by
     *                                  weight without output tags
     */
    public CraftYieldRule {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(skill, "skill");
        recipeTags = Set.copyOf(recipeTags);
        outputTags = Set.copyOf(outputTags);
        tableTypes = Set.copyOf(tableTypes);
        if (recipeTags.isEmpty() && outputTags.isEmpty()) {
            throw new IllegalArgumentException("A rule needs recipe-tags or output-tags, so it can't change every recipe");
        }
        if (effects.isEmpty()) {
            throw new IllegalArgumentException("A rule needs at least one effect");
        }
        if (effects.containsKey(YieldEffect.WEIGHT_FACTOR) && outputTags.isEmpty()) {
            throw new IllegalArgumentException("weight-factor needs output-tags: it changes the chance of tagged entries");
        }
        effects = Collections.unmodifiableMap(new EnumMap<>(effects));
    }

    /**
     * @param recipeTagsOfCraft the crafted recipe's tags, groups included
     * @param benchType         the bench's SkysongCrafting type id
     * @return whether the rule applies to that craft (before looking at output tags or the business)
     */
    public boolean matches(Set<String> recipeTagsOfCraft, String benchType) {
        if (!tableTypes.isEmpty() && !tableTypes.contains(benchType)) {
            return false;
        }
        return recipeTags.isEmpty() || recipeTags.stream().anyMatch(recipeTagsOfCraft::contains);
    }
}
