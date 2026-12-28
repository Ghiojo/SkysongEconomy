package org.skysongdev.skysongEconomy.nodes.field.server;

import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.StructureRotation;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldCanvas;

import java.util.Map;

/**
 * Reads and places the blocks of the server's worlds. Call it on the server thread; touching a
 * block in a chunk that isn't loaded loads the chunk, so a field can be cleared while nobody is near.
 * <p>
 * Blocks are placed without physics updates: a crop does not pop off unsuitable ground, water
 * does not start to flow and neighbours are not told, so a piece stands exactly as its schematic
 * has it.
 */
public final class ServerFieldCanvas implements FieldCanvas {
    /** What a block in a world that isn't loaded reads as: never a base block, never free. */
    private static final BlockText NOTHING = new BlockText("unloaded", "world", Map.of());
    /** Quarter turns clockwise, by their number. */
    private static final StructureRotation[] TURNS = {StructureRotation.NONE, StructureRotation.CLOCKWISE_90,
            StructureRotation.CLOCKWISE_180, StructureRotation.COUNTERCLOCKWISE_90};

    private final Server server;

    public ServerFieldCanvas(Server server) {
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

    @Override
    public BlockText exact(BlockText block, int turns) {
        BlockData data = server.createBlockData(block.toString());
        data.rotate(TURNS[Math.floorMod(turns, TURNS.length)]);
        return BlockTexts.of(data.getAsString());
    }

    /** Does nothing when the world isn't loaded or the height is outside it. */
    @Override
    public void set(String worldName, int x, int y, int z, BlockText block) {
        World world = server.getWorld(worldName);
        if (world == null || y < world.getMinHeight() || y >= world.getMaxHeight()) {
            return;
        }
        world.getBlockAt(x, y, z).setBlockData(server.createBlockData(block.toString()), false);
    }
}
