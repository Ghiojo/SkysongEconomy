package org.skysongdev.skysongEconomy.business.craftyield;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.business.BlockPosition;
import org.skysongdev.skysongEconomy.business.Business;
import org.skysongdev.skysongEconomy.business.BusinessService;
import org.skysongdev.skysongEconomy.business.InMemoryBusinessRepository;
import org.skysongdev.skysongEconomy.business.bench.BenchRegistry;
import org.skysongdev.skysongEconomy.business.bench.FakeBenchLookup;
import org.skysongdev.skysongEconomy.business.bench.InMemoryBenchRepository;
import org.skysongdev.skysongEconomy.business.tier.BusinessTiers;
import org.skysongdev.skysongEconomy.business.tier.TierSettings;
import org.skysongdev.skysongEconomy.business.type.BusinessType;
import org.skysongdev.skysongEconomy.business.type.BusinessTypeRegistry;
import org.skysongdev.skysongEconomy.character.CharacterDirectory;
import org.skysongdev.skysongEconomy.character.CharacterRef;
import org.skysongdev.skysongEconomy.character.SkillCatalog;
import org.skysongdev.skysongEconomy.character.SkillLevels;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A business's craft yield bonuses go to its owner and workers, on its benches, following its skill tier. */
class CraftYieldServiceTest {
    private static final BlockPosition ANVIL = new BlockPosition("world", 10, 64, 10);
    private static final BlockPosition LOOSE_ANVIL = new BlockPosition("world", 20, 64, 10);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-09T12:00:00Z"), ZoneOffset.UTC);
    private static final List<String> LEVELS = List.of("unskilled", "novice", "competent", "journeyman", "expert");

    private final UUID ownerPlayer = UUID.randomUUID();
    private final UUID workerPlayer = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final CharacterRef owner = new CharacterRef(ownerPlayer, "Smith");
    private final CharacterRef worker = new CharacterRef(workerPlayer, "Apprentice");
    private final Map<UUID, CharacterRef> active = new HashMap<>();
    private final Map<CharacterRef, String> metalworkingLevel = new HashMap<>();
    private BusinessService businesses;
    private Business smithy;
    private CraftYieldService service;

    private final CharacterDirectory characters = new CharacterDirectory() {
        @Override
        public Optional<CharacterRef> active(UUID player) {
            return Optional.ofNullable(active.get(player));
        }

        @Override
        public List<CharacterRef> all(UUID player) {
            return active(player).stream().toList();
        }

        @Override
        public boolean exists(CharacterRef character) {
            return true;
        }
    };

    private final SkillCatalog skills = new SkillCatalog() {
        @Override
        public boolean exists(String skillId) {
            return true;
        }

        @Override
        public String displayName(String skillId) {
            return "<gray>" + skillId.substring(0, 1).toUpperCase() + skillId.substring(1);
        }
    };

    private final SkillLevels levels = new SkillLevels() {
        @Override
        public List<String> levelIds() {
            return LEVELS;
        }

        @Override
        public Optional<String> levelOf(CharacterRef character, String skillId) {
            return skillId.equals("metalworking") ? Optional.ofNullable(metalworkingLevel.get(character)) : Optional.empty();
        }
    };

    private static final CraftYieldRule PER_TIER = new CraftYieldRule("bulk", "metalworking", Set.of("bulk_goods"),
            Set.of(), Set.of(), Map.of(YieldEffect.YIELD_PERCENT, new YieldValue.Computed(
            org.skysongdev.skysongEconomy.expression.Formula.parse("10 * ({skill-tier} - 1)", written -> written))));

    private static final CraftYieldRule LESS_WASTE = new CraftYieldRule("waste", "metalworking", Set.of(),
            Set.of("undesirable"), Set.of(), Map.of(YieldEffect.WEIGHT_FACTOR,
            new YieldValue.Table(YieldBasis.SKILL_TIER, new TreeMap<>(Map.of(2, 0.5)))));

    @BeforeEach
    void setUp() {
        FakeBenchLookup lookup = new FakeBenchLookup();
        lookup.benches.put(ANVIL, "anvil");
        lookup.benches.put(LOOSE_ANVIL, "anvil");
        businesses = new BusinessService(
                new BusinessTypeRegistry(List.of(new BusinessType("crafting", "Crafting",
                        Set.of("metalworking", "tailoring"), false))),
                new BusinessTiers(IntStream.rangeClosed(1, 5).mapToObj(tier -> new TierSettings(tier, tier)).toList()),
                new InMemoryBusinessRepository(), CLOCK);
        BenchRegistry benches = new BenchRegistry(businesses, new InMemoryBenchRepository(), lookup, CLOCK);
        smithy = businesses.create("smithy", "crafting", owner, new BlockPosition("world", 0, 64, 0));
        businesses.rename(smithy, "<gold>Ironhand Smithy");
        businesses.setTier(smithy, 4);
        businesses.pick(smithy, "metalworking");
        businesses.pick(smithy, "metalworking");
        businesses.pick(smithy, "metalworking");
        businesses.pick(smithy, "tailoring");
        businesses.hire(smithy, worker);
        benches.assign(ANVIL, "smithy", "Staff");
        active.put(ownerPlayer, owner);
        active.put(workerPlayer, worker);
        active.put(stranger, new CharacterRef(stranger, "Passerby"));
        service = new CraftYieldService(new CraftYieldSettings(true, CraftYieldSettings.DEFAULT_LABEL,
                List.of(PER_TIER, LESS_WASTE)), benches, businesses, characters, skills, levels);
    }

    private static CraftYieldService.Craft craft(BlockPosition bench, UUID player, Set<String> tags) {
        return new CraftYieldService.Craft(bench, "anvil", player, tags);
    }

    @Test
    void theOwnerAndWorkersGetTheBonusFollowingTheBusinessTierInTheSkill() {
        for (UUID player : List.of(ownerPlayer, workerPlayer)) {
            CraftYieldService.Bonuses bonuses = service.yields(craft(ANVIL, player, Set.of("bulk_goods"))).orElseThrow();

            assertEquals(smithy, bonuses.business());
            assertEquals(1, bonuses.requests().size());
            assertEquals(20, bonuses.requests().get(0).value(), "three metalworking picks: +10% per tier after the first");
            assertEquals(new CraftScale(3, 4, 0), bonuses.requests().get(0).scale());
        }
    }

    @Test
    void nobodyElseGetsIt() {
        assertEquals(Optional.empty(), service.yields(craft(ANVIL, stranger, Set.of("bulk_goods"))));
        active.put(ownerPlayer, new CharacterRef(ownerPlayer, "Alt"));
        assertEquals(Optional.empty(), service.yields(craft(ANVIL, ownerPlayer, Set.of("bulk_goods"))),
                "the owner playing another character");
        businesses.fire(smithy, worker);
        assertEquals(Optional.empty(), service.yields(craft(ANVIL, workerPlayer, Set.of("bulk_goods"))), "a fired worker");
    }

    @Test
    void onlyOnTheBusinessesBenchesAndOnlyForTaggedRecipes() {
        assertEquals(Optional.empty(), service.yields(craft(LOOSE_ANVIL, ownerPlayer, Set.of("bulk_goods"))));
        assertEquals(Optional.empty(), service.yields(craft(ANVIL, ownerPlayer, Set.of("swords"))));
    }

    @Test
    void rollsAreAskedForSeparately() {
        CraftYieldService.Bonuses rolls = service.rolls(craft(ANVIL, workerPlayer, Set.of())).orElseThrow();

        assertEquals(List.of(YieldEffect.WEIGHT_FACTOR), rolls.requests().stream().map(YieldRequest::effect).toList());
        assertEquals(0.5, rolls.requests().get(0).value());
    }

    @Test
    void theCraftersOwnLevelIsReadForPlayerSkill() {
        metalworkingLevel.put(worker, "journeyman");
        CraftYieldRule byLevel = new CraftYieldRule("by-level", "metalworking", Set.of("bulk_goods"), Set.of(), Set.of(),
                Map.of(YieldEffect.YIELD_FLAT, new YieldValue.Table(YieldBasis.PLAYER_SKILL, new TreeMap<>(Map.of(3, 1.0)))));
        service.replace(new CraftYieldSettings(true, CraftYieldSettings.DEFAULT_LABEL, List.of(byLevel)));

        assertEquals(1, service.yields(craft(ANVIL, workerPlayer, Set.of("bulk_goods"))).orElseThrow().requests().size());
        assertEquals(Optional.empty(), service.yields(craft(ANVIL, ownerPlayer, Set.of("bulk_goods"))),
                "the owner's level can't be read, so it counts as the lowest");
    }

    @Test
    void rulesFromOtherSourcesAddToTheFilesAndFollowTheSameChecks() {
        CraftYieldRule module = new CraftYieldRule("module:nailsmith", "metalworking", Set.of("nails"), Set.of(), Set.of(),
                Map.of(YieldEffect.YIELD_FLAT, new YieldValue.Fixed(1)));
        service.addRuleSource(business -> business == smithy ? List.of(module) : List.of());

        assertEquals(List.of("module:nailsmith"), service.yields(craft(ANVIL, workerPlayer, Set.of("nails"))).orElseThrow()
                .requests().stream().map(request -> request.rule().id()).toList());
        assertEquals(List.of("bulk", "waste", "module:nailsmith"),
                service.rulesOf(smithy).stream().map(CraftYieldRule::id).toList());
        assertEquals(Optional.empty(), service.yields(craft(ANVIL, stranger, Set.of("nails"))));
    }

    @Test
    void nowShowsWhatEachRuleGivesTheBusiness() {
        CraftYieldRule byLevel = new CraftYieldRule("by-level", "tailoring", Set.of("linen"), Set.of(), Set.of(),
                Map.of(YieldEffect.YIELD_FLAT, new YieldValue.Table(YieldBasis.PLAYER_SKILL, new TreeMap<>(Map.of(3, 1.0)))));
        service.replace(new CraftYieldSettings(true, CraftYieldSettings.DEFAULT_LABEL, List.of(PER_TIER, LESS_WASTE, byLevel)));

        List<CraftYieldService.RuleNow> now = service.now(smithy);

        assertEquals(List.of("bulk", "waste", "by-level"), now.stream().map(rule -> rule.rule().id()).toList());
        assertEquals(Map.of(YieldEffect.YIELD_PERCENT, 20.0), now.get(0).values());
        assertEquals(3, now.get(0).skillTier());
        assertEquals(Map.of(YieldEffect.WEIGHT_FACTOR, 0.5), now.get(1).values());
        assertEquals(Map.of(), now.get(2).values(), "nothing at the lowest crafter level");
        assertTrue(now.get(2).followsCrafter());
        assertEquals(1, now.get(2).skillTier());
    }

    @Test
    void turnedOffMeansNoBonuses() {
        service.replace(new CraftYieldSettings(false, CraftYieldSettings.DEFAULT_LABEL, List.of(PER_TIER)));

        assertEquals(Optional.empty(), service.yields(craft(ANVIL, ownerPlayer, Set.of("bulk_goods"))));
    }

    @Test
    void theLabelNamesTheBusinessTheSkillAndItsTier() {
        YieldRequest request = service.yields(craft(ANVIL, ownerPlayer, Set.of("bulk_goods"))).orElseThrow().requests().get(0);

        assertEquals("<gold><gold>Ironhand Smithy</gold> <gray>(<gray>Metalworking T3)", service.label(smithy, request));
    }

    @Test
    void warnsAboutTagsSkysongCraftingDoesNotKnow() {
        List<String> warnings = service.unknownTags(Set.of("bulk_goods"));

        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("rule waste names tags no SkysongCrafting recipe or output has yet: undesirable"),
                warnings.get(0));
        assertEquals(List.of(), service.unknownTags(Set.of("bulk_goods", "undesirable")));
    }
}
