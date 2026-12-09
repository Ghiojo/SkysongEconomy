package org.skysongdev.skysongEconomy.business.module;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.business.BlockPosition;
import org.skysongdev.skysongEconomy.business.Business;
import org.skysongdev.skysongEconomy.business.BusinessService;
import org.skysongdev.skysongEconomy.business.InMemoryBusinessRepository;
import org.skysongdev.skysongEconomy.business.craftyield.CraftScale;
import org.skysongdev.skysongEconomy.business.craftyield.CraftYieldRule;
import org.skysongdev.skysongEconomy.business.craftyield.CraftYieldSettingsParser;
import org.skysongdev.skysongEconomy.business.craftyield.YieldEffect;
import org.skysongdev.skysongEconomy.business.craftyield.YieldValueParser;
import org.skysongdev.skysongEconomy.business.module.effect.ModuleEffect;
import org.skysongdev.skysongEconomy.business.module.effect.ModuleEffectParsers;
import org.skysongdev.skysongEconomy.business.tier.BusinessTiers;
import org.skysongdev.skysongEconomy.business.tier.TierSettings;
import org.skysongdev.skysongEconomy.business.type.BusinessType;
import org.skysongdev.skysongEconomy.business.type.BusinessTypeRegistry;
import org.skysongdev.skysongEconomy.character.CharacterRef;
import org.skysongdev.skysongEconomy.character.SkillCatalog;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.FileRegistry;
import org.skysongdev.skysongEconomy.config.YamlFiles;

import java.io.StringReader;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A module's craft-yield effect gives the business that picked it a craft yield rule for the picked skill. */
class ModuleCraftYieldsTest {
    private static final SkillCatalog SKILLS = Set.of("metalworking", "tailoring")::contains;
    private static final String CONFIG = """
            skills:
              metalworking:
                picks: 2
                modules: [master_nailsmith]
              tailoring:
                picks: 1
                modules: [master_nailsmith]
            """;
    private static final String NAILSMITH = """
            name: Master Nailsmith
            max-picks: 2
            effects:
              - type: craft-yield
                recipe-tags: [nails]
                table-types: [anvil]
                yield-percent: "5 * {skill-tier}"
            """;

    private final List<String> warnings = new ArrayList<>();
    private final ModuleEffectParsers effects = ModuleEffectParsers.basic().withoutNpcEffects()
            .withCraftYields(new CraftYieldSettingsParser(SKILLS, new YieldValueParser(4), warnings::add));
    private BusinessService businesses;
    private BusinessModules modules;
    private Business smithy;

    @BeforeEach
    void setUp() {
        businesses = new BusinessService(
                new BusinessTypeRegistry(List.of(new BusinessType("crafting", "Crafting", Set.of("metalworking", "tailoring"), false))),
                new BusinessTiers(IntStream.rangeClosed(1, 5).mapToObj(tier -> new TierSettings(tier, tier)).toList()),
                new InMemoryBusinessRepository(), Clock.systemUTC());
        Module nailsmith = module(NAILSMITH);
        ModuleSettings settings = new ModuleSettingsParser(SKILLS, warnings::add)
                .parse(YamlFiles.parse(ModuleSettingsParser.FILE, new StringReader(CONFIG)), new FileRegistry<>(List.of(nailsmith)));
        modules = new BusinessModules(settings, businesses, new InMemoryModulePickRepository(), BusinessModuleEvents.NONE, Clock.systemUTC(), warnings::add);
        businesses.addListener(modules);
        smithy = businesses.create("smithy", "crafting", new CharacterRef(UUID.randomUUID(), "Smith"),
                new BlockPosition("world", 0, 64, 0));
        businesses.setTier(smithy, 4);
        businesses.pick(smithy, "metalworking");
        businesses.pick(smithy, "metalworking");
        businesses.pick(smithy, "metalworking");
        businesses.pick(smithy, "tailoring");
    }

    private Module module(String yaml) {
        return new ModuleParser(effects, warnings::add).parse("master_nailsmith",
                YamlFiles.parse("modules/master_nailsmith.yml", new StringReader(yaml)));
    }

    @Test
    void theEffectIsReadLikeACraftYieldRuleWithoutSkill() {
        ModuleEffect.CraftYield effect = module(NAILSMITH).effects(ModuleEffect.CraftYield.class).get(0);

        assertEquals(Set.of("nails"), effect.recipeTags());
        assertEquals(Set.of("anvil"), effect.tableTypes());
        assertEquals(Set.of(YieldEffect.YIELD_PERCENT), effect.effects().keySet());
        assertEquals(List.of(), warnings);
    }

    @Test
    void eachPickGivesARuleForTheSkillItWasPickedFor() {
        modules.pick(smithy, "metalworking", "master_nailsmith");
        modules.pick(smithy, "tailoring", "master_nailsmith");

        List<CraftYieldRule> rules = new ModuleCraftYields(modules).apply(smithy);

        assertEquals(List.of("metalworking", "tailoring"), rules.stream().map(CraftYieldRule::skill).toList());
        assertEquals(List.of("module:master_nailsmith", "module:master_nailsmith"), rules.stream().map(CraftYieldRule::id).toList());
        assertEquals(OptionalDouble.of(15), rules.get(0).effects().get(YieldEffect.YIELD_PERCENT).at(new CraftScale(3, 4, 0)));
    }

    @Test
    void aBusinessWithoutTheModuleGetsNoRules() {
        assertEquals(List.of(), new ModuleCraftYields(modules).apply(smithy));
    }

    @Test
    void theEffectCannotNameASkillAndKeepsTheRuleChecks() {
        assertEquals("modules/master_nailsmith.yml: effects[0].skill can't be set here: a module's craft-yield follows"
                + " the skill the module was picked for", assertThrows(ConfigException.class, () -> module("""
                name: Bad
                effects:
                  - {type: craft-yield, skill: tailoring, recipe-tags: [nails], yield-flat: 1}
                """)).getMessage());
        assertThrows(ConfigException.class, () -> module("""
                name: Everything
                effects:
                  - {type: craft-yield, yield-flat: 1}
                """), "a module effect can't change every recipe either");
    }
}
