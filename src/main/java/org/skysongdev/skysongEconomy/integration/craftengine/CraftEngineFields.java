package org.skysongdev.skysongEconomy.integration.craftengine;

import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.skysongdev.skysongEconomy.nodes.field.server.BlockSource;

/**
 * Connects farm node fields to CraftEngine. CraftEngine loads its blocks after the plugins have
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
     * @return CraftEngine's custom blocks
     */
    public static BlockSource connect(Plugin plugin, Runnable loaded) {
        CraftEngineFields fields = new CraftEngineFields(loaded);
        plugin.getServer().getPluginManager().registerEvents(fields, plugin);
        return fields.blocks;
    }

    @EventHandler
    public void onReload(CraftEngineReloadEvent event) {
        blocks.markReady();
        loaded.run();
    }
}
