package org.skysongdev.skysongEconomy.nodes.field.render;

import org.skysongdev.skysongEconomy.nodes.field.FieldWorld;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

/**
 * The world as the renderer draws in it: it reads blocks as a {@link FieldWorld} does and can put
 * one down. The server's implementation places without physics updates, so nothing pops off or
 * starts to flow; tests draw in memory.
 */
public interface FieldCanvas extends FieldWorld {
    /**
     * Works out the exact block a text stands for, with every state it will have once placed, the
     * way {@link #blockAt} would read it back. The journal keeps this exact block, so "is my block
     * still there" is a plain comparison.
     *
     * @param block a block as a look or schematic writes it; states it doesn't give are the block's defaults
     * @param turns quarter turns clockwise to turn it by, as its piece was turned
     */
    BlockText exact(BlockText block, int turns);

    /**
     * Puts a block down, replacing what is there.
     *
     * @param world the world's name
     * @param block an exact block, from {@link #exact} or {@link #blockAt}
     */
    void set(String world, int x, int y, int z, BlockText block);
}
