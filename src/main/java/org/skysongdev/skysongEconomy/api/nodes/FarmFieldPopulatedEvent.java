package org.skysongdev.skysongEconomy.api.nodes;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * A farm node's field finished filling with the look of what is planted there. Fired on the main
 * thread once the last block is placed, which is a moment after planting when fields animate.
 * Fields a restart finished drawing fire too.
 */
public final class FarmFieldPopulatedEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final FarmFieldInfo field;
    private final int blocksPlaced;
    private final int piecesLeftOut;

    public FarmFieldPopulatedEvent(@NotNull FarmFieldInfo field, int blocksPlaced, int piecesLeftOut) {
        this.field = Objects.requireNonNull(field, "field");
        this.blocksPlaced = blocksPlaced;
        this.piecesLeftOut = piecesLeftOut;
    }

    /** @return the field and what it shows */
    public @NotNull FarmFieldInfo getField() {
        return field;
    }

    /** @return how many blocks were placed; fewer than the field's blocks when something was in the way */
    public int getBlocksPlaced() {
        return blocksPlaced;
    }

    /** @return how many pieces of the look were left out because their space was taken */
    public int getPiecesLeftOut() {
        return piecesLeftOut;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
