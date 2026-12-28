package org.skysongdev.skysongEconomy.bootstrap;

import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.skysongdev.skysongEconomy.business.BusinessService;
import org.skysongdev.skysongEconomy.commands.SubCommand;
import org.skysongdev.skysongEconomy.commands.node.FieldCommand;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.YamlFiles;
import org.skysongdev.skysongEconomy.data.database.AsyncFieldRepository;
import org.skysongdev.skysongEconomy.data.database.BackgroundWriter;
import org.skysongdev.skysongEconomy.data.database.ConnectionProvider;
import org.skysongdev.skysongEconomy.data.database.SqlFieldRepository;
import org.skysongdev.skysongEconomy.data.database.StorageException;
import org.skysongdev.skysongEconomy.integration.worldguard.WorldGuardRegions;
import org.skysongdev.skysongEconomy.messaging.Messenger;
import org.skysongdev.skysongEconomy.nodes.NodeService;
import org.skysongdev.skysongEconomy.nodes.field.FieldRegions;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;
import org.skysongdev.skysongEconomy.nodes.field.FieldSettings;
import org.skysongdev.skysongEconomy.nodes.field.FieldSettingsParser;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.server.FieldOutline;
import org.skysongdev.skysongEconomy.nodes.field.server.ServerBlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.server.ServerFieldWorld;

import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Builds farm node fields and connects them to the server: {@code nodes/fields/settings.yml}, the
 * WorldGuard regions, storage and the {@code /skyeco node field} commands. Fields are optional:
 * they stay off, and everything else about nodes works as usual, when the settings turn them off
 * or can't be read, or when WorldGuard is not installed.
 * <p>
 * No WorldGuard class is loaded until WorldGuard is known to be enabled, so the plugin starts
 * without it.
 */
public final class FieldFeature {
    /** The WorldGuard plugin's name, as plugin.yml's {@code softdepend} lists it. */
    public static final String WORLD_GUARD = "WorldGuard";

    private FieldFeature() {
    }

    /**
     * What fields need from the nodes system they are part of.
     *
     * @param connections the nodes' database connection, which fields share
     * @param writer      runs saves off the server thread
     */
    public record Inputs(JavaPlugin plugin, YamlFiles configFiles, ConnectionProvider connections,
                         BackgroundWriter writer, NodeService nodes, BusinessService businesses, Messenger messenger) {
    }

    /**
     * Reads the settings, loads every field and starts following the nodes.
     *
     * @return the {@code field} command to put under {@code /skyeco node}; empty, with a console
     *         line saying why, when fields are off
     */
    public static Optional<SubCommand> start(Inputs inputs) {
        JavaPlugin plugin = inputs.plugin();
        Logger logger = plugin.getLogger();
        BlockChecker blocks = new ServerBlockChecker(plugin.getServer());
        FieldSettings settings;
        try {
            settings = new FieldSettingsParser(blocks).parse(inputs.configFiles().load(FieldSettingsParser.FILE));
        } catch (ConfigException e) {
            logger.severe("Farm node fields are off until this is fixed: " + e.getMessage());
            return Optional.empty();
        }
        if (!settings.enabled()) {
            logger.info("Farm node fields are turned off in " + FieldSettingsParser.FILE);
            return Optional.empty();
        }
        Optional<FieldRegions> regions = connectRegions(plugin, logger);
        if (regions.isEmpty()) {
            return Optional.empty();
        }
        FieldService fields = new FieldService(regions.get(), new ServerFieldWorld(plugin.getServer()), () -> settings,
                blocks, new AsyncFieldRepository(new SqlFieldRepository(inputs.connections(), logger), inputs.writer()));
        try {
            logger.info("Loaded " + fields.loadAll() + " farm node field(s)");
        } catch (StorageException e) {
            logger.log(Level.SEVERE, "Farm node fields could not be loaded from the database", e);
        }
        // A deleted node's field goes with it.
        inputs.nodes().addListener(fields);
        return Optional.of(new FieldCommand(inputs.nodes(), inputs.businesses(), inputs.messenger(), fields,
                regions.get(), () -> settings, new FieldOutline(plugin)));
    }

    /** @return WorldGuard's regions; empty, with an info line or a console error saying why, when it can't be used */
    private static Optional<FieldRegions> connectRegions(JavaPlugin plugin, Logger logger) {
        Plugin worldGuard = plugin.getServer().getPluginManager().getPlugin(WORLD_GUARD);
        if (worldGuard == null || !worldGuard.isEnabled()) {
            logger.info(WORLD_GUARD + " is not installed: farm nodes have no fields");
            return Optional.empty();
        }
        try {
            FieldRegions regions = new WorldGuardRegions(plugin.getServer());
            logger.info("Connected to " + WORLD_GUARD + " " + worldGuard.getPluginMeta().getVersion()
                    + " for farm node fields");
            return Optional.of(regions);
        } catch (RuntimeException | LinkageError e) {
            logger.log(Level.SEVERE, "Farm nodes have no fields: " + WORLD_GUARD + " could not be used", e);
            return Optional.empty();
        }
    }
}
