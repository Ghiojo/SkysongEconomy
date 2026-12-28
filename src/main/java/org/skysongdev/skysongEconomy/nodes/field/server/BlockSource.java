package org.skysongdev.skysongEconomy.nodes.field.server;

import org.bukkit.block.Block;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.Optional;

/**
 * A plugin whose custom blocks fields can read and place, next to Minecraft's own. Field files
 * write its blocks with its {@link #prefix()}: {@code ce:default:palm_log[axis=y]}. Supporting
 * another custom block plugin means one more implementation.
 */
public interface BlockSource {
    /** @return the first part of this source's block texts, as {@link BlockText#source()} has it */
    String prefix();

    /**
     * @return whether the plugin has loaded its blocks. Until then none of them can be checked,
     *         read or placed
     */
    boolean isReady();

    /**
     * @return the block there with every property it has, when it is one of this source's; empty
     *         for any other block
     */
    Optional<BlockText> read(Block block);

    /**
     * @return what is wrong with a block text of this source; empty when the plugin has that block,
     *         and while it is not {@link #isReady() ready} and can't tell
     */
    Optional<String> problem(BlockText block);

    /**
     * @param block a block text of this source that has no {@link #problem}
     * @return the same block with every property it will have once placed, as {@link #read} gives it back
     */
    BlockText exact(BlockText block);

    /**
     * Puts one of this source's blocks down without telling the neighbours, replacing what is there.
     *
     * @param exact an exact block, from {@link #exact} or {@link #read}
     * @return false when the plugin no longer has that block; nothing was placed then
     */
    boolean place(Block block, BlockText exact);
}
