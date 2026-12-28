package org.skysongdev.skysongEconomy.nodes.field.server;

import org.skysongdev.skysongEconomy.nodes.field.look.FurnitureFinder;
import org.skysongdev.skysongEconomy.nodes.field.render.FurnitureWorld;

/**
 * What the custom block plugins on the server give fields: their blocks and their furniture.
 *
 * @param blocks    the plugins' custom blocks
 * @param furniture stands furniture in the world and takes it out
 * @param finder    finds furniture in a box, for saving schematics
 */
public record CustomContent(BlockSources blocks, FurnitureWorld furniture, FurnitureFinder finder) {
    /** A server without a custom block plugin. */
    public static final CustomContent NONE = new CustomContent(BlockSources.NONE, FurnitureWorld.NONE,
            FurnitureFinder.NONE);
}
