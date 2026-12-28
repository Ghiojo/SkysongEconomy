package org.skysongdev.skysongEconomy.items;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TemplateLookupTest {
    private final Map<String, List<String>> saved = Map.of(
            "flax_seeds", List.of("farming/flax_seeds"),
            "material_charcoal", List.of("materials/charcoal", "materials/charcoal_fancy"));
    private final TemplateLookup lookup = new TemplateLookup(id -> saved.getOrDefault(id, List.of()));

    @Test
    void findsTheSavedItemWithThatMaterialId() {
        assertEquals(Optional.of("farming/flax_seeds"), lookup.templateFor("flax_seeds"));
    }

    @Test
    void takesTheFirstWhenSeveralSavedItemsShareAMaterialId() {
        assertEquals(Optional.of("materials/charcoal"), lookup.templateFor("material_charcoal"));
    }

    @Test
    void anUnknownMaterialIdHasNoTemplate() {
        assertEquals(Optional.empty(), lookup.templateFor("charcoal"));
    }

    @Test
    void aMissingOrBlankMaterialIdHasNoTemplate() {
        assertEquals(Optional.empty(), lookup.templateFor(null));
        assertEquals(Optional.empty(), lookup.templateFor("  "));
    }

    @Test
    void aSourceThatAnswersNullHasNoTemplate() {
        assertEquals(Optional.empty(), new TemplateLookup(id -> null).templateFor("flax_seeds"));
    }
}
