package org.skysongdev.skysongEconomy.business.craftyield;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.character.SkillCatalog;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.YamlFiles;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CraftYieldSettingsParserTest {
    private static final SkillCatalog SKILLS = Set.of("metalworking", "tailoring", "farming")::contains;

    private final List<String> warnings = new ArrayList<>();

    private CraftYieldSettings parse(String yaml) {
        return parser().parse(YamlFiles.parse(CraftYieldSettingsParser.FILE, new StringReader(yaml)));
    }

    private CraftYieldSettingsParser parser() {
        return new CraftYieldSettingsParser(SKILLS, new YieldValueParser(4), warnings::add);
    }

    private String skipped(String rule) {
        CraftYieldSettings settings = parse("rules:\n  broken:\n" + rule.indent(4));
        assertEquals(List.of(), settings.rules());
        assertEquals(1, warnings.size(), warnings.toString());
        return warnings.get(0);
    }

    @Test
    void readsEveryKeyOfARule() {
        CraftYieldSettings settings = parse("""
                label: "<red><business>"
                rules:
                  bulk-smithing:
                    skill: Metalworking
                    recipe-tags: [bulk_goods, economy:nails]
                    output-tags: [good]
                    table-types: [smithy, forge]
                    yield-percent: "10 * ({skill-tier} - 1)"
                    yield-flat: 1
                    yield-multiply: 2
                    rolls: {5: 1}
                """);

        assertTrue(settings.enabled());
        assertEquals("<red><business>", settings.label());
        CraftYieldRule rule = settings.rules().get(0);
        assertEquals("bulk-smithing", rule.id());
        assertEquals("metalworking", rule.skill());
        assertEquals(Set.of("bulk_goods", "economy:nails"), rule.recipeTags());
        assertEquals(Set.of("good"), rule.outputTags());
        assertEquals(Set.of("smithy", "forge"), rule.tableTypes());
        assertEquals(Set.of(YieldEffect.YIELD_PERCENT, YieldEffect.YIELD_FLAT, YieldEffect.YIELD_MULTIPLY, YieldEffect.ROLLS),
                rule.effects().keySet());
        assertEquals(OptionalDouble.of(30), rule.effects().get(YieldEffect.YIELD_PERCENT).at(new CraftScale(4, 5, 0)));
        assertEquals(List.of(), warnings);
    }

    @Test
    void anEmptyFileIsOnWithTheDefaultLabelAndNoRules() {
        CraftYieldSettings settings = parse("");

        assertTrue(settings.enabled());
        assertEquals(CraftYieldSettings.DEFAULT_LABEL, settings.label());
        assertEquals(List.of(), settings.rules());
        assertFalse(parse("enabled: false").enabled());
    }

    @Test
    void aBrokenRuleIsSkippedWithAWarningAndTheOthersStay() {
        CraftYieldSettings settings = parse("""
                rules:
                  good:
                    skill: tailoring
                    recipe-tags: [linen]
                    yield-flat: 1
                  bad:
                    skill: juggling
                    recipe-tags: [linen]
                    yield-flat: 1
                """);

        assertEquals(List.of("good"), settings.rules().stream().map(CraftYieldRule::id).toList());
        assertEquals(List.of("businesses/craft-yields.yml: rules.bad.skill has no SkysongStats skill 'juggling';"
                + " the rule was skipped"), warnings);
    }

    @Test
    void aRuleMustNameTagsSoItCanNeverChangeEveryRecipe() {
        assertEquals("businesses/craft-yields.yml: rules.broken.recipe-tags or output-tags must name the tags it applies"
                + " to, so a rule can never change every recipe; the rule was skipped", skipped("""
                skill: metalworking
                yield-percent: 50
                """));
    }

    @Test
    void explainsOtherBrokenRules() {
        assertEquals("businesses/craft-yields.yml: rules.broken.yield-percent yield-flat, yield-multiply, weight-factor"
                + " or rolls must say what it changes; the rule was skipped", skipped("""
                skill: metalworking
                recipe-tags: [nails]
                """));
        warnings.clear();
        assertEquals("businesses/craft-yields.yml: rules.broken.weight-factor needs output-tags: it changes the chance of"
                + " the entries with those tags; the rule was skipped", skipped("""
                skill: farming
                recipe-tags: [flax]
                weight-factor: 0.5
                """));
        warnings.clear();
        assertEquals("businesses/craft-yields.yml: rules.broken.recipe-tags has 'Nails', which isn't a SkysongCrafting"
                + " tag: tags are lowercase a-z 0-9 _ - . with an optional namespace: prefix; the rule was skipped",
                skipped("""
                skill: metalworking
                recipe-tags: [Nails]
                yield-flat: 1
                """));
        warnings.clear();
        assertEquals("businesses/craft-yields.yml: rules.broken.yield-multiply must be a number, 0 or more;"
                + " the rule was skipped", skipped("""
                skill: metalworking
                recipe-tags: [nails]
                yield-multiply: -2
                """));
        warnings.clear();
        assertEquals("businesses/craft-yields.yml: rules.broken.skill is required; the rule was skipped", skipped("""
                recipe-tags: [nails]
                yield-flat: 1
                """));
    }

    @Test
    void aWrongTopLevelKeyStopsTheFile() {
        assertThrows(ConfigException.class, () -> parse("enabled: maybe"));
    }

    @Test
    void theBundledFileLoadsWithoutWarnings() throws IOException {
        try (Reader reader = new InputStreamReader(Objects.requireNonNull(
                getClass().getClassLoader().getResourceAsStream(CraftYieldSettingsParser.FILE)), StandardCharsets.UTF_8)) {
            CraftYieldSettings settings = parser().parse(YamlFiles.parse(CraftYieldSettingsParser.FILE, reader));

            assertTrue(settings.enabled());
            assertEquals(List.of("bulk-smithing", "fine-linen", "less-flax-waste"),
                    settings.rules().stream().map(CraftYieldRule::id).toList());
            assertEquals(List.of(), warnings);
        }
    }
}
