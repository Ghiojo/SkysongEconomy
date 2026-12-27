package org.skysongdev.skysongEconomy.wiki;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.function.Consumer;

/**
 * One publish: works the prices out, compares them with what the store has, and writes only the
 * files that changed, one after another. Never publishes when there are no prices, so a failed
 * database read at start-up can't wipe the wiki.
 * <p>
 * Slow (it works every value out and waits on the network): run it off the main thread, one at a time.
 */
public final class WikiPublisher {
    private final PriceFileStore store;
    private final Consumer<String> warnings;

    /**
     * @param store    where the files go
     * @param warnings told about files over {@link PriceFiles#SIZE_WARNING_BYTES}
     */
    public WikiPublisher(PriceFileStore store, Consumer<String> warnings) {
        this.store = Objects.requireNonNull(store, "store");
        this.warnings = Objects.requireNonNull(warnings, "warnings");
    }

    /** @return how it went; it never throws for a store failure */
    public PublishResult publish(PriceSnapshot snapshot) {
        SortedMap<String, BigDecimal> values = snapshot.values();
        if (values.isEmpty()) {
            return PublishResult.noPrices();
        }
        SortedMap<String, String> files = PriceFiles.build(values);
        for (String name : PriceFiles.oversized(files)) {
            warnings.accept("The wiki price file " + name + " is over " + PriceFiles.SIZE_WARNING_BYTES
                    + " bytes; the wiki can't show a file near 2 MB");
        }
        return sendChanged(files);
    }

    /**
     * Lists the store, then writes each file whose content differs. When a file changed since it was
     * listed, lists again and carries on, once.
     */
    private PublishResult sendChanged(SortedMap<String, String> files) {
        int sent = 0;
        boolean listedAgain = false;
        while (true) {
            int sentBeforeListing = sent;
            try {
                Map<String, String> existing = store.list();
                Map<String, String> wanted = PriceFiles.withEmptied(files, existing.keySet());
                List<Map.Entry<String, String>> changed = wanted.entrySet().stream()
                        .filter(file -> !GitBlobSha.of(bytes(file.getValue())).equals(existing.get(file.getKey())))
                        .toList();
                for (Map.Entry<String, String> file : changed) {
                    store.put(file.getKey(), bytes(file.getValue()), existing.get(file.getKey()));
                    sent++;
                }
                // Files written before listing again now match, and are counted as sent, not up to date.
                return PublishResult.done(sent, Math.max(0, wanted.size() - changed.size() - sentBeforeListing));
            } catch (StoreException e) {
                if (!e.outdated() || listedAgain) {
                    return PublishResult.failed(sent, e.getMessage());
                }
                listedAgain = true;
            }
        }
    }

    private static byte[] bytes(String content) {
        return content.getBytes(StandardCharsets.UTF_8);
    }
}
