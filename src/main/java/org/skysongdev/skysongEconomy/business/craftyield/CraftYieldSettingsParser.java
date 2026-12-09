package org.skysongdev.skysongEconomy.business.craftyield;

import org.skysongdev.skysongEconomy.character.SkillCatalog;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.ConfigSection;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Reads {@code businesses/craft-yields.yml}:
 * <pre>{@code
 * enabled: true
 * label: "<gold><business></gold> <gray>(<skill> T<skill-tier>)"
 * rules:
 *   bulk-smithing:
 *     skill: metalworking
 *     recipe-tags: [bulk_goods]
 *     table-types: [smithy]
 *     yield-percent: "10 * ({skill-tier} - 1)"
 *   less-flax-waste:
 *     skill: farming
 *     output-tags: [undesirable]
 *     weight-factor: {by: skill-tier, 2: 0.8, 3: 0.6, 5: 0.4}
 * }</pre>
 * A broken rule is skipped with a warning naming it, so one mistake doesn't take every bonus away.
 */
public final class CraftYieldSettingsParser {
    /** File name used in error messages and when loading. */
    public static final String FILE = "businesses/craft-yields.yml";
    /** SkysongCrafting's tag syntax: lowercase {@code a-z 0-9 _ - .}, optionally {@code namespace:} first. */
    static final Pattern TAG = Pattern.compile("([a-z0-9_.\\-]+:)?[a-z0-9_.\\-]+");

    private final SkillCatalog skills;
    private final YieldValueParser values;
    private final Consumer<String> warnings;

    /**
     * @param skills   the SkysongStats skills, to check each rule's skill
     * @param values   reads the rules' numbers
     * @param warnings told about every rule that was skipped, and why
     */
    public CraftYieldSettingsParser(SkillCatalog skills, YieldValueParser values, Consumer<String> warnings) {
        this.skills = Objects.requireNonNull(skills, "skills");
        this.values = Objects.requireNonNull(values, "values");
        this.warnings = Objects.requireNonNull(warnings, "warnings");
    }

    /**
     * @throws ConfigException when {@code enabled} or {@code label} is wrong, or {@code rules} isn't a
     *                         map of rules; a broken rule only warns
     */
    public CraftYieldSettings parse(ConfigSection root) {
        boolean enabled = root.bool("enabled", true);
        String label = root.string("label", CraftYieldSettings.DEFAULT_LABEL);
        List<CraftYieldRule> rules = new ArrayList<>();
        if (root.contains("rules")) {
            ConfigSection section = root.section("rules");
            for (String id : section.keys()) {
                try {
                    ConfigSection rule = section.section(id);
                    rules.add(rule(id, skill(rule), rule));
                } catch (ConfigException e) {
                    warnings.accept(e.getMessage() + "; the rule was skipped");
                }
            }
        }
        return new CraftYieldSettings(enabled, label, rules);
    }

    /**
     * Reads everything a rule says but its skill. Module effects use it too, with the skill the module
     * was picked for.
     *
     * @param id      the rule's id
     * @param skill   the skill it follows, already checked
     * @param section the rule's section
     * @throws ConfigException when anything in it is wrong
     */
    public CraftYieldRule rule(String id, String skill, ConfigSection section) {
        Set<String> recipeTags = tags(section, "recipe-tags");
        Set<String> outputTags = tags(section, "output-tags");
        Set<String> tableTypes = new LinkedHashSet<>(section.strings("table-types"));
        Map<YieldEffect, YieldValue> effects = new EnumMap<>(YieldEffect.class);
        for (YieldEffect effect : YieldEffect.values()) {
            values.read(section, effect.key(), effect.range()).ifPresent(value -> effects.put(effect, value));
        }
        if (recipeTags.isEmpty() && outputTags.isEmpty()) {
            throw section.error("recipe-tags", "or output-tags must name the tags it applies to, so a rule can never"
                    + " change every recipe");
        }
        if (effects.isEmpty()) {
            throw section.error("yield-percent", "yield-flat, yield-multiply, weight-factor or rolls must say what it changes");
        }
        if (effects.containsKey(YieldEffect.WEIGHT_FACTOR) && outputTags.isEmpty()) {
            throw section.error("weight-factor", "needs output-tags: it changes the chance of the entries with those tags");
        }
        return new CraftYieldRule(id, skill, recipeTags, outputTags, tableTypes, effects);
    }

    private String skill(ConfigSection rule) {
        String skill = rule.requireString("skill").strip().toLowerCase(Locale.ROOT);
        if (!skills.exists(skill)) {
            throw rule.error("skill", "has no SkysongStats skill '" + skill + "'");
        }
        return skill;
    }

    private static Set<String> tags(ConfigSection section, String key) {
        Set<String> tags = new LinkedHashSet<>();
        for (String written : section.strings(key)) {
            String tag = written.strip();
            if (!TAG.matcher(tag).matches()) {
                throw section.error(key, "has '" + tag + "', which isn't a SkysongCrafting tag: tags are lowercase"
                        + " a-z 0-9 _ - . with an optional namespace: prefix");
            }
            tags.add(tag);
        }
        return tags;
    }
}
