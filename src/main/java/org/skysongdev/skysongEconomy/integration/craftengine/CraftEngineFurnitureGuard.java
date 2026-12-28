package org.skysongdev.skysongEconomy.integration.craftengine;

import net.momirealms.craftengine.bukkit.api.event.FurnitureBreakEvent;
import net.momirealms.craftengine.bukkit.api.event.FurnitureHitEvent;
import net.momirealms.craftengine.bukkit.api.event.FurnitureInteractEvent;
import net.momirealms.craftengine.bukkit.entity.furniture.BukkitFurniture;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.persistence.PersistentDataType;
import org.skysongdev.skysongEconomy.messaging.Messenger;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldGuard;

/**
 * Keeps a field's furniture as scenery: players can't break, hit or use it. Staff with the nodes
 * permission can, as with field blocks.
 * <p>
 * Only loaded when CraftEngine is installed.
 */
public final class CraftEngineFurnitureGuard implements Listener {
    private final NamespacedKey mark;
    private final Messenger messenger;

    /** @param mark the key of the hidden tag that holds a field furniture's node id */
    public CraftEngineFurnitureGuard(NamespacedKey mark, Messenger messenger) {
        this.mark = mark;
        this.messenger = messenger;
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(FurnitureBreakEvent event) {
        if (isProtectedFrom(event.furniture(), event.getPlayer())) {
            event.setCancelled(true);
            messenger.send(event.getPlayer(), FieldGuard.PROTECTED_MESSAGE);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHit(FurnitureHitEvent event) {
        if (isProtectedFrom(event.furniture(), event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(FurnitureInteractEvent event) {
        if (isProtectedFrom(event.furniture(), event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    private boolean isProtectedFrom(BukkitFurniture furniture, Player player) {
        return furniture.baseEntity().getPersistentDataContainer().has(mark, PersistentDataType.STRING)
                && !player.hasPermission(FieldGuard.STAFF_PERMISSION);
    }
}
