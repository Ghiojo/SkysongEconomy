package org.skysongdev.skysongEconomy.nodes.field;

import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.ConfigSection;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Reads {@code nodes/fields/settings.yml}. Every key is optional and keeps its default:
 * <pre>{@code
 * enabled: true
 * base-sets:                       # named lists for the field command, used as #soil
 *   soil: [dirt, coarse_dirt, grass_block]
 * empty-blocks: [air]              # what counts as free space above a base block
 * limits:
 *   max-region-blocks: 250000
 *   max-cells: 4096
 *   max-height: 16
 *   max-animals: 24
 * animation:
 *   style: ripple                  # ripple | sweep | instant
 *   pieces-per-tick: 6
 *   season-change-style: instant
 *   sound: {populate: block.grass.place, clear: block.grass.break, volume: 0.6}
 *   particles: {populate: happy_villager, clear: cloud}
 * protection:
 *   players-may-break: false
 * animals:
 *   border-check-ticks: 1
 *   respawn-check-minutes: 5
 * }</pre>
 */
public final class FieldSettingsParser {
    /** File name used in error messages and when loading. */
    public static final String FILE = "nodes/fields/settings.yml";
    private static final Pattern SET_NAME = Pattern.compile("[a-z0-9_-]+");

    private final BlockChecker blocks;

    /** @param blocks whether the server has a block */
    public FieldSettingsParser(BlockChecker blocks) {
        this.blocks = blocks;
    }

    /** @throws ConfigException when a value is the wrong type, out of range, or names an unknown block */
    public FieldSettings parse(ConfigSection root) {
        FieldSettings defaults = FieldSettings.DEFAULT;
        Map<String, List<BlockText>> sets = new LinkedHashMap<>();
        ConfigSection baseSets = root.section("base-sets");
        for (String key : baseSets.keys()) {
            String name = key.strip().toLowerCase(Locale.ROOT);
            if (!SET_NAME.matcher(name).matches()) {
                throw baseSets.error(key, "must be named with lowercase letters, digits, - and _");
            }
            List<BlockText> set = blockList(baseSets, key);
            if (set.isEmpty()) {
                throw baseSets.error(key, "needs at least one block");
            }
            sets.put(name, set);
        }
        List<BlockText> empty = root.contains("empty-blocks") ? blockList(root, "empty-blocks") : defaults.emptyBlocks();
        ConfigSection limits = root.section("limits");
        ConfigSection animals = root.section("animals");
        try {
            return new FieldSettings(root.bool("enabled", defaults.enabled()), sets, empty,
                    new FieldLimits(limits.integer("max-region-blocks", (int) defaults.limits().maxRegionBlocks()),
                            limits.integer("max-cells", defaults.limits().maxCells())),
                    limits.integer("max-height", defaults.maxHeight()),
                    limits.integer("max-animals", defaults.maxAnimals()),
                    animation(root.section("animation")),
                    root.section("protection").bool("players-may-break", defaults.playersMayBreak()),
                    new FieldSettings.Animals(
                            animals.integer("border-check-ticks", defaults.animals().borderCheckTicks()),
                            animals.integer("respawn-check-minutes", defaults.animals().respawnCheckMinutes())));
        } catch (IllegalArgumentException e) {
            throw new ConfigException(root.path() + " " + e.getMessage());
        }
    }

    private List<BlockText> blockList(ConfigSection section, String key) {
        List<BlockText> list = new ArrayList<>();
        for (String text : section.strings(key)) {
            BlockText block;
            try {
                block = BlockText.parse(text);
            } catch (IllegalArgumentException e) {
                throw section.error(key, e.getMessage());
            }
            Optional<String> problem = blocks.problem(block);
            if (problem.isPresent()) {
                throw section.error(key, problem.get());
            }
            list.add(block);
        }
        return list;
    }

    private static FieldSettings.Animation animation(ConfigSection section) {
        FieldSettings.Animation defaults = FieldSettings.Animation.DEFAULT;
        ConfigSection sound = section.section("sound");
        ConfigSection particles = section.section("particles");
        double volume = sound.number("volume", defaults.volume());
        if (volume < 0 || volume > 1) {
            throw sound.error("volume", "must be 0 to 1");
        }
        return new FieldSettings.Animation(style(section, "style", defaults.style()),
                section.integer("pieces-per-tick", defaults.piecesPerTick()),
                style(section, "season-change-style", defaults.seasonChange()),
                key(sound.string("populate", defaults.populateSound())),
                key(sound.string("clear", defaults.clearSound())), (float) volume,
                key(particles.string("populate", defaults.populateParticle())),
                key(particles.string("clear", defaults.clearParticle())));
    }

    private static FieldSettings.Style style(ConfigSection section, String key, FieldSettings.Style fallback) {
        String text = section.string(key, null);
        if (text == null) {
            return fallback;
        }
        return switch (text.strip().toLowerCase(Locale.ROOT)) {
            case "ripple" -> FieldSettings.Style.RIPPLE;
            case "sweep" -> FieldSettings.Style.SWEEP;
            case "instant" -> FieldSettings.Style.INSTANT;
            default -> throw section.error(key, "must be ripple, sweep or instant");
        };
    }

    /** Sound and particle names are checked when they are played; "none" and blank mean no effect. */
    private static String key(String text) {
        String key = text.strip().toLowerCase(Locale.ROOT);
        return key.equals("none") ? "" : key;
    }
}
