package org.skysongdev.skysongEconomy.api.nodes;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * A farm node's field finished emptying: what the look placed is gone and the floor is as staff
 * built it. Fired on the main thread once the last block is back, after the primer was taken out
 * or given back, or the field or its node was removed.
 */
public final class FarmFieldClearedEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final FarmFieldInfo field;
    private final int blocksRestored;
    private final int blocksLeftAlone;

    public FarmFieldClearedEvent(@NotNull FarmFieldInfo field, int blocksRestored, int blocksLeftAlone) {
        this.field = Objects.requireNonNull(field, "field");
        this.blocksRestored = blocksRestored;
        this.blocksLeftAlone = blocksLeftAlone;
    }

    /** @return the field and what it showed */
    public @NotNull FarmFieldInfo getField() {
        return field;
    }

    /** @return how many blocks were put back to what they were before */
    public int getBlocksRestored() {
        return blocksRestored;
    }

    /** @return how many blocks stayed as they are because someone changed them after they were placed */
    public int getBlocksLeftAlone() {
        return blocksLeftAlone;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
