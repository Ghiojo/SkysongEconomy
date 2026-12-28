package org.skysongdev.skysongEconomy.items;

import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongitems.api.ItemTemplates;

/**
 * Builds the items saved in Skysong_Items itself (with {@code /si saveitem}), found by their
 * {@code material_id} tag through the public SkysongItems API. Nothing has to be copied into this
 * plugin's folder. Must be used on the server's main thread, like the API it calls.
 */
public final class SavedSkysongItemFactory implements SkysongItemFactory {
    private final ItemTemplates templates;
    private final TemplateLookup lookup;

    /** @param templates the SkysongItems template API, from {@code SkysongItemsApi.get().templates()} */
    public SavedSkysongItemFactory(ItemTemplates templates) {
        this.templates = templates;
        this.lookup = new TemplateLookup(templates::idsWithMaterialId);
    }

    /**
     * @return whether the installed Skysong_Items can look saved items up by material ID; older
     *         versions (before API 1.27.0) cannot
     */
    public static boolean supportedBy(ItemTemplates templates) {
        try {
            templates.idsWithMaterialId(null);
            return true;
        } catch (LinkageError tooOld) {
            return false;
        }
    }

    @Override
    public boolean exists(String materialId) {
        return lookup.templateFor(materialId).isPresent();
    }

    @Override
    public ItemStack create(String materialId, int amount) {
        ItemStack item = lookup.templateFor(materialId)
                .flatMap(templates::create)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Skysong_Items has no saved item with the material id '" + materialId + "'"));
        item.setAmount(amount);
        return item;
    }
}
