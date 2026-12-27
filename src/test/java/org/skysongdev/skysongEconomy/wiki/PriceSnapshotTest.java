package org.skysongdev.skysongEconomy.wiki;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.prices.PriceExpression;
import org.skysongdev.skysongEconomy.prices.PriceSettings;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PriceSnapshotTest {
    private static PriceSnapshot snapshot(Map<String, String> texts, int decimals) {
        Map<String, PriceExpression> expressions = new HashMap<>();
        texts.forEach((id, text) -> expressions.put(id, PriceExpression.parse(text)));
        return new PriceSnapshot(expressions, new PriceSettings(decimals));
    }

    @Test
    void worksOutTruncatedValuesAndLeavesOutBrokenOnes() {
        PriceSnapshot snapshot = snapshot(Map.of(
                "copper_ore", "4.09",
                "copper_ingot", "{item:copper_ore} * 2",
                "broken", "1 / 0",
                "uses_broken", "{item:broken} + 1",
                "fine_after_broken", "{item:copper_ore} + 1"), 1);
        assertEquals(5, snapshot.size());
        assertEquals(Map.of(
                "copper_ore", new BigDecimal("4.0"),
                "copper_ingot", new BigDecimal("8.1"),
                "fine_after_broken", new BigDecimal("5.0")), snapshot.values());
    }

    @Test
    void doesNotFollowChangesMadeAfterItWasTaken() {
        Map<String, PriceExpression> expressions = new HashMap<>(Map.of("coal", PriceExpression.parse("2")));
        PriceSnapshot snapshot = new PriceSnapshot(expressions, new PriceSettings(1));
        expressions.put("coal", PriceExpression.parse("3"));
        assertEquals(Map.of("coal", new BigDecimal("2.0")), snapshot.values());
    }
}
