package org.skysongdev.skysongEconomy.business.scale;

import java.util.Locale;
import java.util.Optional;

/**
 * Which of a business's two numbers a table or formula follows. Each has a short name, used by the
 * older config files, and a clearer alias that says whose tier it is; both are accepted everywhere.
 */
public enum Basis {
    /** How many of the business's skill picks are the skill in question: its tier in that skill. */
    LEVEL("skill-tier"),
    /** The business's overall tier. */
    TIER("business-tier");

    private final String alias;

    Basis(String alias) {
        this.alias = alias;
    }

    /** @return the short name used in config files and formulas, {@code level} or {@code tier} */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * @return the clearer name that means the same, {@code skill-tier} for {@link #LEVEL} and
     *         {@code business-tier} for {@link #TIER}
     */
    public String alias() {
        return alias;
    }

    /** @return the basis with that config name or alias, ignoring case and surrounding spaces */
    public static Optional<Basis> fromKey(String key) {
        String written = key.strip();
        for (Basis basis : values()) {
            if (basis.key().equalsIgnoreCase(written) || basis.alias.equalsIgnoreCase(written)) {
                return Optional.of(basis);
            }
        }
        return Optional.empty();
    }
}
