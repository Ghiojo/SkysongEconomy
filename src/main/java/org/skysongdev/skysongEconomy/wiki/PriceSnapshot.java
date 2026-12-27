package org.skysongdev.skysongEconomy.wiki;

import org.skysongdev.skysongEconomy.prices.ItemValueResolver;
import org.skysongdev.skysongEconomy.prices.PriceDatabase;
import org.skysongdev.skysongEconomy.prices.PriceException;
import org.skysongdev.skysongEconomy.prices.PriceExpression;
import org.skysongdev.skysongEconomy.prices.PriceSettings;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * A copy of the price database taken on the main thread, to work every value out on another.
 * <p>
 * Taking it only copies the expressions, which are immutable, so it is quick even with tens of
 * thousands of items. Working the values out is the slow part, and is safe on any thread.
 */
public final class PriceSnapshot {
    private final Map<String, PriceExpression> expressions;
    private final PriceSettings settings;

    /**
     * @param expressions every item's base value expression, by lower-case material id; copied
     * @param settings    how many decimals prices keep
     */
    public PriceSnapshot(Map<String, PriceExpression> expressions, PriceSettings settings) {
        this.expressions = Map.copyOf(expressions);
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /** Copies the database as it is now. Call it on the main thread, like every database call. */
    public static PriceSnapshot of(PriceDatabase prices, PriceSettings settings) {
        return new PriceSnapshot(prices.all(), settings);
    }

    /** @return how many items have a base value, whether or not it can be worked out */
    public int size() {
        return expressions.size();
    }

    /**
     * Works every base value out, each item once.
     *
     * @return the values truncated to the configured decimals, as {@code ItemCatalog.baseValue} gives
     *         them, by material id, alphabetically; items whose value can't be worked out are left out
     */
    public SortedMap<String, BigDecimal> values() {
        ItemValueResolver resolver = new ItemValueResolver(expressions);
        SortedMap<String, BigDecimal> values = new TreeMap<>();
        for (String id : expressions.keySet()) {
            try {
                values.put(id, settings.truncate(resolver.item(id)));
            } catch (PriceException e) {
                // Left out: the wiki shows the item's own text instead.
            }
        }
        return Collections.unmodifiableSortedMap(values);
    }
}
