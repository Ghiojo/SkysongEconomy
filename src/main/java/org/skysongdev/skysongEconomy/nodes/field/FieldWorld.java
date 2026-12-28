package org.skysongdev.skysongEconomy.nodes.field;

import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

/** Reads the blocks of the server's worlds, as the text field files write blocks in. */
@FunctionalInterface
public interface FieldWorld {
    /**
     * @param world the world's name
     * @return the block there with every state it has, for {@link BlockText#covers}
     */
    BlockText blockAt(String world, int x, int y, int z);
}
