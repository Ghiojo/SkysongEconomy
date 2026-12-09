package org.skysongdev.skysongEconomy.business.craftyield;

import org.skysongdev.skysongEconomy.business.BlockPosition;
import org.skysongdev.skysongEconomy.business.Business;
import org.skysongdev.skysongEconomy.business.BusinessService;
import org.skysongdev.skysongEconomy.business.bench.BenchRegistry;
import org.skysongdev.skysongEconomy.character.CharacterDirectory;
import org.skysongdev.skysongEconomy.character.CharacterRef;
import org.skysongdev.skysongEconomy.character.SkillCatalog;
import org.skysongdev.skysongEconomy.character.SkillLevels;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;

/**
 * Which craft yield bonuses a craft on a bench gets: the bench's business's rules, if the crafter's
 * active character owns or works at that business. Only lookups, so it can be asked as often as the
 * craft button is drawn. Use it on the main thread.
 */
public final class CraftYieldService {
    private final BenchRegistry benches;
    private final BusinessService businesses;
    private final CharacterDirectory characters;
    private final SkillCatalog skills;
    private final SkillLevels levels;
    private final List<Function<Business, List<CraftYieldRule>>> ruleSources = new ArrayList<>();
    private volatile CraftYieldSettings settings;

    /**
     * @param settings   the rules in use; {@link #replace} swaps them
     * @param benches    which business each bench belongs to
     * @param businesses the businesses, for their tiers, picks, owner and workers
     * @param characters whose character a player is playing
     * @param skills     skill names, for labels
     * @param levels     the crafter's skill levels, for {@code {player-skill}}
     */
    public CraftYieldService(CraftYieldSettings settings, BenchRegistry benches, BusinessService businesses,
                             CharacterDirectory characters, SkillCatalog skills, SkillLevels levels) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.benches = Objects.requireNonNull(benches, "benches");
        this.businesses = Objects.requireNonNull(businesses, "businesses");
        this.characters = Objects.requireNonNull(characters, "characters");
        this.skills = Objects.requireNonNull(skills, "skills");
        this.levels = Objects.requireNonNull(levels, "levels");
    }

    /** @return the rules in use */
    public CraftYieldSettings settings() {
        return settings;
    }

    /**
     * Adds rules a business has besides the file's, such as from its modules' {@code craft-yield}
     * effects. They apply after the file's rules, and only while bonuses are enabled.
     *
     * @param source the extra rules of a business; asked on every craft, so keep it a lookup
     */
    public void addRuleSource(Function<Business, List<CraftYieldRule>> source) {
        ruleSources.add(Objects.requireNonNull(source, "source"));
    }

    /** Puts new rules in use, such as after the file was read again. */
    public void replace(CraftYieldSettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /**
     * One craft on a bench, as SkysongCrafting reports it.
     *
     * @param bench      the bench's block
     * @param benchType  the bench's SkysongCrafting type id
     * @param player     who is crafting (or looking at the craft button)
     * @param recipeTags the recipe's tags, groups included
     */
    public record Craft(BlockPosition bench, String benchType, UUID player, Set<String> recipeTags) {
        public Craft {
            Objects.requireNonNull(bench, "bench");
            Objects.requireNonNull(benchType, "benchType");
            Objects.requireNonNull(player, "player");
            recipeTags = Set.copyOf(recipeTags);
        }
    }

    /**
     * What a business asks for on one craft.
     *
     * @param business the bench's business
     * @param requests the changes, in rule order; never empty
     */
    public record Bonuses(Business business, List<YieldRequest> requests) {
        public Bonuses {
            Objects.requireNonNull(business, "business");
            requests = List.copyOf(requests);
        }
    }

    /**
     * @return the changes to how much the craft makes; empty when bonuses are off, the bench belongs
     *         to no business, the crafter doesn't own or work there, or no rule applies
     */
    public Optional<Bonuses> yields(Craft craft) {
        return bonuses(craft, false);
    }

    /** @return the changes to how a random output rolls; empty in the same cases as {@link #yields} */
    public Optional<Bonuses> rolls(Craft craft) {
        return bonuses(craft, true);
    }

    private Optional<Bonuses> bonuses(Craft craft, boolean rolls) {
        CraftYieldSettings current = settings;
        if (!current.enabled()) {
            return Optional.empty();
        }
        Optional<Business> found = benches.at(craft.bench()).flatMap(link -> businesses.find(link.businessId()));
        Optional<CharacterRef> crafter = characters.active(craft.player());
        if (found.isEmpty() || crafter.isEmpty() || !found.get().isMember(crafter.get())) {
            return Optional.empty();
        }
        Business business = found.get();
        List<CraftYieldRule> rules = rulesOf(business, current);
        CraftYieldCalculator.Craft input = new CraftYieldCalculator.Craft(craft.recipeTags(), craft.benchType(),
                skill -> scale(business, crafter.get(), skill));
        List<YieldRequest> requests = rolls
                ? CraftYieldCalculator.rolls(rules, input)
                : CraftYieldCalculator.yields(rules, input);
        return requests.isEmpty() ? Optional.empty() : Optional.of(new Bonuses(business, requests));
    }

    /**
     * What one rule gives a business right now, for staff to read.
     *
     * @param rule           the rule
     * @param skillTier      the business's tier in the rule's skill
     * @param values         each effect's value now, leaving out those that change nothing (below a
     *                       table's first row, or neutral); a value that follows the crafter is shown at
     *                       the lowest level
     * @param followsCrafter whether some value also depends on the crafting character's own level
     */
    public record RuleNow(CraftYieldRule rule, int skillTier, Map<YieldEffect, Double> values, boolean followsCrafter) {
        public RuleNow {
            Objects.requireNonNull(rule, "rule");
            EnumMap<YieldEffect, Double> copy = new EnumMap<>(YieldEffect.class);
            copy.putAll(values);
            values = Collections.unmodifiableMap(copy);
        }
    }

    /** @return every rule of the business (the file's, then its modules') with what it gives now, in that order */
    public List<RuleNow> now(Business business) {
        List<RuleNow> rules = new ArrayList<>();
        for (CraftYieldRule rule : rulesOf(business)) {
            CraftScale scale = new CraftScale(business.pickCount(rule.skill()), business.tier(), 0);
            Map<YieldEffect, Double> values = new EnumMap<>(YieldEffect.class);
            boolean followsCrafter = false;
            for (Map.Entry<YieldEffect, YieldValue> entry : rule.effects().entrySet()) {
                followsCrafter |= entry.getValue().followsCrafter();
                OptionalDouble value = entry.getValue().at(scale);
                if (value.isPresent() && value.getAsDouble() != entry.getKey().neutral()) {
                    values.put(entry.getKey(), value.getAsDouble());
                }
            }
            rules.add(new RuleNow(rule, scale.skillTier(), values, followsCrafter));
        }
        return rules;
    }

    /** @return the file's rules, then the business's own (from its modules), in that order */
    public List<CraftYieldRule> rulesOf(Business business) {
        return rulesOf(business, settings);
    }

    private List<CraftYieldRule> rulesOf(Business business, CraftYieldSettings current) {
        if (ruleSources.isEmpty()) {
            return current.rules();
        }
        List<CraftYieldRule> rules = new ArrayList<>(current.rules());
        ruleSources.forEach(source -> rules.addAll(source.apply(business)));
        return rules;
    }

    private CraftScale scale(Business business, CharacterRef crafter, String skill) {
        int playerSkill = levels.levelOf(crafter, skill).map(levels.levelIds()::indexOf).orElse(-1);
        return new CraftScale(business.pickCount(skill), business.tier(), Math.max(0, playerSkill));
    }

    /**
     * @return the label players see next to this change on the craft button: the settings' label with
     *         {@code <business>}, {@code <skill>} and {@code <skill-tier>} filled in, in MiniMessage
     */
    public String label(Business business, YieldRequest request) {
        return settings.label()
                .replace("<business>", business.displayName())
                .replace("<skill>", skills.displayName(request.rule().skill()))
                .replace("<skill-tier>", Integer.toString(request.scale().skillTier()));
    }

    /**
     * @param known every tag SkysongCrafting knows (on a recipe, an output entry or in a group)
     * @return one warning per rule tag SkysongCrafting doesn't know, which no craft has yet
     */
    public List<String> unknownTags(Set<String> known) {
        List<String> warnings = new ArrayList<>();
        for (CraftYieldRule rule : settings.rules()) {
            Set<String> unknown = new TreeSet<>(rule.recipeTags());
            unknown.addAll(rule.outputTags());
            unknown.removeAll(known);
            if (!unknown.isEmpty()) {
                warnings.add(CraftYieldSettingsParser.FILE + ": rule " + rule.id() + " names tags no SkysongCrafting"
                        + " recipe or output has yet: " + String.join(", ", unknown) + ". It applies once one has them.");
            }
        }
        return warnings;
    }
}
