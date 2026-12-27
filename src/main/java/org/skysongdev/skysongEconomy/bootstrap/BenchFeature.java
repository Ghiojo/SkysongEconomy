package org.skysongdev.skysongEconomy.bootstrap;

import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.skysongdev.skysongEconomy.api.benches.BusinessBenches;
import org.skysongdev.skysongEconomy.business.bench.BenchAccess;
import org.skysongdev.skysongEconomy.business.bench.BenchLookup;
import org.skysongdev.skysongEconomy.business.bench.BenchRegistry;
import org.skysongdev.skysongEconomy.business.bench.BenchService;
import org.skysongdev.skysongEconomy.business.bench.BenchSettings;
import org.skysongdev.skysongEconomy.business.bench.BenchSettingsParser;
import org.skysongdev.skysongEconomy.business.craftyield.CraftYieldService;
import org.skysongdev.skysongEconomy.business.craftyield.CraftYieldSettings;
import org.skysongdev.skysongEconomy.business.craftyield.CraftYieldSettingsParser;
import org.skysongdev.skysongEconomy.business.craftyield.YieldValueParser;
import org.skysongdev.skysongEconomy.character.CharacterDirectory;
import org.skysongdev.skysongEconomy.character.SkillCatalog;
import org.skysongdev.skysongEconomy.character.SkillLevels;
import org.skysongdev.skysongEconomy.commands.business.BusinessCommand;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.YamlFiles;
import org.skysongdev.skysongEconomy.data.database.AsyncBenchRepository;
import org.skysongdev.skysongEconomy.data.database.BackgroundWriter;
import org.skysongdev.skysongEconomy.data.database.ConnectionProvider;
import org.skysongdev.skysongEconomy.data.database.DatabaseSettings;
import org.skysongdev.skysongEconomy.data.database.SqlBenchRepository;
import org.skysongdev.skysongEconomy.data.database.StorageException;
import org.skysongdev.skysongEconomy.events.BukkitBenchEvents;
import org.skysongdev.skysongEconomy.integration.ApiVersion;
import org.skysongdev.skysongEconomy.integration.skysongcrafting.CraftYieldListener;
import org.skysongdev.skysongEconomy.integration.skysongcrafting.SkysongCraftingBenches;
import org.skysongdev.skysongEconomy.integration.skysongcrafting.WorkstationAccessListener;
import org.skysongdev.skysongEconomy.integration.skysongcrafting.WorkstationRemovalListener;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * SkysongCrafting benches tied to businesses. It only runs while businesses are enabled. The
 * {@link BusinessBenches} service is registered so other plugins can {@code load} it, and every
 * change fires a bench event.
 * <p>
 * SkysongCrafting is optional. Without it, saved links stay and can be read and untied, but nothing
 * new can be tied. No SkysongCrafting class is loaded until it is known to be enabled.
 * <p>
 * With SkysongCrafting {@value #CRAFT_YIELDS_API} or newer, it also gives businesses their craft yield
 * bonuses ({@code businesses/craft-yields.yml}) on crafts made on their benches.
 */
public final class BenchFeature implements AutoCloseable {
    /** The SkysongCrafting plugin's name, as plugin.yml's {@code softdepend} lists it. */
    public static final String SKYSONG_CRAFTING = "SkysongCrafting";
    /** The oldest SkysongCrafting API with the yield and roll events craft yield bonuses use. */
    public static final String CRAFT_YIELDS_API = "1.2.0";

    private final BenchRegistry benches;
    private final CraftYieldService craftYields;
    /** Closed in reverse order on shutdown. */
    private final List<AutoCloseable> resources;
    private final Logger logger;

    private BenchFeature(BenchRegistry benches, CraftYieldService craftYields, List<AutoCloseable> resources, Logger logger) {
        this.benches = benches;
        this.craftYields = craftYields;
        this.resources = List.copyOf(resources);
        this.logger = logger;
    }

    /**
     * Loads the saved links and registers the service; does nothing when businesses are disabled.
     *
     * @param database   the database to keep links in; the feature opens its own connection
     * @param characters whose character a player is playing, for business staff's access to benches
     *                   and craft yield bonuses
     * @param skills     the SkysongStats skills, to check craft yield rules and name them on labels
     * @param levels     the SkysongStats skill levels, for craft yield rules that follow the crafter's level
     */
    public static BenchFeature start(JavaPlugin plugin, YamlFiles configFiles, DatabaseSettings database,
                                     Optional<BusinessSystem> businesses, CharacterDirectory characters,
                                     SkillCatalog skills, SkillLevels levels) {
        Logger logger = plugin.getLogger();
        if (businesses.isEmpty()) {
            return new BenchFeature(null, null, List.of(), logger);
        }
        BusinessSystem system = businesses.get();
        List<AutoCloseable> resources = new ArrayList<>();
        ConnectionProvider connections = new ConnectionProvider(database, logger);
        resources.add(connections);
        BackgroundWriter writer = new BackgroundWriter(logger);
        resources.add(writer);

        BenchLookup lookup = connect(plugin);
        BenchRegistry benches = new BenchRegistry(system.businesses(),
                new AsyncBenchRepository(new SqlBenchRepository(connections), writer), lookup, Clock.systemUTC());
        try {
            logger.info("Loaded " + benches.loadAll() + " bench(es) tied to businesses");
        } catch (StorageException e) {
            logger.log(Level.SEVERE, "Benches tied to businesses could not be loaded from the database", e);
        }
        BenchService service = new BenchService(benches);
        PluginManager events = plugin.getServer().getPluginManager();
        benches.addListener(new BukkitBenchEvents(events, service));
        system.businesses().addListener(benches);
        CraftYieldService craftYields = null;
        if (lookup.installed()) {
            events.registerEvents(new WorkstationRemovalListener(benches), plugin);
            events.registerEvents(new WorkstationAccessListener(new BenchAccess(settings(configFiles, logger), benches,
                    system.businesses(), characters)), plugin);
            // One tick later, once every plugin has loaded what it keeps: untie benches that were
            // removed while this plugin wasn't running.
            plugin.getServer().getScheduler().runTask(plugin, () -> benches.removeMissing(link -> logger.info(
                    "Untied the bench at " + link.bench() + " from " + link.businessId() + ": it is no longer a "
                            + SKYSONG_CRAFTING + " bench")));
            if (supportsCraftYields(plugin)) {
                craftYields = new CraftYieldService(craftYieldSettings(configFiles, skills, levels, logger::warning),
                        benches, system.businesses(), characters, skills, levels);
                CraftYieldListener listener = new CraftYieldListener(craftYields, logger::warning);
                events.registerEvents(listener, plugin);
                CraftYieldListener.warnUnknownTags(craftYields, logger::warning);
                logger.info("Loaded " + craftYields.settings().rules().size() + " craft yield rule(s)"
                        + (craftYields.settings().enabled() ? "" : ", but craft yield bonuses are turned off"));
            }
        }
        CraftYieldService yields = craftYields;
        system.command().enableBenches(benches, Optional.ofNullable(yields).map(found -> new BusinessCommand.CraftYields(
                found, skills, () -> reloadCraftYields(found, configFiles, skills, levels, logger))));
        plugin.getServer().getServicesManager().register(BusinessBenches.class, service, plugin, ServicePriority.Normal);
        resources.add(() -> plugin.getServer().getServicesManager().unregister(BusinessBenches.class, service));
        return new BenchFeature(benches, craftYields, resources, logger);
    }

    /** @return whether the installed SkysongCrafting has the events craft yield bonuses need; logs why not */
    private static boolean supportsCraftYields(JavaPlugin plugin) {
        String installed;
        try {
            installed = SkysongCraftingBenches.apiVersion();
        } catch (RuntimeException | LinkageError e) {
            installed = "older than 1.1.0";
        }
        if (ApiVersion.parse(installed).isAtLeast(ApiVersion.parse(CRAFT_YIELDS_API))) {
            return true;
        }
        plugin.getLogger().info("Craft yield bonuses are off: they need " + SKYSONG_CRAFTING + " API " + CRAFT_YIELDS_API
                + " or newer, and the installed one is " + installed);
        return false;
    }

    /**
     * Reads {@code businesses/craft-yields.yml}. A broken rule is skipped with a warning; a broken file
     * turns craft yield bonuses off until it is fixed.
     *
     * @param warnings told about every skipped rule, and a broken file
     */
    private static CraftYieldSettings craftYieldSettings(YamlFiles configFiles, SkillCatalog skills, SkillLevels levels,
                                                         Consumer<String> warnings) {
        try {
            return new CraftYieldSettingsParser(skills, new YieldValueParser(levels.levelIds().size() - 1), warnings)
                    .parse(configFiles.load(CraftYieldSettingsParser.FILE));
        } catch (ConfigException e) {
            warnings.accept("Craft yield bonuses are off until this is fixed: " + e.getMessage());
            return CraftYieldSettings.OFF;
        }
    }

    /** {@code /skyeco business bench reloadyields}: reads the file again, puts it in use and logs every warning. */
    private static BusinessCommand.CraftYieldReload reloadCraftYields(CraftYieldService yields, YamlFiles configFiles,
                                                                      SkillCatalog skills, SkillLevels levels, Logger logger) {
        List<String> warnings = new ArrayList<>();
        yields.replace(craftYieldSettings(configFiles, skills, levels, warnings::add));
        CraftYieldListener.warnUnknownTags(yields, warnings::add);
        warnings.forEach(logger::warning);
        logger.info("Read " + CraftYieldSettingsParser.FILE + " again: " + yields.settings().rules().size() + " rule(s)");
        return new BusinessCommand.CraftYieldReload(yields.settings().rules().size(), warnings.size());
    }

    /** A broken benches.yml only turns business staff's access off. */
    private static BenchSettings settings(YamlFiles configFiles, Logger logger) {
        try {
            return new BenchSettingsParser().parse(configFiles.load(BenchSettingsParser.FILE));
        } catch (ConfigException e) {
            logger.warning("Business staff can't use their benches until this is fixed: " + e.getMessage());
            return BenchSettings.OFF;
        }
    }

    /** @return SkysongCrafting's benches; {@link BenchLookup#NONE}, saying why, when it can't be used */
    private static BenchLookup connect(JavaPlugin plugin) {
        Logger logger = plugin.getLogger();
        Plugin skysongCrafting = plugin.getServer().getPluginManager().getPlugin(SKYSONG_CRAFTING);
        if (skysongCrafting == null || !skysongCrafting.isEnabled()) {
            logger.info(SKYSONG_CRAFTING + " is not installed: benches can't be tied to businesses");
            return BenchLookup.NONE;
        }
        try {
            BenchLookup lookup = SkysongCraftingBenches.connect(plugin);
            logger.info("Connected to " + SKYSONG_CRAFTING + " " + skysongCrafting.getPluginMeta().getVersion());
            return lookup;
        } catch (RuntimeException | LinkageError e) {
            logger.log(Level.SEVERE, "Benches can't be tied to businesses: " + SKYSONG_CRAFTING + " could not be used", e);
            return BenchLookup.NONE;
        }
    }

    /**
     * @return the craft yield bonuses; empty when businesses are disabled or SkysongCrafting is missing
     *         or older than {@value #CRAFT_YIELDS_API}
     */
    public Optional<CraftYieldService> craftYields() {
        return Optional.ofNullable(craftYields);
    }

    /** @return which benches belong to which business; empty when businesses are disabled */
    public Optional<BenchRegistry> benches() {
        return Optional.ofNullable(benches);
    }

    /** Unregisters the service, waits for pending saves, then closes the database connection. */
    @Override
    public void close() {
        for (int i = resources.size() - 1; i >= 0; i--) {
            try {
                resources.get(i).close();
            } catch (Exception e) {
                // Keep closing the rest; a failed close must not leave the database open.
                logger.log(Level.WARNING, "Failed to close " + resources.get(i), e);
            }
        }
    }
}
