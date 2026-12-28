package org.skysongdev.skysongEconomy.nodes.field.look;

import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.Objects;

/**
 * One of the blocks a look turns the field's floor into.
 *
 * @param block  the block
 * @param weight its share among the look's ground blocks, 1 or more
 */
public record GroundBlock(BlockText block, int weight) {
    public GroundBlock {
        Objects.requireNonNull(block, "block");
        if (weight < 1) {
            throw new IllegalArgumentException("weight must be 1 or more");
        }
    }
}
