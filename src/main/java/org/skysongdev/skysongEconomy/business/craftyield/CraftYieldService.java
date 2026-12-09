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
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.TreeSet;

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
        if (!current.enabled() || current.rules().isEmpty()) {
            return Optional.empty();
        }
        Optional<Business> found = benches.at(craft.bench()).flatMap(link -> businesses.find(link.businessId()));
        Optional<CharacterRef> crafter = characters.active(craft.player());
        if (found.isEmpty() || crafter.isEmpty() || !found.get().isMember(crafter.get())) {
            return Optional.empty();
        }
        Business business = found.get();
        CraftYieldCalculator.Craft input = new CraftYieldCalculator.Craft(craft.recipeTags(), craft.benchType(),
                skill -> scale(business, crafter.get(), skill));
        List<YieldRequest> requests = rolls
                ? CraftYieldCalculator.rolls(current.rules(), input)
                : CraftYieldCalculator.yields(current.rules(), input);
        return requests.isEmpty() ? Optional.empty() : Optional.of(new Bonuses(business, requests));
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
