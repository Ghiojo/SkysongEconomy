package org.skysongdev.skysongEconomy.integration.worldedit;

import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.world.World;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.skysongdev.skysongEconomy.nodes.field.FieldSpace;
import org.skysongdev.skysongEconomy.nodes.field.look.SchematicCapture;
import org.skysongdev.skysongEconomy.nodes.field.look.SelectionSource;

import java.util.Optional;
import java.util.UUID;

/**
 * Reads a player's WorldEdit selection, the two corners they set with the wand. It is the only
 * class that names WorldEdit, and it is only loaded once WorldEdit is known to be enabled. A
 * selection that isn't a box, such as a polygon, gives the box around it.
 */
public final class WorldEditSelections implements SelectionSource {
    private final Server server;

    public WorldEditSelections(Server server) {
        this.server = server;
    }

    @Override
    public Optional<SchematicCapture.Box> selection(UUID playerId) {
        Player player = server.getPlayer(playerId);
        if (player == null) {
            return Optional.empty();
        }
        LocalSession session = WorldEdit.getInstance().getSessionManager().get(BukkitAdapter.adapt(player));
        World world = session.getSelectionWorld();
        if (world == null) {
            return Optional.empty();
        }
        try {
            Region region = session.getSelection(world);
            return Optional.of(new SchematicCapture.Box(BukkitAdapter.adapt(world).getName(),
                    corner(region.getMinimumPoint()), corner(region.getMaximumPoint())));
        } catch (IncompleteRegionException incomplete) {
            return Optional.empty();
        }
    }

    private static FieldSpace.Corner corner(BlockVector3 point) {
        return new FieldSpace.Corner(point.x(), point.y(), point.z());
    }
}
