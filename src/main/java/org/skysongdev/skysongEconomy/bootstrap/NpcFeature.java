package org.skysongdev.skysongEconomy.bootstrap;

import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;
import org.skysongdev.skysongEconomy.business.module.Module;
import org.skysongdev.skysongEconomy.business.module.npc.ModuleNpcLink;
import org.skysongdev.skysongEconomy.business.module.npc.ModuleNpcRules;
import org.skysongdev.skysongEconomy.business.module.npc.ModuleTargets;
import org.skysongdev.skysongEconomy.business.npc.BusinessGroupDirectory;
import org.skysongdev.skysongEconomy.business.npc.BusinessGroupRef;
import org.skysongdev.skysongEconomy.business.npc.NpcAccessGateway;
import org.skysongdev.skysongEconomy.business.npc.NpcGateway;
import org.skysongdev.skysongEconomy.business.npc.NpcSheetGateway;
import org.skysongdev.skysongEconomy.business.npc.BusinessNpcs;
import org.skysongdev.skysongEconomy.business.npc.NpcSettings;
import org.skysongdev.skysongEconomy.business.npc.NpcSettingsParser;
import org.skysongdev.skysongEconomy.business.npc.access.BusinessNpcAccess;
import org.skysongdev.skysongEconomy.business.npc.access.NpcAccessDefaults;
import org.skysongdev.skysongEconomy.business.npc.access.NpcActions;
import org.skysongdev.skysongEconomy.business.npc.benefit.BenefitParser;
import org.skysongdev.skysongEconomy.business.npc.benefit.NpcProgression;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.ConfigSection;
import org.skysongdev.skysongEconomy.config.YamlFiles;
import org.skysongdev.skysongEconomy.data.database.AsyncBusinessNpcRepository;
import org.skysongdev.skysongEconomy.data.database.AsyncModuleTargetRepository;
import org.skysongdev.skysongEconomy.data.database.AsyncNpcAppliedRepository;
import org.skysongdev.skysongEconomy.data.database.BackgroundWriter;
import org.skysongdev.skysongEconomy.data.database.ConnectionProvider;
import org.skysongdev.skysongEconomy.data.database.DatabaseSettings;
import org.skysongdev.skysongEconomy.data.database.SqlBusinessNpcRepository;
import org.skysongdev.skysongEconomy.data.database.SqlModuleTargetRepository;
import org.skysongdev.skysongEconomy.data.database.SqlNpcAppliedRepository;
import org.skysongdev.skysongEconomy.data.database.StorageException;
import org.skysongdev.skysongEconomy.events.BukkitBusinessNpcEvents;
import org.skysongdev.skysongEconomy.gui.business.NpcMenuButtons;
import org.skysongdev.skysongEconomy.gui.business.NpcsEntry;
import org.skysongdev.skysongEconomy.integration.skysongnpcs.BusinessGroupProvider;
import org.skysongdev.skysongEconomy.integration.skysongnpcs.NpcRemovalListener;
import org.skysongdev.skysongEconomy.integration.skysongnpcs.NpcSheetListener;
import org.skysongdev.skysongEconomy.integration.skysongnpcs.SkysongNpcsAdapter;
import org.skysongdev.skysongEconomy.integration.skysongstats.SkysongStatsAdapter;
import org.skysongdev.skysongEconomy.listeners.NpcProgressionMessages;
import org.skysongdev.skysongEconomy.messaging.Messenger;
import org.skysongdev.skysongstats.api.SkysongStatsApi;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Connects businesses to SkysongNPCs, which is optional. With SkysongNPCs installed it opens the
 * gateways the business NPC features use, lets SkysongNPCs name business access groups as
 * {@code economy:<business>/<group>}, and gives businesses their NPC slots: the settings in
 * {@code businesses/npcs.yml}, storage, the NPCs button, the {@code /skyeco business npcs},
 * {@code dismissnpc}, {@code npcsync} and {@code npcaccess} commands, and one SkysongNPCs access
 * policy per business. Without SkysongNPCs, or when businesses are off, there are no
 * gateways and everything that needs NPCs stays off.
 */
public final class NpcFeature implements AutoCloseable {
    /** The SkysongNPCs plugin's name, as plugin.yml's {@code softdepend} lists it. */
    public static final String SKYSONG_NPCS = "SkysongNPCs";

    private final @Nullable Gateways gateways;
    private final @Nullable Slots slots;
    /** Closed in reverse order on shutdown. */
    private final List<AutoCloseable> resources;
    private final Logger logger;

    private NpcFeature(@Nullable Gateways gateways, @Nullable Slots slots, List<AutoCloseable> resources,
                       Logger logger) {
        this.gateways = gateways;
        this.slots = slots;
        this.resources = List.copyOf(resources);
        this.logger = logger;
    }

    /**
     * The ways into SkysongNPCs.
     *
     * @param npcs   creating, removing and owning NPCs
     * @param sheets what an NPC was given
     * @param access who may do what with a business's NPCs
     * @param menu   buttons in the menu SkysongNPCs opens on an NPC
     */
    public record Gateways(NpcGateway npcs, NpcSheetGateway sheets, NpcAccessGateway access, NpcMenuButtons menu) {
    }

    /**
     * The running NPC slots.
     *
     * @param npcs        which NPCs each business has
     * @param progression what each of them is owed
     * @param access      what each access group may do with them
     */
    private record Slots(BusinessNpcs npcs, NpcProgression progression, BusinessNpcAccess access) {
    }

    /**
     * Connects to SkysongNPCs when it is enabled and registers the business groups with it.
     * Module files are read between this and {@link #start}, because their NPC effects are
     * checked against SkysongNPCs.
     *
     * @param businesses   the running business system, empty when businesses are disabled
     * @param skysongStats the character a player is playing
     * @return the ways into SkysongNPCs, empty when it is not installed or businesses are disabled
     */
    public static Optional<Gateways> connect(JavaPlugin plugin, Optional<BusinessSystem> businesses,
                                             SkysongStatsAdapter skysongStats) {
        Logger logger = plugin.getLogger();
        if (businesses.isEmpty()) {
            return Optional.empty();
        }
        Plugin skysongNpcs = plugin.getServer().getPluginManager().getPlugin(SKYSONG_NPCS);
        if (skysongNpcs == null || !skysongNpcs.isEnabled()) {
            logger.info(SKYSONG_NPCS + " is not installed: business NPCs are off");
            return Optional.empty();
        }
        BusinessSystem system = businesses.get();
        try {
            SkysongNpcsAdapter adapter = SkysongNpcsAdapter.connect(plugin, SkysongStatsApi.get());
            adapter.registerGroups(BusinessGroupRef.TYPE, new BusinessGroupProvider(
                    new BusinessGroupDirectory(system.businesses(), system.access()), skysongStats));
            logger.info("Connected to " + SKYSONG_NPCS + ": business groups are available to NPC access as "
                    + BusinessGroupRef.TYPE + ":<business>/<group>");
            return Optional.of(new Gateways(adapter, adapter, adapter, adapter));
        } catch (RuntimeException | LinkageError e) {
            logger.log(Level.SEVERE, "Business NPCs are off: " + SKYSONG_NPCS + " could not be used", e);
            return Optional.empty();
        }
    }

    /**
     * Starts the businesses' NPC slots on a connection {@link #connect} opened.
     *
     * @param gateways     the ways into SkysongNPCs, empty to leave everything off
     * @param database     the database to keep business NPCs in; the feature opens its own connection
     * @param businesses   the running business system, empty when businesses are disabled
     * @param skysongStats the character a player is playing, and the skills {@code npcs.yml} names
     * @param modules      the business modules, whose NPC effects join in; off when its modules are empty
     */
    public static NpcFeature start(JavaPlugin plugin, YamlFiles configFiles, DatabaseSettings database,
                                   Optional<BusinessSystem> businesses, SkysongStatsAdapter skysongStats,
                                   Messenger messenger, Optional<Gateways> gateways, ModuleFeature modules) {
        Logger logger = plugin.getLogger();
        if (businesses.isEmpty() || gateways.isEmpty()) {
            return off(logger);
        }
        List<AutoCloseable> resources = new ArrayList<>();
        Slots slots = startSlots(plugin, configFiles, database, businesses.get(), gateways.get(), skysongStats, messenger,
                modules, resources);
        return new NpcFeature(gateways.get(), slots, resources, logger);
    }

    /**
     * Gives businesses their NPC slots and their NPCs what they are owed. A
     * {@code businesses/npcs.yml} that can't be read leaves every NPC as it is and turns both off
     * until it is fixed.
     *
     * @param resources collects what must be closed on shutdown
     * @return the running slots, {@code null} when the file can't be read
     */
    private static @Nullable Slots startSlots(JavaPlugin plugin, YamlFiles configFiles, DatabaseSettings database,
                                      BusinessSystem system, Gateways gateways, SkysongStatsAdapter skysongStats,
                                      Messenger messenger, ModuleFeature modules, List<AutoCloseable> resources) {
        Logger logger = plugin.getLogger();
        NpcSettings settings;
        NpcAccessDefaults accessDefaults;
        BenefitParser benefits = new BenefitParser(skysongStats, gateways.sheets());
        try {
            ConfigSection root = configFiles.load(NpcSettingsParser.FILE);
            settings = new NpcSettingsParser(skysongStats, benefits, logger::warning).parse(root);
            accessDefaults = NpcAccessDefaults.parse(root, new NpcActions(gateways.access()));
        } catch (ConfigException e) {
            logger.severe("Business NPC slots are off until this is fixed: " + e.getMessage());
            return null;
        }
        ConnectionProvider connections = new ConnectionProvider(database, logger);
        resources.add(connections);
        BackgroundWriter writer = new BackgroundWriter(logger);
        resources.add(writer);

        PluginManager events = plugin.getServer().getPluginManager();
        BusinessNpcs businessNpcs = new BusinessNpcs(settings,
                new BusinessNpcs.Dependencies(system.businesses(), system.access(), gateways.npcs()),
                new AsyncBusinessNpcRepository(new SqlBusinessNpcRepository(connections, logger), writer),
                new BukkitBusinessNpcEvents(events), Clock.systemUTC(), logger::warning);
        // Picked modules give NPC slots and benefits of their own; the NPC services must know
        // before they load, or the modules' NPCs would look like nobody's.
        ModuleTargets targets = modules.modules().map(picked -> new ModuleTargets(picked, businessNpcs,
                new AsyncModuleTargetRepository(new SqlModuleTargetRepository(connections, logger), writer))).orElse(null);
        ModuleNpcRules moduleRules = targets == null ? null : new ModuleNpcRules(modules.modules().orElseThrow(), targets);
        if (moduleRules != null) {
            businessNpcs.addSlotRules(moduleRules);
        }
        try {
            logger.info("Loaded " + businessNpcs.loadAll() + " business NPC(s)");
            if (targets != null) {
                logger.info("Loaded " + targets.loadAll() + " NPC(s) chosen for module benefits");
            }
        } catch (StorageException e) {
            logger.log(Level.SEVERE, "Business NPCs could not be loaded from the database", e);
        }
        NpcProgression progression = new NpcProgression(settings,
                new NpcProgression.Dependencies(system.businesses(), businessNpcs, gateways.sheets()), benefits.tiers(),
                new AsyncNpcAppliedRepository(new SqlNpcAppliedRepository(connections), writer),
                new NpcProgressionMessages(gateways.npcs(), skysongStats, messenger), logger::warning);
        if (moduleRules != null) {
            progression.addSlotRules(moduleRules);
            progression.addBenefitRules(moduleRules);
        }
        try {
            logger.info("Brought " + progression.loadAll() + " business NPC(s) in line with " + NpcSettingsParser.FILE);
        } catch (StorageException e) {
            logger.log(Level.SEVERE, "What was changed on business NPCs' sheets could not be loaded from the database", e);
        }
        BusinessNpcAccess npcAccess = new BusinessNpcAccess(accessDefaults, new BusinessNpcAccess.Dependencies(
                system.businesses(), system.access(), businessNpcs, gateways.access()), logger::warning);
        try {
            logger.info("Put " + npcAccess.loadAll() + " business NPC(s) back on their business's access policy");
        } catch (RuntimeException e) {
            logger.log(Level.SEVERE, "Business NPCs could not be put on their business's access policy", e);
        }
        // After loading, so businesses that change from now on keep their NPCs in line: first the
        // slots, then what the NPCs that are left are owed, then who may use them.
        businessNpcs.addListener(progression);
        businessNpcs.addListener(npcAccess);
        system.businesses().addListener(businessNpcs);
        system.businesses().addListener(progression);
        system.businesses().addListener(npcAccess);
        system.access().onGroupDeleted(npcAccess::groupDeleted);
        events.registerEvents(new NpcRemovalListener(businessNpcs), plugin);
        events.registerEvents(new NpcSheetListener(progression, npcAccess), plugin);
        Function<String, Optional<String>> moduleNames = id -> modules.modules()
                .flatMap(picked -> picked.module(id)).map(Module::name);
        NpcsEntry entry = new NpcsEntry(system.menus(), new NpcsEntry.Services(businessNpcs, progression, npcAccess),
                new NpcsEntry.Gateways(gateways.npcs(), gateways.sheets()), settings, skysongStats, moduleNames, messenger);
        system.menus().addEntry(entry);
        try {
            entry.addCardTo(gateways.menu());
        } catch (RuntimeException e) {
            logger.log(Level.WARNING, "The business card could not be added to the SkysongNPCs menu", e);
        }
        system.command().enableNpcs(businessNpcs, gateways.npcs(), gateways.sheets(), skysongStats, progression, moduleNames);
        system.command().enableNpcAccess(system.access(), npcAccess);
        if (targets != null) {
            ModuleNpcLink link = new ModuleNpcLink(businessNpcs, progression, targets);
            modules.modules().orElseThrow().addListener(link);
            businessNpcs.addListener(link);
            modules.enableNpcs(targets, gateways.npcs(), progression);
        }
        return new Slots(businessNpcs, progression, npcAccess);
    }

    private static NpcFeature off(Logger logger) {
        return new NpcFeature(null, null, List.of(), logger);
    }

    /** @return the gateways into SkysongNPCs, empty when it is not installed or businesses are disabled */
    public Optional<Gateways> gateways() {
        return Optional.ofNullable(gateways);
    }

    /**
     * @return the NPCs each business has, empty when SkysongNPCs is not installed, businesses
     *         are disabled or {@code businesses/npcs.yml} can't be read
     */
    public Optional<BusinessNpcs> businessNpcs() {
        return Optional.ofNullable(slots).map(Slots::npcs);
    }

    /** @return what each business NPC is owed and the means to bring it in line; empty whenever {@link #businessNpcs()} is */
    public Optional<NpcProgression> progression() {
        return Optional.ofNullable(slots).map(Slots::progression);
    }

    /** @return what each access group may do with a business's NPCs; empty whenever {@link #businessNpcs()} is */
    public Optional<BusinessNpcAccess> npcAccess() {
        return Optional.ofNullable(slots).map(Slots::access);
    }

    /** Waits for pending saves, then closes the database connection. */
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
