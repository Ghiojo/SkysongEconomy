package org.skysongdev.skysongEconomy.nodes.field;

import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.List;
import java.util.Objects;

/**
 * A farm node's field: the WorldGuard region staff declared for it and the blocks that count as
 * its floor. The usable cells are not saved; they are read from the world when they are needed
 * (see {@link FieldService#scan}), so a field follows what staff build in it.
 *
 * @param nodeId     the farm node the field belongs to; a node has at most one field
 * @param world      the name of the world the region is in
 * @param region     the WorldGuard region's id, in lower case as WorldGuard keeps it
 * @param baseBlocks the floor blocks; a block is usable when it is one of these and has free space above
 */
public record Field(String nodeId, String world, String region, List<BlockText> baseBlocks) {
    public Field {
        Objects.requireNonNull(nodeId, "nodeId");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(region, "region");
        baseBlocks = List.copyOf(baseBlocks);
        if (baseBlocks.isEmpty()) {
            throw new IllegalArgumentException("A field needs at least one base block");
        }
    }

    /** @return whether a block in the world is one of this field's floor blocks */
    public boolean isBase(BlockText actual) {
        return baseBlocks.stream().anyMatch(base -> base.covers(actual));
    }
}
