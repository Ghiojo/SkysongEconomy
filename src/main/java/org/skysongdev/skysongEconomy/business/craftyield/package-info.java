/**
 * Craft yield bonuses: what a business gets on crafts made on its SkysongCrafting benches,
 * read from {@code businesses/craft-yields.yml}.
 * <p>
 * Bonuses reward a business for investing in one crafting skill. Each rule follows the business's
 * tier in its skill (how many of its skill picks are that skill, see
 * {@link org.skysongdev.skysongEconomy.business.craftyield.CraftScale}), and only touches recipes or
 * output entries that carry the tags it names, so untagged recipes never change.
 * <p>
 * This package has no server dependencies, so all of it is unit tested. It works out what to ask
 * SkysongCrafting for ({@link org.skysongdev.skysongEconomy.business.craftyield.CraftYieldCalculator});
 * the listeners in {@code integration.skysongcrafting} pass that on as SkysongCrafting modifiers.
 */
package org.skysongdev.skysongEconomy.business.craftyield;
