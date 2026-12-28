package org.skysongdev.skysongEconomy.nodes.field.server;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Breedable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.skysongdev.skysongEconomy.nodes.field.animal.AnimalBody;
import org.skysongdev.skysongEconomy.nodes.field.animal.AnimalWorld;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldJournal;

import java.util.Locale;
import java.util.Optional;

/**
 * Spawns field animals as vanilla entities. Each one is marked with its node's id, can't be hurt,
 * makes no drops, never despawns by distance and is <em>not saved with its chunk</em>: it goes
 * when the chunk unloads and {@link org.skysongdev.skysongEconomy.nodes.field.animal.FieldHerds}
 * spawns it again when the chunk is back.
 */
public final class ServerAnimalWorld implements AnimalWorld {
    /** The attribute's key since Minecraft 1.21.2, and the one before it. */
    private static final String[] SPEED_KEYS = {"movement_speed", "generic.movement_speed"};

    private final Plugin plugin;
    private final NamespacedKey mark;

    public ServerAnimalWorld(Plugin plugin) {
        this.plugin = plugin;
        this.mark = markKey(plugin);
    }

    /** @return the key of the hidden tag that holds a field animal's node id */
    public static NamespacedKey markKey(Plugin plugin) {
        return new NamespacedKey(plugin, "field_animal");
    }

    @Override
    public Optional<AnimalBody> spawn(String worldName, double x, double y, double z, FieldJournal.Animal animal,
                                      String nodeId) {
        World world = plugin.getServer().getWorld(worldName);
        NamespacedKey typeKey = NamespacedKey.fromString(animal.entity().toLowerCase(Locale.ROOT));
        EntityType type = typeKey == null ? null : Registry.ENTITY_TYPE.get(typeKey);
        if (world == null || type == null || type.getEntityClass() == null) {
            return Optional.empty();
        }
        // Each animal faces its own way, the same one every time it is spawned.
        Location place = new Location(world, x, y, z, Math.floorMod(Double.hashCode(x * 31 + z * 17), 360), 0);
        Entity entity = world.spawn(place, type.getEntityClass(), CreatureSpawnEvent.SpawnReason.CUSTOM,
                spawned -> prepare(spawned, animal, nodeId));
        // A region plugin that cancels the spawn leaves an entity that never entered the world.
        if (!entity.isValid()) {
            return Optional.empty();
        }
        return Optional.of(new Body(entity));
    }

    private void prepare(Entity entity, FieldJournal.Animal animal, String nodeId) {
        entity.getPersistentDataContainer().set(mark, PersistentDataType.STRING, nodeId);
        entity.setPersistent(false);
        entity.setInvulnerable(true);
        entity.setSilent(animal.silent());
        if (entity instanceof LivingEntity living) {
            living.setRemoveWhenFarAway(false);
            living.setCanPickupItems(false);
            if (animal.still()) {
                standStill(living);
            }
        }
        if (entity instanceof Mob mob) {
            mob.setLootTable(null);
        }
        if (entity instanceof Ageable ageable) {
            if (animal.baby()) {
                ageable.setBaby();
            } else {
                ageable.setAdult();
            }
        }
        if (entity instanceof Breedable breedable) {
            // A baby stays a baby, and nothing breeds.
            breedable.setAgeLock(true);
        }
    }

    /** Sets the movement speed to 0, so it still turns its head; without that attribute it loses its AI instead. */
    private static void standStill(LivingEntity living) {
        for (String key : SPEED_KEYS) {
            Attribute speed = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(key));
            AttributeInstance instance = speed == null ? null : living.getAttribute(speed);
            if (instance != null) {
                instance.setBaseValue(0);
                return;
            }
        }
        living.setAI(false);
    }

    @Override
    public boolean isLoaded(String worldName, int blockX, int blockZ) {
        World world = plugin.getServer().getWorld(worldName);
        return world != null && world.isChunkLoaded(blockX >> 4, blockZ >> 4);
    }

    /** A spawned entity. */
    private record Body(Entity entity) implements AnimalBody {
        @Override
        public boolean isAlive() {
            return entity.isValid();
        }

        @Override
        public double x() {
            return entity.getLocation().getX();
        }

        @Override
        public double y() {
            return entity.getLocation().getY();
        }

        @Override
        public double z() {
            return entity.getLocation().getZ();
        }

        @Override
        public void moveTo(double x, double y, double z) {
            Location to = entity.getLocation();
            to.setX(x);
            to.setY(y);
            to.setZ(z);
            entity.setVelocity(entity.getVelocity().zero());
            entity.teleport(to);
        }

        @Override
        public void remove() {
            entity.remove();
        }
    }
}
