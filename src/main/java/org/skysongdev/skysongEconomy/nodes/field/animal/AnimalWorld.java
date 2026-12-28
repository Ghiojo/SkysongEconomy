package org.skysongdev.skysongEconomy.nodes.field.animal;

import org.skysongdev.skysongEconomy.nodes.field.render.FieldJournal;

import java.util.Optional;

/**
 * The server as the herd rules use it. The server's implementation spawns vanilla entities and
 * marks each with its node's id; another mob plugin would be one more implementation.
 */
public interface AnimalWorld {
    /**
     * Spawns one field animal with its feet at that place.
     *
     * @param world  the world's name
     * @param animal what it is: type, baby, silent, still
     * @param nodeId the node whose field it belongs to, which it is marked with
     * @return the animal; empty when the server refused the spawn, for example because a region
     *         plugin cancels plugin spawns there, or the world isn't loaded
     */
    Optional<AnimalBody> spawn(String world, double x, double y, double z, FieldJournal.Animal animal, String nodeId);

    /**
     * @param world the world's name
     * @return whether the chunk that holds that block column is loaded, so an animal can be there
     */
    boolean isLoaded(String world, int blockX, int blockZ);
}
