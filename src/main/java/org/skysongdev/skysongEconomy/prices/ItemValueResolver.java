package org.skysongdev.skysongEconomy.prices;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Works out base values from a set of price database expressions, for one evaluation.
 * <p>
 * Each item is worked out at most once: its value, or the reason it can't be worked out, is
 * remembered, so an item that a thousand others use costs the same as one that nobody uses. It
 * also guards against loops in data edited by hand. Base values have no {@code {base}}.
 * <p>
 * Not thread-safe. It reads the map it is given on every call, so use a copy when the map can
 * change on another thread.
 */
public final class ItemValueResolver implements PriceContext {
    private final Map<String, PriceExpression> expressions;
    private final Map<String, BigDecimal> known = new HashMap<>();
    private final Map<String, PriceException> failed = new HashMap<>();
    private final Deque<String> inProgress = new ArrayDeque<>();

    /**
     * @param expressions every item's base value expression, by lower-case material id
     */
    public ItemValueResolver(Map<String, PriceExpression> expressions) {
        this.expressions = Objects.requireNonNull(expressions, "expressions");
    }

    @Override
    public BigDecimal base() {
        throw new PriceException("prices.no-base", Map.of());
    }

    /**
     * @throws PriceException {@code prices.unknown-item} when the item has no base value, or the
     *                        reason its value can't be worked out, such as a loop
     */
    @Override
    public BigDecimal item(String materialId) {
        String id = materialId.strip().toLowerCase(Locale.ROOT);
        BigDecimal value = known.get(id);
        if (value != null) {
            return value;
        }
        PriceException failure = failed.get(id);
        if (failure != null) {
            throw failure;
        }
        PriceExpression expression = expressions.get(id);
        if (expression == null) {
            throw new PriceException("prices.unknown-item", Map.of("material", id));
        }
        if (inProgress.contains(id)) {
            throw new PriceException("prices.loop", Map.of("path", String.join(" -> ", inProgress) + " -> " + id));
        }
        inProgress.addLast(id);
        try {
            value = expression.evaluate(this);
        } catch (PriceException e) {
            failed.put(id, e);
            throw e;
        } finally {
            // Taken off even when the expression throws, so later items don't report a loop that isn't there.
            inProgress.removeLast();
        }
        known.put(id, value);
        return value;
    }
}
