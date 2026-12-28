package org.skysongdev.skysongEconomy.nodes.farm;

import org.skysongdev.skysongEconomy.items.ItemIdResolver;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.ConfigSection;
import org.skysongdev.skysongEconomy.loot.LootGroupLibrary;
import org.skysongdev.skysongEconomy.loot.LootParser;
import org.skysongdev.skysongEconomy.nodes.TierKeys;
import org.skysongdev.skysongEconomy.trade.ItemAmount;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Reads one farm resource file:
 * <pre>{@code
 * name: "<white>Sheep"                      # what players see; default the file name
 * primer: {item: sheep_token, amount: 2}    # what planting takes; amount default 1
 * field: sheep_pasture                      # optional: the look (nodes/fields/looks) the node's field shows
 * tiers:                                    # only the tiers listed exist, from 1 to 5
 *   3:
 *     cost: 3                               # Harvest Tokens per harvest
 *     guaranteed: [{item: wool, amount: "2-3"}]
 *     chances: [{item: mutton, chance: 25, amount: "1-2"}]
 * }</pre>
 * Each tier's output is read by {@link LootParser#parseOutput}, the same as a random table's.
 */
public final class FarmResourceParser {
    /** The folder, relative to the plugin's data folder. */
    public static final String FOLDER = "nodes/farm/resources";

    private final LootParser loot;
    private final ItemIdResolver items;

    /**
     * @param loot       reads each tier's output
     * @param items      finds the Skysong_Items item the primer names
     */
    public FarmResourceParser(LootParser loot, ItemIdResolver items) {
        this.loot = loot;
        this.items = items;
    }

    /**
     * @param id     the file name without {@code .yml}
     * @param groups the loot groups the tiers may roll on
     * @throws ConfigException when anything in the file is missing or wrong
     */
    public FarmResource parse(String id, ConfigSection root, LootGroupLibrary groups) {
        ItemAmount primer = primer(root);
        Map<Integer, FarmTier> tiers = TierKeys.readTiers(root,
                (number, section) -> new FarmTier(number, TierKeys.cost(section), loot.parseOutput(section, groups)));
        return new FarmResource(id, root.string("name", id), primer, tiers, field(root));
    }

    /** @return the look id, in lower case as look files are named; empty when the key is absent */
    private static Optional<String> field(ConfigSection root) {
        if (!root.contains("field")) {
            return Optional.empty();
        }
        String look = root.requireString("field").strip().toLowerCase(Locale.ROOT);
        if (look.isEmpty()) {
            throw root.error("field", "must name a look in nodes/fields/looks, or be left out");
        }
        return Optional.of(look);
    }

    private ItemAmount primer(ConfigSection root) {
        if (!root.contains("primer")) {
            throw root.error("primer", "is required, like {item: wheat_seeds, amount: 1}");
        }
        ConfigSection primer = root.section("primer");
        String written = primer.requireString("item").strip().toLowerCase(Locale.ROOT);
        String item = items.resolve(written).orElseThrow(() -> primer.error("item", "'" + written + "' is not an item saved in Skysong_Items; write the id /si loaditem takes, such as material/charcoal"));
        int amount = primer.integer("amount", 1);
        if (amount < 1) {
            throw primer.error("amount", "must be 1 or more");
        }
        return new ItemAmount(item, amount);
    }
}
