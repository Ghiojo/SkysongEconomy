package org.skysongdev.skysongEconomy.integration.craftengine;

import net.momirealms.craftengine.bukkit.api.CraftEngineFurniture;
import net.momirealms.craftengine.bukkit.entity.furniture.BukkitFurniture;
import net.momirealms.craftengine.core.entity.furniture.FurnitureDefinition;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.skysongdev.skysongEconomy.nodes.field.FieldSpace;
import org.skysongdev.skysongEconomy.nodes.field.look.FurnitureFinder;
import org.skysongdev.skysongEconomy.nodes.field.look.SchematicCapture;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldJournal;
import org.skysongdev.skysongEconomy.nodes.field.render.FurnitureWorld;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * CraftEngine's furniture, through its public API. A field's furniture carries a hidden tag with
 * its node's id on its base entity, which is how {@link CraftEngineFurnitureGuard} knows it. It is
 * found again by where it stands and its id, so placing twice stands one and removing twice is harmless.
 * <p>
 * Only loaded when CraftEngine is installed.
 */
public final class CraftEngineFurnitureWorld implements FurnitureWorld, FurnitureFinder {
    /** How far from its journaled position a furniture is still the same one, in blocks. */
    private static final double NEAR = 0.25;

    private final Server server;
    private final NamespacedKey mark;

    /** @param mark the key of the hidden tag that holds a field furniture's node id */
    public CraftEngineFurnitureWorld(Server server, NamespacedKey mark) {
        this.server = server;
        this.mark = mark;
    }

    @Override
    public boolean place(String worldName, FieldJournal.Furniture item, String nodeId) {
        World world = server.getWorld(worldName);
        if (world == null) {
            return false;
        }
        Location place = new Location(world, item.x(), item.y(), item.z(), item.yaw(), 0);
        if (standing(place, item.id()).isPresent()) {
            return true;
        }
        FurnitureDefinition definition = CraftEngineFurniture.byId(Key.of(item.id()));
        if (definition == null) {
            return false;
        }
        String variant = item.variant().isEmpty() ? definition.anyVariantName() : item.variant();
        if (definition.getVariant(variant) == null) {
            return false;
        }
        BukkitFurniture furniture = CraftEngineFurniture.place(place, definition, variant, false);
        furniture.baseEntity().getPersistentDataContainer().set(mark, PersistentDataType.STRING, nodeId);
        return true;
    }

    @Override
    public boolean remove(String worldName, FieldJournal.Furniture item) {
        World world = server.getWorld(worldName);
        if (world == null) {
            return false;
        }
        Optional<BukkitFurniture> furniture = standing(new Location(world, item.x(), item.y(), item.z()), item.id());
        furniture.ifPresent(found -> CraftEngineFurniture.remove(found, false, false));
        return furniture.isPresent();
    }

    /** @return the furniture of that id standing there; looking loads the chunk */
    private static Optional<BukkitFurniture> standing(Location place, String id) {
        Key key = Key.of(id);
        for (Entity entity : place.getWorld().getNearbyEntities(place, NEAR, NEAR, NEAR, CraftEngineFurniture::isFurniture)) {
            BukkitFurniture furniture = CraftEngineFurniture.getLoadedFurnitureByMetaEntity(entity);
            if (furniture != null && furniture.id().equals(key)) {
                return Optional.of(furniture);
            }
        }
        return Optional.empty();
    }

    @Override
    public List<Found> within(SchematicCapture.Box box) {
        World world = server.getWorld(box.world());
        if (world == null) {
            return List.of();
        }
        FieldSpace.Corner low = box.lowest();
        FieldSpace.Corner high = box.highest();
        BoundingBox bounds = new BoundingBox(low.x(), low.y(), low.z(), high.x() + 1, high.y() + 1, high.z() + 1);
        List<Found> found = new ArrayList<>();
        for (Entity entity : world.getNearbyEntities(bounds, CraftEngineFurniture::isFurniture)) {
            BukkitFurniture furniture = CraftEngineFurniture.getLoadedFurnitureByMetaEntity(entity);
            Location at = entity.getLocation();
            if (furniture != null && bounds.contains(at.getX(), at.getY(), at.getZ())) {
                found.add(new Found(at.getX(), at.getY(), at.getZ(), at.getYaw(), furniture.id().toString(),
                        furniture.currentVariant().name()));
            }
        }
        return found;
    }
}
