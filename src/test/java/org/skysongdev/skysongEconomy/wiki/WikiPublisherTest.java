package org.skysongdev.skysongEconomy.wiki;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.prices.PriceExpression;
import org.skysongdev.skysongEconomy.prices.PriceSettings;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WikiPublisherTest {
    private final FakeStore store = new FakeStore();
    private final List<String> warnings = new ArrayList<>();
    private final WikiPublisher publisher = new WikiPublisher(store, warnings::add);

    private static PriceSnapshot prices(String... idsAndExpressions) {
        Map<String, PriceExpression> expressions = new LinkedHashMap<>();
        for (int i = 0; i < idsAndExpressions.length; i += 2) {
            expressions.put(idsAndExpressions[i], PriceExpression.parse(idsAndExpressions[i + 1]));
        }
        return new PriceSnapshot(expressions, new PriceSettings(1));
    }

    @Test
    void writesEveryFileTheFirstTime() {
        PublishResult result = publisher.publish(prices("coal", "2.5", "copper_ore", "4", "iron_ore", "5"));
        assertEquals(PublishResult.done(2, 0), result);
        assertEquals(Map.of("c.json", "{\n\"coal\":2.5,\n\"copper_ore\":4\n}\n", "i.json", "{\n\"iron_ore\":5\n}\n"),
                store.files);
    }

    @Test
    void sendsOnlyTheFilesThatChanged() {
        publisher.publish(prices("coal", "2.5", "iron_ore", "5"));
        store.puts.clear();
        PublishResult result = publisher.publish(prices("coal", "3", "iron_ore", "5"));
        assertEquals(PublishResult.done(1, 1), result);
        assertEquals(List.of("c.json"), store.puts);
    }

    @Test
    void sendsNothingWhenNothingChanged() {
        publisher.publish(prices("coal", "2.5"));
        store.puts.clear();
        assertEquals(new PublishResult(PublishResult.Outcome.UP_TO_DATE, 0, 1, ""), publisher.publish(prices("coal", "2.5")));
        assertTrue(store.puts.isEmpty());
    }

    @Test
    void neverPublishesWithoutPrices() {
        store.files.put("c.json", "{\n\"coal\":2.5\n}\n");
        assertEquals(PublishResult.noPrices(), publisher.publish(prices()));
        // Prices that can't be worked out count as none too.
        assertEquals(PublishResult.noPrices(), publisher.publish(prices("broken", "1 / 0")));
        assertEquals(0, store.lists);
        assertEquals("{\n\"coal\":2.5\n}\n", store.files.get("c.json"));
    }

    @Test
    void emptiesALetterThatLostItsLastItemAndLeavesOtherFilesAlone() {
        store.files.put("item_values.json", "{}");
        publisher.publish(prices("coal", "2.5", "iron_ore", "5"));
        publisher.publish(prices("iron_ore", "5"));
        assertEquals(PriceFiles.EMPTY, store.files.get("c.json"));
        assertEquals("{}", store.files.get("item_values.json"));
    }

    @Test
    void listsAgainAndRetriesOnceWhenAFileChangedMeanwhile() {
        store.putFailures.add(new StoreException("GitHub answered 409 (sha mismatch)", true));
        PublishResult result = publisher.publish(prices("coal", "2.5", "iron_ore", "5"));
        assertEquals(PublishResult.done(2, 0), result);
        assertEquals(2, store.lists);
    }

    @Test
    void reportsASecondConflictInsteadOfRetryingForever() {
        store.putFailures.add(new StoreException("GitHub answered 409 (one)", true));
        store.putFailures.add(new StoreException("GitHub answered 409 (two)", true));
        PublishResult result = publisher.publish(prices("coal", "2.5"));
        assertEquals(PublishResult.failed(0, "GitHub answered 409 (two)"), result);
        assertEquals(2, store.lists);
    }

    @Test
    void reportsOtherFailuresWithoutRetrying() {
        store.listFailure = new StoreException("GitHub answered 401 (the token is wrong or has expired)", false);
        PublishResult result = publisher.publish(prices("coal", "2.5"));
        assertEquals(PublishResult.Outcome.FAILED, result.outcome());
        assertEquals(1, store.lists);

        store.listFailure = null;
        store.putFailures.add(new StoreException("GitHub answered 500 (oops)", false));
        result = publisher.publish(prices("coal", "2.5", "iron_ore", "5"));
        assertEquals(PublishResult.failed(0, "GitHub answered 500 (oops)"), result);
    }

    @Test
    void countsFilesSentBeforeAFailure() {
        store.putsBeforeFailures = 1;
        store.putFailures.add(new StoreException("GitHub answered 500 (oops)", false));
        PublishResult result = publisher.publish(prices("coal", "2.5", "iron_ore", "5"));
        assertEquals(PublishResult.failed(1, "GitHub answered 500 (oops)"), result);
        assertEquals(List.of("c.json"), store.puts);
    }
}
