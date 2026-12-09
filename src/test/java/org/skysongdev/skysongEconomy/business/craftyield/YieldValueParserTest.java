package org.skysongdev.skysongEconomy.business.craftyield;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.ConfigSection;
import org.skysongdev.skysongEconomy.config.YamlFiles;

import java.io.StringReader;
import java.util.Optional;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class YieldValueParserTest {
    private static final YieldValueParser PARSER = new YieldValueParser(4);

    private static Optional<YieldValue> read(String yaml, YieldValueParser.Range range) {
        ConfigSection root = YamlFiles.parse("craft-yields.yml", new StringReader(yaml));
        return PARSER.read(root, "value", range);
    }

    private static YieldValue value(String yaml) {
        return read(yaml, YieldValueParser.Range.ANY).orElseThrow();
    }

    private static String error(String yaml, YieldValueParser.Range range) {
        return assertThrows(ConfigException.class, () -> read(yaml, range)).getMessage();
    }

    private static CraftScale skillTier(int tier) {
        return new CraftScale(tier, 5, 0);
    }

    @Test
    void aNumberIsTheSameEverywhereAndMayHaveDecimalsOrBeNegative() {
        assertEquals(OptionalDouble.of(25), value("value: 25").at(skillTier(0)));
        assertEquals(OptionalDouble.of(-12.5), value("value: -12.5").at(skillTier(5)));
    }

    @Test
    void aFormulaFollowsTheSkillTierAndCanBeIncremental() {
        YieldValue perTierAfterFirst = value("value: \"10 * ({skill-tier} - 1)\"");

        assertEquals(OptionalDouble.of(0), perTierAfterFirst.at(skillTier(1)));
        assertEquals(OptionalDouble.of(20), perTierAfterFirst.at(skillTier(3)));
        assertEquals(OptionalDouble.of(40), perTierAfterFirst.at(skillTier(5)));
    }

    @Test
    void aFormulaMayUseBusinessTierAndPlayerSkillAndTheOlderNames() {
        assertEquals(OptionalDouble.of(32), value("value: \"10 * {skill-tier} + {business-tier} + 2 * {player-skill}\"")
                .at(new CraftScale(2, 4, 4)));
        assertEquals(OptionalDouble.of(24), value("value: \"10 * {level} + {tier}\"").at(new CraftScale(2, 4, 0)));
        assertEquals(OptionalDouble.of(0.5), value("value: \"{skill-tier} / 4\"").at(skillTier(2)), "decimals are kept");
    }

    @Test
    void aTableFollowsSkillTierByDefaultAndGivesNothingBelowItsFirstRow() {
        YieldValue table = value("value: {3: 50, 5: 100}");

        assertInstanceOf(YieldValue.Table.class, table);
        assertEquals(YieldBasis.SKILL_TIER, ((YieldValue.Table) table).basis());
        assertEquals(OptionalDouble.empty(), table.at(skillTier(2)));
        assertEquals(OptionalDouble.of(50), table.at(skillTier(3)));
        assertEquals(OptionalDouble.of(50), table.at(skillTier(4)));
        assertEquals(OptionalDouble.of(100), table.at(skillTier(5)));
    }

    @Test
    void aTableMayFollowBusinessTierOrPlayerSkill() {
        assertEquals(OptionalDouble.of(1), value("value: {by: business-tier, 4: 1}").at(new CraftScale(0, 4, 0)));
        assertEquals(OptionalDouble.of(2), value("value: {by: player-skill, 0: 1, 3: 2}").at(new CraftScale(0, 1, 3)));
        assertEquals(OptionalDouble.of(1), value("value: {by: player-skill, 0: 1, 3: 2}").at(new CraftScale(0, 1, 0)));
    }

    @Test
    void aMissingKeyIsEmpty() {
        assertEquals(Optional.empty(), read("other: 1", YieldValueParser.Range.ANY));
    }

    @Test
    void explainsWhatIsWrongNamingTheKey() {
        assertEquals("craft-yields.yml: value must be a number, 0 or more",
                error("value: -1", YieldValueParser.Range.NOT_NEGATIVE));
        assertEquals("craft-yields.yml: value.3 must be a number, 0 or more",
                error("value: {3: -0.5}", YieldValueParser.Range.NOT_NEGATIVE));
        assertEquals("craft-yields.yml: value isn't a valid value: '{tier} + {picks}' has {picks}: use {skill-tier},"
                + " {business-tier} or {player-skill}", error("value: \"{tier} + {picks}\"", YieldValueParser.Range.ANY));
        assertEquals("craft-yields.yml: value isn't a valid value: '10 / ({skill-tier} - 2)' divides by zero at skill"
                + " tier 2, business tier 1, player skill 0", error("value: \"10 / ({skill-tier} - 2)\"", YieldValueParser.Range.ANY));
        assertEquals("craft-yields.yml: value isn't a valid value: '1 / ({player-skill} - 4)' divides by zero at skill"
                + " tier 0, business tier 1, player skill 4", error("value: \"1 / ({player-skill} - 4)\"", YieldValueParser.Range.ANY));
        assertEquals("craft-yields.yml: value.by must be skill-tier, business-tier or player-skill, not 'picks'",
                error("value: {by: picks, 1: 1}", YieldValueParser.Range.ANY));
        assertEquals("craft-yields.yml: value.x isn't a row: rows are whole numbers, 0 or more",
                error("value: {x: 1}", YieldValueParser.Range.ANY));
        assertEquals("craft-yields.yml: value needs at least one row, like 3: 50",
                error("value: {by: skill-tier}", YieldValueParser.Range.ANY));
        assertEquals("craft-yields.yml: value must be a number, a formula like \"10 * {skill-tier}\", or a table like"
                + " {by: skill-tier, 3: 50}", error("value: [1, 2]", YieldValueParser.Range.ANY));
    }

    @Test
    void basisNamesIncludeTheOlderOnes() {
        assertEquals(Optional.of(YieldBasis.SKILL_TIER), YieldBasis.fromKey("level"));
        assertEquals(Optional.of(YieldBasis.BUSINESS_TIER), YieldBasis.fromKey("Tier"));
        assertEquals(Optional.of(YieldBasis.PLAYER_SKILL), YieldBasis.fromKey(" player-skill "));
        assertEquals(Optional.empty(), YieldBasis.fromKey("xp"));
    }

    @Test
    void scalesRefuseNumbersTheyCannotHave() {
        assertThrows(IllegalArgumentException.class, () -> new CraftScale(-1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new CraftScale(0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new CraftScale(0, 6, 0));
        assertThrows(IllegalArgumentException.class, () -> new CraftScale(0, 1, -1));
    }
}
