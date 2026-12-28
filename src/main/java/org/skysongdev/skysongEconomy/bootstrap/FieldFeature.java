package org.skysongdev.skysongEconomy.bootstrap;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.skysongdev.skysongEconomy.business.BusinessService;
import org.skysongdev.skysongEconomy.commands.SubCommand;
import org.skysongdev.skysongEconomy.commands.node.FieldCommand;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.YamlFiles;
import org.skysongdev.skysongEconomy.data.database.AsyncFieldRepository;
import org.skysongdev.skysongEconomy.data.database.AsyncPlantedFieldRepository;
import org.skysongdev.skysongEconomy.data.database.BackgroundWriter;
import org.skysongdev.skysongEconomy.data.database.ConnectionProvider;
import org.skysongdev.skysongEconomy.data.database.SqlFieldRepository;
import org.skysongdev.skysongEconomy.data.database.SqlPlantedFieldRepository;
import org.skysongdev.skysongEconomy.data.database.StorageException;
import org.skysongdev.skysongEconomy.events.BukkitFieldEvents;
import org.skysongdev.skysongEconomy.integration.worldguard.WorldGuardRegions;
import org.skysongdev.skysongEconomy.listeners.FieldGuardListener;
import org.skysongdev.skysongEconomy.messaging.Messenger;
import org.skysongdev.skysongEconomy.nodes.Node;
import org.skysongdev.skysongEconomy.nodes.NodeService;
import org.skysongdev.skysongEconomy.nodes.NodeTables;
import org.skysongdev.skysongEconomy.nodes.farm.FarmPlots;
import org.skysongdev.skysongEconomy.nodes.farm.FarmResource;
import org.skysongdev.skysongEconomy.nodes.farm.Planting;
import org.skysongdev.skysongEconomy.nodes.field.FieldRegions;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;
import org.skysongdev.skysongEconomy.nodes.field.FieldSettings;
import org.skysongdev.skysongEconomy.nodes.field.FieldSettingsParser;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.look.FieldFiles;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldDisplay;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldGuard;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldRenderer;
import org.skysongdev.skysongEconomy.nodes.field.server.FieldOutline;
import org.skysongdev.skysongEconomy.nodes.field.server.ServerBlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.server.ServerFieldCanvas;
import org.skysongdev.skysongEconomy.nodes.field.server.ServerFieldEffects;

import java.security.SecureRandom;
import java.time.Clock;
import org.skysongdev.skysongEconomy.commands.node.SchematicCommand;
import org.skysongdev.skysongEconomy.commands.node.SchematicTools;
import org.skysongdev.skysongEconomy.integration.worldedit.WorldEditSelections;
import org.skysongdev.skysongEconomy.nodes.field.look.SchematicCapture;
import org.skysongdev.skysongEconomy.nodes.field.look.SchematicFolder;
import org.skysongdev.skysongEconomy.nodes.field.look.SelectionSource;
import java.util.List;
import org.skysongdev.skysongEconomy.nodes.field.animal.FieldHerds;
import org.skysongdev.skysongEconomy.nodes.field.server.ServerAnimalWorld;
import org.skysongdev.skysongEconomy.listeners.FieldAnimalListener;
import org.skysongdev.skysongEconomy.nodes.field.render.PlantedField;
import org.skysongdev.skysongEconomy.nodes.field.Field;
import org.bukkit.scheduler.BukkitScheduler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.skysongdev.skysongEconomy.nodes.field.server.BlockSources;
import org.skysongdev.skysongEconomy.nodes.field.server.CustomContent;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldFurnishing;
import org.skysongdev.skysongEconomy.integration.craftengine.CraftEngineFields;
import java.util.concurrent.atomic.AtomicBoolean;
import org.skysongdev.skysongEconomy.calendar.CalendarClock;
import org.skysongdev.skysongEconomy.nodes.field.look.SeasonalLooks;
import org.bukkit.World;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Builds farm node fields and connects them to the server: {@code nodes/fields/settings.yml}, the
 * looks and schematics, the WorldGuard regions, storage, drawing what is planted, keeping the
 * drawn blocks as placed, the fields' animals, and the {@code /skyeco node field} and {@code schematic} commands. Fields are optional: they stay off, and everything else
 * about nodes works as usual, when the settings turn them off or can't be read, or when
 * WorldGuard is not installed.
 * <p>
 * No WorldGuard class is loaded until WorldGuard is known to be enabled, so the plugin starts
 * without it. The same goes for WorldEdit and for CraftEngine, whose custom blocks fields can use
 * when it is installed.
 */
public final class FieldFeature {
    /** The WorldGuard plugin's name, as plugin.yml's {@code softdepend} lists it. */
    public static final String WORLD_GUARD = "WorldGuard";
    /** The WorldEdit plugin's name, as plugin.yml's {@code softdepend} lists it. */
    public static final String WORLD_EDIT = "WorldEdit";
    /** The CraftEngine plugin's name, as plugin.yml's {@code softdepend} lists it. */
    public static final String CRAFT_ENGINE = "CraftEngine";
    /** How often animals whose chunk has loaded are looked for: once a second. */
    private static final long SWEEP_TICKS = 20L;
    /** How often fields that wait to change with the season are checked for someone near: every 5 seconds. */
    private static final long SEASON_TICKS = 100L;

    private FieldFeature() {
    }

    /**
     * What fields need from the nodes system they are part of. Nodes, plantings and node files
     * must be loaded already.
     *
     * @param connections the nodes' database connection, which fields share
     * @param writer      runs saves off the server thread
     * @param plots       what is planted in each farm node
     * @param tables      the farm resources, which name their looks
     * @param calendar    the IC calendar, which seasonal looks follow; {@link CalendarClock#NONE} without one
     */
    public record Inputs(JavaPlugin plugin, YamlFiles configFiles, ConnectionProvider connections,
                         BackgroundWriter writer, NodeService nodes, BusinessService businesses, Messenger messenger,
                         FarmPlots plots, NodeTables tables, CalendarClock calendar) {
    }

    /**
     * The running fields.
     *
     * @param commands the {@code field} and {@code schematic} commands to put under {@code /skyeco node}
     * @param reload  reads the settings, looks and schematics again, for {@code /skyeco node reload}.
     *                Fields already drawn keep what they show; planted ones with nothing drawn are drawn.
     * @param stop    finishes at once every field that is still filling or emptying; call it on
     *                shutdown, before the database connection closes
     */
    public record Running(List<SubCommand> commands, Runnable reload, Runnable stop) {
    }

    /**
     * Reads the settings and the look files, loads every field and what is drawn in it, finishes
     * drawings a restart interrupted, and starts following plantings.
     *
     * @return the running fields; empty, with a console line saying why, when fields are off
     */
    public static Optional<Running> start(Inputs inputs) {
        JavaPlugin plugin = inputs.plugin();
        Logger logger = plugin.getLogger();
        // What CraftEngine's reload does is only known further down, once fields run.
        AtomicReference<Runnable> customBlocksLoaded = new AtomicReference<>(() -> { });
        CustomContent custom = connectCustomContent(plugin, logger, inputs.messenger(),
                () -> customBlocksLoaded.get().run());
        BlockSources sources = custom.blocks();
        BlockChecker blocks = new ServerBlockChecker(plugin.getServer(), sources);
        FieldSettingsParser settingsParser = new FieldSettingsParser(blocks);
        AtomicReference<FieldSettings> settings = new AtomicReference<>();
        try {
            settings.set(settingsParser.parse(inputs.configFiles().load(FieldSettingsParser.FILE)));
        } catch (ConfigException e) {
            logger.severe("Farm node fields are off until this is fixed: " + e.getMessage());
            return Optional.empty();
        }
        if (!settings.get().enabled()) {
            logger.info("Farm node fields are turned off in " + FieldSettingsParser.FILE);
            return Optional.empty();
        }
        Optional<FieldRegions> regions = connectRegions(plugin, logger);
        if (regions.isEmpty()) {
            return Optional.empty();
        }

        FieldFiles files = new FieldFiles(plugin.getDataFolder().toPath(), blocks, FieldFeature::entityExists,
                logger::warning, inputs.calendar()::names);
        AtomicReference<FieldFiles.Loaded> loaded = new AtomicReference<>(files.load());
        logLoaded(logger, loaded.get(), inputs.tables());

        ServerFieldCanvas canvas = new ServerFieldCanvas(plugin.getServer(), sources);
        FieldRenderer renderer = new FieldRenderer(canvas, block -> settings.get().isEmpty(block),
                new AsyncPlantedFieldRepository(new SqlPlantedFieldRepository(inputs.connections(), logger),
                        inputs.writer()),
                new ServerFieldEffects(plugin.getServer(), settings::get));
        // Fields are scanned as if nothing were drawn in them, so a planted field keeps its cells.
        FieldService fields = new FieldService(regions.get(), renderer.underneath(), settings::get, blocks,
                new AsyncFieldRepository(new SqlFieldRepository(inputs.connections(), logger), inputs.writer()));
        FieldDisplay display = new FieldDisplay(fields, renderer, settings::get,
                new FieldDisplay.Sources(
                        nodeId -> inputs.nodes().find(nodeId).flatMap(inputs.plots()::planting).map(Planting::resourceId),
                        resourceId -> inputs.tables().farmResources().find(resourceId).flatMap(FarmResource::field),
                        lookId -> loaded.get().looks().find(lookId),
                        nodeId -> inputs.nodes().find(nodeId).flatMap(Node::position),
                        // A node with calendar modifiers switched off is a greenhouse: no seasons there.
                        (nodeId, look) -> inputs.nodes().find(nodeId).filter(Node::modifiersEnabled)
                                .map(node -> SeasonalLooks.showing(look, inputs.calendar().today(),
                                        inputs.calendar().names(), id -> loaded.get().looks().find(id)))
                                .orElse(look),
                        drawn -> isNear(plugin, drawn)),
                new SecureRandom()::nextLong, logger::warning);
        try {
            logger.info("Loaded " + fields.loadAll() + " farm node field(s), " + renderer.loadAll() + " of them drawn");
        } catch (StorageException e) {
            logger.log(Level.SEVERE, "Farm node fields could not be loaded from the database", e);
        }
        // A field's animals arrive when it has filled and leave when it starts to empty.
        FieldHerds herds = new FieldHerds(new ServerAnimalWorld(plugin), nodeId -> animalsRefused(plugin,
                inputs.messenger(), nodeId, fields.find(nodeId).map(Field::region).orElse("?")));
        renderer.addListener(herds);
        // So does its furniture.
        renderer.addListener(new FieldFurnishing(custom.furniture(), (field, count) -> logger.warning(count
                + " furniture of node " + field.nodeId() + "'s field could not be placed: the look "
                + field.lookId() + " names furniture or a variant that " + CRAFT_ENGINE + " does not have")));
        // Other plugins hear when a field has finished filling or emptying.
        renderer.addListener(new BukkitFieldEvents(plugin.getServer().getPluginManager(), Clock.systemUTC()));
        // A deleted node's field goes with it; a field that changes is drawn anew; a planting that
        // changes shows in the field.
        inputs.nodes().addListener(fields);
        fields.addListener(display::redraw);
        inputs.plots().addListener(display::sync);
        // Field blocks stay as placed: nothing grows, decays, flows or is broken.
        plugin.getServer().getPluginManager().registerEvents(
                new FieldGuardListener(new FieldGuard(renderer, settings::get), inputs.messenger()), plugin);
        // Drawings a restart interrupted are finished once every custom block can be placed.
        AtomicBoolean started = new AtomicBoolean();
        Runnable startDrawing = () -> {
            if (sources.allReady() && started.compareAndSet(false, true)) {
                display.start();
                // The season may have changed while the server was off.
                display.seasonChanged();
            }
        };
        startDrawing.run();
        // Fields fill and empty a few pieces per tick.
        plugin.getServer().getScheduler().runTaskTimer(plugin, renderer::tick, 1L, 1L);
        startAnimals(plugin, renderer, herds, settings.get().animals());
        // A new IC day, or a calendar reload, can bring another seasonal look. Fields nobody is
        // near change when someone comes near.
        inputs.calendar().whenDayChanges(() -> {
            if (started.get()) {
                display.seasonChanged();
            }
        });
        plugin.getServer().getScheduler().runTaskTimer(plugin, display::redrawWaiting, SEASON_TICKS, SEASON_TICKS);

        Runnable reloadFiles = () -> {
            loaded.set(files.load());
            logLoaded(logger, loaded.get(), inputs.tables());
            // A planted field whose look only now exists is drawn; fields already drawn stay.
            if (started.get()) {
                display.syncAll();
                display.seasonChanged();
            }
        };
        Runnable reload = () -> {
            try {
                settings.set(settingsParser.parse(inputs.configFiles().load(FieldSettingsParser.FILE)));
            } catch (ConfigException e) {
                logger.severe("The field settings in use stay as they were: " + e.getMessage());
            }
            reloadFiles.run();
        };
        // Custom blocks exist from now on, or have changed: the files that name them are read again.
        customBlocksLoaded.set(() -> {
            reload.run();
            startDrawing.run();
        });
        SubCommand fieldCommand = new FieldCommand(inputs.nodes(), inputs.businesses(), inputs.messenger(), fields,
                regions.get(), settings::get, new FieldOutline(plugin), renderer::find, herds::present, display,
                () -> inputs.tables().farmResources().all().stream().filter(resource -> resource.field().isPresent())
                        .map(FarmResource::id).toList());
        SchematicTools tools = new SchematicTools(new SchematicFolder(plugin.getDataFolder().toPath()),
                new SchematicCapture(canvas, block -> settings.get().isEmpty(block), custom.finder()), connectSelections(plugin, logger),
                () -> loaded.get().schematics(), () -> loaded.get().looks(), reloadFiles, canvas);
        SubCommand schematicCommand = new SchematicCommand(inputs.nodes(), inputs.businesses(), inputs.messenger(), tools);
        return Optional.of(new Running(List.of(fieldCommand, schematicCommand), reload, () -> {
            renderer.finishAll();
            herds.releaseAll();
        }));
    }

    /**
     * @param loaded run each time a custom block plugin has loaded its blocks
     * @return the blocks and furniture of the custom block plugins that are installed; none when there is none
     */
    private static CustomContent connectCustomContent(JavaPlugin plugin, Logger logger, Messenger messenger,
                                                      Runnable loaded) {
        Plugin craftEngine = plugin.getServer().getPluginManager().getPlugin(CRAFT_ENGINE);
        if (craftEngine == null || !craftEngine.isEnabled()) {
            return CustomContent.NONE;
        }
        try {
            CustomContent custom = CraftEngineFields.connect(plugin, messenger, loaded);
            logger.info("Connected to " + CRAFT_ENGINE + " " + craftEngine.getPluginMeta().getVersion()
                    + " for custom blocks and furniture in farm node fields"
                    + (custom.blocks().allReady() ? "" : "; fields are drawn once it has loaded its blocks"));
            return custom;
        } catch (RuntimeException | LinkageError e) {
            logger.log(Level.SEVERE, "Fields can't use custom blocks or furniture: " + CRAFT_ENGINE
                    + " could not be used", e);
            return CustomContent.NONE;
        }
    }

    /** @return the players' WorldEdit selections; empty, with a console line saying why, when WorldEdit can't be used */
    private static Optional<SelectionSource> connectSelections(JavaPlugin plugin, Logger logger) {
        Plugin worldEdit = plugin.getServer().getPluginManager().getPlugin(WORLD_EDIT);
        if (worldEdit == null || !worldEdit.isEnabled()) {
            logger.info(WORLD_EDIT + " is not installed: schematics can't be saved from a selection");
            return Optional.empty();
        }
        try {
            return Optional.of(new WorldEditSelections(plugin.getServer()));
        } catch (RuntimeException | LinkageError e) {
            logger.log(Level.SEVERE, "Schematics can't be saved from a selection: " + WORLD_EDIT + " could not be used", e);
            return Optional.empty();
        }
    }

    /**
     * Keeps the animals of the fields that are already planted, protects them, and starts the
     * three checks: the border, the sweep for animals whose chunk loaded, and the respawn of
     * missing ones. The check intervals are read once, at start.
     */
    private static void startAnimals(JavaPlugin plugin, FieldRenderer renderer, FieldHerds herds,
                                     FieldSettings.Animals timing) {
        plugin.getServer().getPluginManager().registerEvents(
                new FieldAnimalListener(ServerAnimalWorld.markKey(plugin), herds), plugin);
        renderer.all().stream()
                .filter(field -> field.state() == PlantedField.State.PLANTED && !herds.keeps(field.nodeId()))
                .forEach(herds::keep);
        BukkitScheduler scheduler = plugin.getServer().getScheduler();
        scheduler.runTaskTimer(plugin, herds::checkBorders, 1L, Math.max(1, timing.borderCheckTicks()));
        scheduler.runTaskTimer(plugin, herds::sweep, SWEEP_TICKS, SWEEP_TICKS);
        long respawnTicks = Math.max(1, timing.respawnCheckMinutes()) * 60L * 20L;
        scheduler.runTaskTimer(plugin, herds::respawnMissing, respawnTicks, respawnTicks);
    }

    /** Tells the console and the staff online that the server refused to spawn a field's animals. */
    private static void animalsRefused(JavaPlugin plugin, Messenger messenger, String nodeId, String region) {
        plugin.getLogger().warning("The animals of node " + nodeId + "'s field could not be spawned: something cancels"
                + " plugin spawns in the region " + region + ". Allow the mob-spawning flag there, or set"
                + " mobs.block-plugin-spawning: false in WorldGuard's config.");
        Component message = messenger.render("node.field.animals-refused", Placeholder.unparsed("id", nodeId),
                Placeholder.unparsed("region", region));
        plugin.getServer().getOnlinePlayers().stream()
                .filter(player -> player.hasPermission(FieldGuard.STAFF_PERMISSION))
                .forEach(player -> messenger.send(player, message));
    }

    /** @return whether a chunk that holds a block of the drawing is loaded; a drawing without blocks counts as near */
    private static boolean isNear(JavaPlugin plugin, PlantedField drawn) {
        World world = plugin.getServer().getWorld(drawn.journal().world());
        if (world == null) {
            return false;
        }
        return drawn.journal().entries().isEmpty() || drawn.journal().entries().stream()
                .anyMatch(entry -> world.isChunkLoaded(entry.x() >> 4, entry.z() >> 4));
    }

    /** Says what loaded, and warns about each farm resource whose look is missing. */
    private static void logLoaded(Logger logger, FieldFiles.Loaded loaded, NodeTables tables) {
        logger.info("Loaded " + loaded.looks().size() + " field look(s) and " + loaded.schematics().size()
                + " field schematic(s)");
        for (FarmResource resource : tables.farmResources().all()) {
            resource.field().filter(look -> loaded.looks().find(look).isEmpty()).ifPresent(look -> logger.warning(
                    "The farm resource " + resource.id() + " names the field look '" + look
                            + "', which is not in nodes/fields/looks: planting it shows nothing"));
        }
    }

    /** @return whether the server has an entity type of that lower-case name */
    private static boolean entityExists(String name) {
        NamespacedKey key = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        return key != null && Registry.ENTITY_TYPE.get(key) != null;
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
