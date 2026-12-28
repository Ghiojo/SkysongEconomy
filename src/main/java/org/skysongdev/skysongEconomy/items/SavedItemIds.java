package org.skysongdev.skysongEconomy.items;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Links the two ids of an item saved in Skysong_Items: the <b>load id</b>, which is what
 * {@code /si loaditem} takes and what config files name ({@code material/charcoal}), and the
 * item's <b>material id</b>, which the rest of the plugin goes by.
 *
 * <p>Each load id a config file names is remembered, so the item can later be built from its
 * material id by loading exactly that saved item. An item without a material id is known by its
 * load id.
 */
public final class SavedItemIds implements ItemIdResolver {
    /** What Skysong_Items knows about its saved items. */
    public interface Saved {
        /** @return whether an item is saved under this load id */
        boolean has(String loadId);

        /** @return the {@code material_id} tag of that saved item; empty when it has none */
        Optional<String> materialId(String loadId);
    }

    private final Saved saved;
    private final Consumer<String> warnings;
    private final Map<String, String> loadIds = new ConcurrentHashMap<>();

    /**
     * @param saved    the saved items of Skysong_Items
     * @param warnings told when two different saved items named in config files share a material id
     */
    public SavedItemIds(Saved saved, Consumer<String> warnings) {
        this.saved = saved;
        this.warnings = warnings;
    }

    @Override
    public Optional<String> resolve(String written) {
        if (written == null || !saved.has(written)) {
            return Optional.empty();
        }
        String known = saved.materialId(written).map(String::strip).filter(id -> !id.isEmpty()).orElse(written);
        String earlier = loadIds.putIfAbsent(known, written);
        if (earlier != null && !earlier.equals(written)) {
            warnings.accept("The Skysong_Items items '" + earlier + "' and '" + written + "' share the material id '"
                    + known + "', so they count as the same item and '" + earlier + "' is the one handed out");
        }
        return Optional.of(known);
    }

    /**
     * @param known an id {@link #resolve} returned, now or before a restart
     * @return the load id to build that item with; empty when no saved item is known by it
     */
    public Optional<String> loadId(String known) {
        if (known == null) {
            return Optional.empty();
        }
        String remembered = loadIds.get(known);
        if (remembered != null && saved.has(remembered)) {
            return Optional.of(remembered);
        }
        return saved.has(known) ? Optional.of(known) : Optional.empty();
    }
}
