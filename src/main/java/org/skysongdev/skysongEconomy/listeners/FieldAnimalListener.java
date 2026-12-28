package org.skysongdev.skysongEconomy.listeners;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityDropItemEvent;
import org.bukkit.event.entity.EntityEnterLoveModeEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.skysongdev.skysongEconomy.nodes.field.animal.FieldHerds;

/**
 * Keeps field animals as scenery. They can't be hurt, burned, targeted, leashed, ridden, bred,
 * sheared, milked, renamed or sent through a portal; they drop nothing, turn into nothing and
 * change no blocks. A field animal is known by the hidden tag that holds its node's id.
 * <p>
 * It also removes strays: a tagged animal that loads with a chunk while its node's field keeps no
 * animals. Field animals are not saved, so that could only come from another plugin saving one.
 */
public final class FieldAnimalListener implements Listener {
    private final NamespacedKey mark;
    private final FieldHerds herds;

    /** @param mark the key of the hidden tag that holds a field animal's node id */
    public FieldAnimalListener(NamespacedKey mark, FieldHerds herds) {
        this.mark = mark;
        this.herds = herds;
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        cancelIfFieldAnimal(event, event.getEntity());
    }

    @EventHandler(ignoreCancelled = true)
    public void onCombust(EntityCombustEvent event) {
        cancelIfFieldAnimal(event, event.getEntity());
    }

    /** Wolves and the like going for a field animal, and a field animal going for anything. */
    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent event) {
        if (isFieldAnimal(event.getEntity()) || (event.getTarget() != null && isFieldAnimal(event.getTarget()))) {
            event.setCancelled(true);
        }
    }

    /** Feeding, shearing, milking, naming, saddling, mounting: every right click. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        cancelIfFieldAnimal(event, event.getRightClicked());
    }

    @EventHandler(ignoreCancelled = true)
    public void onLeash(PlayerLeashEntityEvent event) {
        cancelIfFieldAnimal(event, event.getEntity());
    }

    @EventHandler(ignoreCancelled = true)
    public void onMount(VehicleEnterEvent event) {
        cancelIfFieldAnimal(event, event.getEntered());
    }

    @EventHandler(ignoreCancelled = true)
    public void onLove(EntityEnterLoveModeEvent event) {
        cancelIfFieldAnimal(event, event.getEntity());
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreed(EntityBreedEvent event) {
        if (isFieldAnimal(event.getMother()) || isFieldAnimal(event.getFather())) {
            event.setCancelled(true);
        }
    }

    /** Eggs, shed scutes and the like. */
    @EventHandler(ignoreCancelled = true)
    public void onDropItem(EntityDropItemEvent event) {
        cancelIfFieldAnimal(event, event.getEntity());
    }

    /** Should one die anyway, by a command: no loot and no experience. */
    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        if (isFieldAnimal(event.getEntity())) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPortal(EntityPortalEvent event) {
        cancelIfFieldAnimal(event, event.getEntity());
    }

    /** A pig struck by lightning, a villager cured, a mooshroom sheared. */
    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        cancelIfFieldAnimal(event, event.getEntity());
    }

    /** Sheep eating grass, rabbits eating carrots, anything trampling farmland. */
    @EventHandler(ignoreCancelled = true)
    public void onChangeBlock(EntityChangeBlockEvent event) {
        cancelIfFieldAnimal(event, event.getEntity());
    }

    /** A tagged animal that loads with a chunk while nobody keeps it is a stray, and goes. */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            String nodeId = entity.getPersistentDataContainer().get(mark, PersistentDataType.STRING);
            if (nodeId != null && !herds.keeps(nodeId)) {
                entity.remove();
            }
        }
    }

    private void cancelIfFieldAnimal(Cancellable event, Entity entity) {
        if (isFieldAnimal(entity)) {
            event.setCancelled(true);
        }
    }

    private boolean isFieldAnimal(Entity entity) {
        return entity.getPersistentDataContainer().has(mark, PersistentDataType.STRING);
    }
}
