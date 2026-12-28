package org.skysongdev.skysongEconomy.items;

import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongitems.api.ItemTemplates;

import java.util.Optional;

/**
 * Builds the items saved in Skysong_Items itself, the way {@code /si loaditem} does: by the saved
 * item's load id, through {@code ItemTemplates.create(String)} of the public SkysongItems API.
 * Nothing has to be copied into this plugin's folder. Must be used on the server's main thread,
 * like the API it calls.
 */
public final class SavedSkysongItemFactory implements SkysongItemFactory {
    private final ItemTemplates templates;
    private final SavedItemIds ids;

    /**
     * @param templates the SkysongItems template API, from {@code SkysongItemsApi.get().templates()}
     * @param ids       which load id stands behind each id the plugin knows an item by
     */
    public SavedSkysongItemFactory(ItemTemplates templates, SavedItemIds ids) {
        this.templates = templates;
        this.ids = ids;
    }

    /** @return the saved items of Skysong_Items, read through its public API */
    public static SavedItemIds.Saved savedIn(ItemTemplates templates, MaterialIdResolver materialIds) {
        return new SavedItemIds.Saved() {
            @Override
            public boolean has(String loadId) {
                return templates.ids().contains(loadId);
            }

            @Override
            public Optional<String> materialId(String loadId) {
                return templates.create(loadId).flatMap(materialIds::fromItem);
            }
        };
    }

    @Override
    public Optional<String> resolve(String written) {
        return ids.resolve(written);
    }

    @Override
    public boolean exists(String itemId) {
        return ids.loadId(itemId).isPresent();
    }

    @Override
    public ItemStack create(String itemId, int amount) {
        ItemStack item = ids.loadId(itemId)
                .flatMap(templates::create)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Skysong_Items has no saved item for '" + itemId + "'"));
        item.setAmount(amount);
        return item;
    }
}
