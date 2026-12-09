package org.skysongdev.skysongEconomy.business.craftyield;

import org.skysongdev.skysongEconomy.business.Business;

/**
 * The numbers a craft yield value can follow, for one rule's skill on one craft.
 *
 * @param skillTier    the business's tier in the skill: how many of its skill picks are that skill, 0 or more
 * @param businessTier the business's overall tier, {@link Business#MIN_TIER} to {@link Business#MAX_TIER}
 * @param playerSkill  the crafting character's level in the skill, counted from 0 (the lowest level); 0 when
 *                     it can't be read
 */
public record CraftScale(int skillTier, int businessTier, int playerSkill) {
    /**
     * @throws IllegalArgumentException when a number is out of its range
     */
    public CraftScale {
        if (skillTier < 0) {
            throw new IllegalArgumentException("A skill tier is 0 or more, not " + skillTier);
        }
        if (businessTier < Business.MIN_TIER || businessTier > Business.MAX_TIER) {
            throw new IllegalArgumentException("A business tier is " + Business.MIN_TIER + " to " + Business.MAX_TIER
                    + ", not " + businessTier);
        }
        if (playerSkill < 0) {
            throw new IllegalArgumentException("A player skill level is 0 or more, not " + playerSkill);
        }
    }

    /** @return the number that basis looks at */
    public int value(YieldBasis basis) {
        return switch (basis) {
            case SKILL_TIER -> skillTier;
            case BUSINESS_TIER -> businessTier;
            case PLAYER_SKILL -> playerSkill;
        };
    }
}
