package org.skysongdev.skysongEconomy.items;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SavedItemIdsTest {
    /** Load id to material id; an empty text is a saved item without a material id. */
    private final Map<String, String> saved = new HashMap<>(Map.of(
            "material/charcoal", "material_charcoal",
            "material/charcoal_fancy", "material_charcoal",
            "farming/flax_seeds", "flax_seeds",
            "trinket", ""));
    private final List<String> warnings = new ArrayList<>();
    private final SavedItemIds ids = new SavedItemIds(new SavedItemIds.Saved() {
        @Override
        public boolean has(String loadId) {
            return saved.containsKey(loadId);
        }

        @Override
        public Optional<String> materialId(String loadId) {
            return Optional.ofNullable(saved.get(loadId)).filter(id -> !id.isEmpty());
        }
    }, warnings::add);

    @Test
    void aLoadIdIsKnownByTheMaterialIdOfItsSavedItem() {
        assertEquals(Optional.of("material_charcoal"), ids.resolve("material/charcoal"));
    }

    @Test
    void aMaterialIdAloneIsNotALoadId() {
        assertEquals(Optional.empty(), ids.resolve("material_charcoal"));
        assertEquals(Optional.empty(), ids.resolve(null));
    }

    @Test
    void anItemWithoutAMaterialIdIsKnownByItsLoadId() {
        assertEquals(Optional.of("trinket"), ids.resolve("trinket"));
        assertEquals(Optional.of("trinket"), ids.loadId("trinket"));
    }

    @Test
    void theItemIsBuiltFromTheLoadIdTheConfigNamed() {
        ids.resolve("farming/flax_seeds");

        assertEquals(Optional.of("farming/flax_seeds"), ids.loadId("flax_seeds"));
    }

    @Test
    void anIdNoConfigNamedHasNoLoadId() {
        assertEquals(Optional.empty(), ids.loadId("flax_seeds"));
        assertEquals(Optional.empty(), ids.loadId(null));
    }

    @Test
    void twoSavedItemsWithOneMaterialIdCountAsOneAndWarn() {
        ids.resolve("material/charcoal");
        ids.resolve("material/charcoal_fancy");

        assertEquals(Optional.of("material/charcoal"), ids.loadId("material_charcoal"));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("material/charcoal_fancy"), warnings.get(0));
    }

    @Test
    void namingTheSameItemTwiceDoesNotWarn() {
        ids.resolve("material/charcoal");
        ids.resolve("material/charcoal");

        assertTrue(warnings.isEmpty());
    }

    @Test
    void aRememberedItemThatWasDeletedHasNoLoadId() {
        ids.resolve("farming/flax_seeds");
        saved.remove("farming/flax_seeds");

        assertEquals(Optional.empty(), ids.loadId("flax_seeds"));
    }
}
