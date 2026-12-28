package org.skysongdev.skysongEconomy.api.nodes;

import java.time.Instant;
import java.util.Objects;

/**
 * What a farm node's field shows: the look of what is planted, drawn into the node's WorldGuard
 * region. Fields are only for show; harvesting stays at the node.
 *
 * @param nodeId     the farm node
 * @param resourceId the farm resource that is planted, such as {@code wheat}
 * @param lookId     the look that was drawn, a file in {@code nodes/fields/looks}
 * @param world      the name of the world the field is in
 * @param blocks     how many blocks the look changes in the field: swapped ground and every block of every piece
 * @param at         when it finished filling or emptying
 */
public record FarmFieldInfo(String nodeId, String resourceId, String lookId, String world, int blocks, Instant at) {
    public FarmFieldInfo {
        Objects.requireNonNull(nodeId, "nodeId");
        Objects.requireNonNull(resourceId, "resourceId");
        Objects.requireNonNull(lookId, "lookId");
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(at, "at");
    }
}
