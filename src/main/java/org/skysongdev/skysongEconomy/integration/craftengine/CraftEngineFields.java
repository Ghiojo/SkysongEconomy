package org.skysongdev.skysongEconomy.integration.craftengine;

import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.skysongdev.skysongEconomy.messaging.Messenger;
import org.skysongdev.skysongEconomy.nodes.field.server.BlockSources;
import org.skysongdev.skysongEconomy.nodes.field.server.CustomContent;

import java.util.List;

/**
 * Connects farm node fields to CraftEngine: its custom blocks, its furniture, and the guard that
 * keeps field furniture as scenery. CraftEngine loads its blocks after the plugins have
 * started and again on each of its reloads, and says so with an event: field files that name its
 * blocks can only be checked from then on.
 * <p>
 * Only loaded when CraftEngine is installed.
 */
public final class CraftEngineFields implements Listener {
    private final CraftEngineBlockSource blocks = new CraftEngineBlockSource();
    private final Runnable loaded;

    private CraftEngineFields(Runnable loaded) {
        this.loaded = loaded;
    }

    /**
     * @param loaded run on the server thread each time CraftEngine has loaded its files, the
     *               first time included
     * @return CraftEngine's custom blocks and furniture
     */
    public static CustomContent connect(Plugin plugin, Messenger messenger, Runnable loaded) {
        CraftEngineFields fields = new CraftEngineFields(loaded);
        NamespacedKey mark = new NamespacedKey(plugin, "field_furniture");
        CraftEngineFurnitureWorld furniture = new CraftEngineFurnitureWorld(plugin.getServer(), mark);
        plugin.getServer().getPluginManager().registerEvents(fields, plugin);
        plugin.getServer().getPluginManager().registerEvents(new CraftEngineFurnitureGuard(mark, messenger), plugin);
        return new CustomContent(new BlockSources(List.of(fields.blocks)), furniture, furniture);
    }

    @EventHandler
    public void onReload(CraftEngineReloadEvent event) {
        blocks.markReady();
        loaded.run();
    }
}
