package org.skysongdev.skysongEconomy.items;

import org.bukkit.inventory.ItemStack;

/** Asks one item source first and a second one only for the material IDs the first does not have. */
public final class FallbackItemFactory implements SkysongItemFactory {
    private final SkysongItemFactory first;
    private final SkysongItemFactory second;

    /**
     * @param first  the source that wins when both have an item
     * @param second the source used for what the first is missing
     */
    public FallbackItemFactory(SkysongItemFactory first, SkysongItemFactory second) {
        this.first = first;
        this.second = second;
    }

    @Override
    public boolean exists(String materialId) {
        return first.exists(materialId) || second.exists(materialId);
    }

    @Override
    public ItemStack create(String materialId, int amount) {
        return first.exists(materialId) ? first.create(materialId, amount) : second.create(materialId, amount);
    }
}
