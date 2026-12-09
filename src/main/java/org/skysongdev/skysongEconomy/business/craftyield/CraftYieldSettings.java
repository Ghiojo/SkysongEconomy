package org.skysongdev.skysongEconomy.business.craftyield;

import java.util.List;
import java.util.Objects;

/**
 * Everything {@code businesses/craft-yields.yml} says.
 *
 * @param enabled whether businesses get craft yield bonuses at all
 * @param label   what players see next to each change on the craft button, in MiniMessage, with
 *                {@code <business>}, {@code <skill>} and {@code <skill-tier>} to fill in
 * @param rules   the rules that loaded, in file order
 */
public record CraftYieldSettings(boolean enabled, String label, List<CraftYieldRule> rules) {
    /** The label when the file has none. */
    public static final String DEFAULT_LABEL = "<gold><business></gold> <gray>(<skill> T<skill-tier>)";

    /** No bonuses: used when the file is off, or broken beyond one rule. */
    public static final CraftYieldSettings OFF = new CraftYieldSettings(false, DEFAULT_LABEL, List.of());

    public CraftYieldSettings {
        Objects.requireNonNull(label, "label");
        rules = List.copyOf(rules);
    }
}
