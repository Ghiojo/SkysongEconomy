package org.skysongdev.skysongEconomy.business.craftyield;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.config.YamlFiles;
import org.skysongdev.skysongEconomy.messaging.MessageCatalog;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleTextTest {
    @Test
    void numbersLoseTrailingZerosAndAdditionsGetAPlus() {
        assertEquals("+20", RuleText.number(YieldEffect.YIELD_PERCENT, 20.0));
        assertEquals("-12.5", RuleText.number(YieldEffect.YIELD_PERCENT, -12.5));
        assertEquals("+1", RuleText.number(YieldEffect.YIELD_FLAT, 1));
        assertEquals("+1", RuleText.number(YieldEffect.ROLLS, 1));
        assertEquals("1.5", RuleText.number(YieldEffect.YIELD_MULTIPLY, 1.5));
        assertEquals("0.6", RuleText.number(YieldEffect.WEIGHT_FACTOR, 0.6));
    }

    @Test
    void tagsListRecipeTagsThenEntries() {
        YieldValue one = new YieldValue.Fixed(1);
        assertEquals("bulk_goods, nails", RuleText.tags(new CraftYieldRule("a", "metalworking", Set.of("nails", "bulk_goods"),
                Set.of(), Set.of(), Map.of(YieldEffect.YIELD_FLAT, one))));
        assertEquals("flax; entries: undesirable", RuleText.tags(new CraftYieldRule("b", "farming", Set.of("flax"),
                Set.of("undesirable"), Set.of(), Map.of(YieldEffect.YIELD_FLAT, one))));
    }

    @Test
    void everyEffectHasItsLineInMessagesYml() throws IOException {
        try (Reader reader = new InputStreamReader(Objects.requireNonNull(
                getClass().getResourceAsStream("/messages.yml")), StandardCharsets.UTF_8)) {
            MessageCatalog catalog = MessageCatalog.of(YamlFiles.parse("messages.yml", reader),
                    YamlFiles.parse("server.yml", new StringReader("")), warning -> { });
            for (YieldEffect effect : YieldEffect.values()) {
                assertTrue(catalog.has("business.bench.yields.effect." + effect.key()), effect.key());
            }
        }
    }
}
