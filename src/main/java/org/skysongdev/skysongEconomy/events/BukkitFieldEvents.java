package org.skysongdev.skysongEconomy.events;

import org.bukkit.plugin.PluginManager;
import org.skysongdev.skysongEconomy.api.nodes.FarmFieldClearedEvent;
import org.skysongdev.skysongEconomy.api.nodes.FarmFieldPopulatedEvent;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldRenderer;
import org.skysongdev.skysongEconomy.nodes.field.render.PlantedField;

import java.time.Clock;

/** Fires {@link FarmFieldPopulatedEvent} and {@link FarmFieldClearedEvent}. */
public final class BukkitFieldEvents implements FieldRenderer.Listener {
    private final PluginManager plugins;
    private final Clock clock;

    public BukkitFieldEvents(PluginManager plugins, Clock clock) {
        this.plugins = plugins;
        this.clock = clock;
    }

    @Override
    public void populated(PlantedField field, FieldRenderer.Result result) {
        plugins.callEvent(new FarmFieldPopulatedEvent(PublicTypes.field(field, clock.instant()), result.changed(),
                result.skipped()));
    }

    @Override
    public void cleared(PlantedField field, FieldRenderer.Result result) {
        plugins.callEvent(new FarmFieldClearedEvent(PublicTypes.field(field, clock.instant()), result.changed(),
                result.leftAlone()));
    }
}
