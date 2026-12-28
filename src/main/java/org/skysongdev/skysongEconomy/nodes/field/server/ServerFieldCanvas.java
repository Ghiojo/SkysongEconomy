package org.skysongdev.skysongEconomy.nodes.field.server;

import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.structure.StructureRotation;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldCanvas;

import java.util.Map;
import java.util.Optional;

/**
 * Reads and places the blocks of the server's worlds. Call it on the server thread; touching a
 * block in a chunk that isn't loaded loads the chunk, so a field can be cleared while nobody is near.
 * <p>
 * Blocks are placed without physics updates: a crop does not pop off unsuitable ground, water
 * does not start to flow and neighbours are not told, so a piece stands exactly as its schematic
 * has it.
 * <p>
 * Custom blocks are read and placed through the {@link BlockSource} of their plugin.
 */
public final class ServerFieldCanvas implements FieldCanvas {
    /** What a block in a world that isn't loaded reads as: never a base block, never free. */
    private static final BlockText NOTHING = new BlockText("unloaded", "world", Map.of());
    /** Quarter turns clockwise, by their number. */
    private static final StructureRotation[] TURNS = {StructureRotation.NONE, StructureRotation.CLOCKWISE_90,
            StructureRotation.CLOCKWISE_180, StructureRotation.COUNTERCLOCKWISE_90};

    private final Server server;
    private final BlockSources sources;

    /** @param sources the custom block plugins that are connected */
    public ServerFieldCanvas(Server server, BlockSources sources) {
        this.server = server;
        this.sources = sources;
    }

    @Override
    public BlockText blockAt(String worldName, int x, int y, int z) {
        World world = server.getWorld(worldName);
        if (world == null || y < world.getMinHeight() || y >= world.getMaxHeight()) {
            return NOTHING;
        }
        Block block = world.getBlockAt(x, y, z);
        return sources.read(block).orElseGet(() -> BlockTexts.of(block.getBlockData().getAsString()));
    }

    /** A custom block keeps the properties it was written with: only Minecraft's own blocks turn with their piece. */
    @Override
    public BlockText exact(BlockText block, int turns) {
        Optional<BlockSource> source = sources.of(block);
        if (source.isPresent()) {
            return source.get().exact(block);
        }
        BlockData data = server.createBlockData(block.toString());
        data.rotate(TURNS[Math.floorMod(turns, TURNS.length)]);
        return BlockTexts.of(data.getAsString());
    }

    /**
     * Does nothing when the world isn't loaded or the height is outside it, or when the block is a
     * custom one whose plugin is gone or no longer has it.
     */
    @Override
    public void set(String worldName, int x, int y, int z, BlockText block) {
        World world = server.getWorld(worldName);
        if (world == null || y < world.getMinHeight() || y >= world.getMaxHeight()) {
            return;
        }
        Block target = world.getBlockAt(x, y, z);
        if (block.isVanilla()) {
            target.setBlockData(server.createBlockData(block.toString()), false);
            return;
        }
        sources.of(block).ifPresent(source -> source.place(target, block));
    }
}
