package org.skysongdev.skysongEconomy.prices;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ItemValueResolverTest {
    private static ItemValueResolver resolver(Map<String, String> texts) {
        Map<String, PriceExpression> expressions = new HashMap<>();
        texts.forEach((id, text) -> expressions.put(id, PriceExpression.parse(text)));
        return new ItemValueResolver(expressions);
    }

    private static String refusal(ItemValueResolver values, String materialId) {
        return assertThrows(PriceException.class, () -> values.item(materialId)).messageKey();
    }

    @Test
    void worksOutItemsThatFollowOtherItems() {
        ItemValueResolver values = resolver(Map.of("ore", "4", "ingot", "{item:ore} * 2 + 0.5"));
        assertEquals(0, new BigDecimal("8.5").compareTo(values.item("ingot")));
        assertEquals(0, new BigDecimal("4").compareTo(values.item(" ORE ")));
    }

    @Test
    void anErrorDoesNotLeaveAFalseLoopBehind() {
        ItemValueResolver values = resolver(Map.of(
                "broken", "1 / 0",
                "sword", "{item:broken} + 1",
                "shield", "{item:sword} * 2"));
        assertEquals("prices.division-by-zero", refusal(values, "shield"));
        // Before the fix, sword and broken stayed "in progress" and these reported prices.loop.
        assertEquals("prices.division-by-zero", refusal(values, "sword"));
        assertEquals("prices.division-by-zero", refusal(values, "broken"));
    }

    @Test
    void remembersFailuresSoTheyAreWorkedOutOnce() {
        ItemValueResolver values = resolver(Map.of("broken", "1 / 0"));
        PriceException first = assertThrows(PriceException.class, () -> values.item("broken"));
        assertSame(first, assertThrows(PriceException.class, () -> values.item("broken")));
    }

    @Test
    void reportsMissingItemsAndRealLoops() {
        ItemValueResolver values = resolver(Map.of("a", "{item:b}", "b", "{item:a}", "c", "{item:nothing}"));
        assertEquals("prices.unknown-item", refusal(values, "c"));
        assertEquals("prices.loop", refusal(values, "a"));
        assertThrows(PriceException.class, () -> values.base());
    }
}
