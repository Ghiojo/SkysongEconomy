package org.skysongdev.skysongEconomy.items;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Picks the Skysong_Items template that stands for a material ID. Skysong_Items may hold several
 * saved items with one material ID (a plain and a decorated sword, say); the first in alphabetical
 * order is used, the same one its other integrations pick.
 */
public final class TemplateLookup {
    private final Function<String, List<String>> idsWithMaterialId;

    /**
     * @param idsWithMaterialId the saved template ids whose {@code material_id} tag is the given
     *                          one, in alphabetical order; empty when none has it
     */
    public TemplateLookup(Function<String, List<String>> idsWithMaterialId) {
        this.idsWithMaterialId = idsWithMaterialId;
    }

    /** @return the id of the template to build for this material ID; empty when no saved item has it */
    public Optional<String> templateFor(String materialId) {
        if (materialId == null || materialId.isBlank()) {
            return Optional.empty();
        }
        List<String> ids = idsWithMaterialId.apply(materialId);
        return ids == null || ids.isEmpty() ? Optional.empty() : Optional.of(ids.get(0));
    }
}
