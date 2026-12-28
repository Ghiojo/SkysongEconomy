package org.skysongdev.skysongEconomy.nodes.field.render;

import org.skysongdev.skysongEconomy.nodes.field.FieldSettings;

import java.util.function.Supplier;

/**
 * Decides what is protected in planted fields. A block is a field's from the moment the journal
 * that names it is saved until the field is cleared: the ground the look swapped and every block
 * of every piece. The floor around the field and the air between pieces are not: they are staff's
 * build, and WorldGuard protects them as it protects the rest of the region.
 * <p>
 * Staff may always change field blocks. Clearing only puts back blocks that still are what the
 * plugin placed, so such a change is kept.
 */
public final class FieldGuard {
    /** The staff permission that lets a player change field blocks; the node commands' own. */
    public static final String STAFF_PERMISSION = "skysongeconomy.nodes";
    /** The {@code messages.yml} key a player is shown when a change is refused. */
    public static final String PROTECTED_MESSAGE = "node.field.protected";

    private final FieldRenderer renderer;
    private final Supplier<FieldSettings> settings;

    /** @param settings the settings in use, read each time so a reload applies at once */
    public FieldGuard(FieldRenderer renderer, Supplier<FieldSettings> settings) {
        this.renderer = renderer;
        this.settings = settings;
    }

    /**
     * @param world the world's name
     * @return whether a planted field changed that block
     */
    public boolean isFieldBlock(String world, int x, int y, int z) {
        return renderer.isFieldBlock(world, x, y, z);
    }

    /**
     * @param staff whether the player has {@link #STAFF_PERMISSION}
     * @return whether that player may break, place into or use a field block: staff always, others
     *         only when {@code players-may-break} is on in {@code nodes/fields/settings.yml}
     */
    public boolean mayChange(boolean staff) {
        return staff || settings.get().playersMayBreak();
    }
}
