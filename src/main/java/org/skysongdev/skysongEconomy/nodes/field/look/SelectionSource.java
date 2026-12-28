package org.skysongdev.skysongEconomy.nodes.field.look;

import java.util.Optional;
import java.util.UUID;

/**
 * The box a player has selected to save as a schematic. The server's implementation reads the
 * player's WorldEdit selection; nothing else in the field code knows WorldEdit.
 */
@FunctionalInterface
public interface SelectionSource {
    /**
     * @param player the player's unique id
     * @return the box around what the player has selected; empty when they are offline or have
     *         not selected two corners
     */
    Optional<SchematicCapture.Box> selection(UUID player);
}
