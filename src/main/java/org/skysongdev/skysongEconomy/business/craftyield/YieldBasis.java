package org.skysongdev.skysongEconomy.business.craftyield;

import org.skysongdev.skysongEconomy.business.scale.Basis;

import java.util.Optional;

/**
 * Which number a craft yield value follows. {@link #SKILL_TIER} is the main one: the whole point
 * of craft yield bonuses is rewarding a business for investing in one skill.
 */
public enum YieldBasis {
    /** The business's tier in the rule's skill: how many of its skill picks are that skill, 0 to 5. */
    SKILL_TIER("skill-tier"),
    /** The business's overall tier, 1 to 5. An option for the odd rule that needs it. */
    BUSINESS_TIER("business-tier"),
    /**
     * The crafting character's own level in the rule's skill, as a number: 0 for the first level of
     * SkysongStats' {@code skills.yml}, 1 for the next, and so on. An option for the odd rule that
     * needs it.
     */
    PLAYER_SKILL("player-skill");

    private final String key;

    YieldBasis(String key) {
        this.key = key;
    }

    /** @return the name used in tables ({@code by: skill-tier}) and formulas ({@code {skill-tier}}) */
    public String key() {
        return key;
    }

    /**
     * Reads a basis as written in {@code craft-yields.yml}, ignoring case. The older names
     * {@code level} and {@code tier} are accepted too, as everywhere else.
     *
     * @return the basis, empty when the text names none
     */
    public static Optional<YieldBasis> fromKey(String written) {
        String key = written.strip();
        if (PLAYER_SKILL.key.equalsIgnoreCase(key)) {
            return Optional.of(PLAYER_SKILL);
        }
        return Basis.fromKey(key).map(basis -> basis == Basis.LEVEL ? SKILL_TIER : BUSINESS_TIER);
    }
}
