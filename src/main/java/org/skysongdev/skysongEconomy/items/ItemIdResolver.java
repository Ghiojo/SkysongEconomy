package org.skysongdev.skysongEconomy.items;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Turns the item id written in a config file into the id the plugin knows that item by.
 *
 * <p>Config files name an item the way Skysong_Items loads it: the id {@code /si loaditem} takes,
 * such as {@code charcoal} or {@code material/charcoal} for one saved in a folder. Prices, good
 * types, public events and the check of what a player holds all go by the item's
 * {@code material_id} tag instead, so that is the id this returns.
 */
@FunctionalInterface
public interface ItemIdResolver {
    /**
     * @param written the item id as written in a config file
     * @return the id the plugin knows the item by; empty when there is no such item
     */
    Optional<String> resolve(String written);

    /** @return a resolver that keeps the written id as it is, for the ids the test accepts */
    static ItemIdResolver keeping(Predicate<String> known) {
        return written -> known.test(written) ? Optional.of(written) : Optional.empty();
    }
}
