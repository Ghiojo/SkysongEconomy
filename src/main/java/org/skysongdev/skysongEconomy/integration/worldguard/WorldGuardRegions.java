package org.skysongdev.skysongEconomy.integration.worldguard;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionType;
import org.bukkit.Server;
import org.bukkit.World;
import org.skysongdev.skysongEconomy.nodes.field.FieldRegions;
import org.skysongdev.skysongEconomy.nodes.field.FieldSpace;

import java.util.List;
import java.util.Optional;

/**
 * Reads the regions fields are declared in from WorldGuard. It is the only class that names
 * WorldGuard, and it is only loaded once WorldGuard is known to be enabled.
 * <p>
 * A region is looked up each time it is asked for, so redefining or deleting it in WorldGuard
 * shows the next time a field is scanned.
 */
public final class WorldGuardRegions implements FieldRegions {
    private final Server server;

    public WorldGuardRegions(Server server) {
        this.server = server;
    }

    @Override
    public Optional<Region> find(String world, String region) {
        return manager(world).map(manager -> manager.getRegion(region))
                // WorldGuard's __global__ region is the whole world and has no corners.
                .filter(found -> found.getType() != RegionType.GLOBAL)
                .map(WorldGuardRegion::new);
    }

    @Override
    public List<String> ids(String world) {
        return manager(world).map(manager -> manager.getRegions().values().stream()
                        .filter(region -> region.getType() != RegionType.GLOBAL)
                        .map(ProtectedRegion::getId).sorted().toList())
                .orElse(List.of());
    }

    /** @return that world's regions, empty when the world isn't loaded or WorldGuard keeps none for it */
    private Optional<RegionManager> manager(String worldName) {
        World world = server.getWorld(worldName);
        if (world == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(WorldGuard.getInstance().getPlatform().getRegionContainer()
                .get(BukkitAdapter.adapt(world)));
    }

    /** A WorldGuard region, cuboid or polygon. */
    private record WorldGuardRegion(ProtectedRegion region) implements Region {
        @Override
        public String id() {
            return region.getId();
        }

        @Override
        public FieldSpace.Corner lowest() {
            return corner(region.getMinimumPoint());
        }

        @Override
        public FieldSpace.Corner highest() {
            return corner(region.getMaximumPoint());
        }

        @Override
        public boolean contains(int x, int y, int z) {
            return region.contains(x, y, z);
        }

        private static FieldSpace.Corner corner(BlockVector3 point) {
            return new FieldSpace.Corner(point.x(), point.y(), point.z());
        }
    }
}
