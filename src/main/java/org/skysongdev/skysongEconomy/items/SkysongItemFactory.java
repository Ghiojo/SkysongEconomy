package org.skysongdev.skysongEconomy.items;

import org.bukkit.inventory.ItemStack;

/**
 * Creates Skysong items, so callers don't depend on how Skysong_Items stores them. Config files
 * name an item by the id {@code /si loaditem} takes; {@link #resolve} turns that into the id the
 * plugin knows the item by (its material id), and the other methods take that id.
 */
public interface SkysongItemFactory extends ItemIdResolver {
    /**
     * @param itemId an id {@link #resolve} returned
     * @throws IllegalArgumentException if there is no such item
     */
    ItemStack create(String itemId, int amount);

    /**
     * @param itemId an id {@link #resolve} returned
     * @return whether that item can be created
     */
    boolean exists(String itemId);
}
