package org.skysongdev.skysongEconomy.nodes.field.server;

import org.bukkit.Server;
import org.bukkit.World;
import org.skysongdev.skysongEconomy.nodes.field.FieldWorld;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.Map;

/**
 * Reads the blocks of the server's worlds. Call it on the server thread; reading a block in a
 * chunk that isn't loaded loads the chunk.
 */
public final class ServerFieldWorld implements FieldWorld {
    /** What a block in a world that isn't loaded reads as: never a base block, never free. */
    private static final BlockText NOTHING = new BlockText("unloaded", "world", Map.of());

    private final Server server;

    public ServerFieldWorld(Server server) {
        this.server = server;
    }

    @Override
    public BlockText blockAt(String worldName, int x, int y, int z) {
        World world = server.getWorld(worldName);
        if (world == null || y < world.getMinHeight() || y >= world.getMaxHeight()) {
            return NOTHING;
        }
        return BlockTexts.of(world.getBlockAt(x, y, z).getBlockData().getAsString());
    }
}
