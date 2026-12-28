package org.skysongdev.skysongEconomy.nodes.field.server;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.FieldGrid;

import java.util.List;

/**
 * Shows a field's cells to one player for a few seconds, as particles above each floor block:
 * one colour for the cells on the field's edge and another for the rest. Only that player sees
 * them, and only the cells near them are drawn.
 */
public final class FieldOutline {
    /** How long the cells stay shown. */
    public static final int SECONDS = 15;

    private static final int TICKS_BETWEEN_DRAWS = 10;
    private static final int DRAW_DISTANCE = 48;
    private static final Particle.DustOptions EDGE = new Particle.DustOptions(Color.fromRGB(0xFFAA00), 1.2f);
    private static final Particle.DustOptions INSIDE = new Particle.DustOptions(Color.fromRGB(0x55FF55), 1.0f);

    private final Plugin plugin;

    public FieldOutline(Plugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Starts showing the cells. It stops by itself after {@link #SECONDS}, or when the player
     * leaves the server or the world.
     *
     * @param world the name of the world the field is in
     */
    public void show(Player player, String world, FieldGrid grid) {
        List<FieldCell> cells = List.copyOf(grid.cells());
        new BukkitRunnable() {
            private int draws = SECONDS * 20 / TICKS_BETWEEN_DRAWS;

            @Override
            public void run() {
                if (draws-- <= 0 || !player.isOnline() || !player.getWorld().getName().equals(world)) {
                    cancel();
                    return;
                }
                Location eyes = player.getLocation();
                for (FieldCell cell : cells) {
                    double x = cell.x() + 0.5;
                    double y = cell.y() + 1.15;
                    double z = cell.z() + 0.5;
                    if (Math.abs(x - eyes.getX()) > DRAW_DISTANCE || Math.abs(z - eyes.getZ()) > DRAW_DISTANCE) {
                        continue;
                    }
                    player.spawnParticle(Particle.DUST, x, y, z, 1, 0, 0, 0, 0, grid.ring(cell) == 1 ? EDGE : INSIDE);
                }
            }
        }.runTaskTimer(plugin, 0L, TICKS_BETWEEN_DRAWS);
    }
}
