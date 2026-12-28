package org.skysongdev.skysongEconomy.nodes.field.server;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Server;
import org.bukkit.World;
import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.FieldSettings;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldEffects;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Plays the sound and particles {@code nodes/fields/settings.yml} names when pieces appear or go:
 * a puff of particles on every piece, and the sound once per tick at the first of them, so a wave
 * of six pieces is one sound, not six. A name the server doesn't know plays nothing.
 */
public final class ServerFieldEffects implements FieldEffects {
    private static final int PARTICLES_PER_PIECE = 4;
    private static final double PARTICLE_SPREAD = 0.25;

    private final Server server;
    private final Supplier<FieldSettings> settings;

    /** @param settings the settings in use, read each time so a reload applies at once */
    public ServerFieldEffects(Server server, Supplier<FieldSettings> settings) {
        this.server = server;
        this.settings = settings;
    }

    @Override
    public void changed(String worldName, List<FieldCell> pieces, boolean appeared) {
        World world = server.getWorld(worldName);
        if (world == null || pieces.isEmpty()) {
            return;
        }
        FieldSettings.Animation animation = settings.get().animation();
        String sound = appeared ? animation.populateSound() : animation.clearSound();
        if (!sound.isEmpty() && animation.volume() > 0) {
            world.playSound(centre(world, pieces.get(0)), sound, animation.volume(), 1f);
        }
        Particle particle = particle(appeared ? animation.populateParticle() : animation.clearParticle());
        if (particle != null) {
            for (FieldCell piece : pieces) {
                world.spawnParticle(particle, centre(world, piece), PARTICLES_PER_PIECE, PARTICLE_SPREAD,
                        PARTICLE_SPREAD, PARTICLE_SPREAD, 0);
            }
        }
    }

    private static Location centre(World world, FieldCell block) {
        return new Location(world, block.x() + 0.5, block.y() + 0.5, block.z() + 0.5);
    }

    /** @return the particle of that name; {@code null} for no name, an unknown one, or one that needs extra data */
    private static Particle particle(String name) {
        if (name.isEmpty()) {
            return null;
        }
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        Particle particle = key == null ? null : Registry.PARTICLE_TYPE.get(key);
        return particle != null && particle.getDataType() == Void.class ? particle : null;
    }
}
