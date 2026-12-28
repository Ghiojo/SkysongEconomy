package org.skysongdev.skysongEconomy.nodes.field.look;

import java.util.Optional;
import org.skysongdev.skysongEconomy.nodes.modifiers.CalendarWindowParser;
import org.skysongdev.skysongEconomy.calendar.CalendarNames;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.ConfigSection;
import org.skysongdev.skysongEconomy.config.FileRegistry;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Reads one look file:
 * <pre>{@code
 * ground:                              # optional; left out, the base blocks stay
 *   - {block: grass_block, weight: 7}
 *   - {block: coarse_dirt, weight: 3}
 *
 * features:                            # counted pieces, placed first, in this order
 *   - schematic: shelter
 *     count: 1                         # default 1
 *     where: corner                    # edge | corner | center | anywhere; default anywhere
 *   - schematic: [trough_a, trough_b]  # a list picks one per copy
 *     count: {per-animals: 4, max: 3}  # or {per-cells: 50, min: 1, max: 4}
 *     where: edge
 *     rotate: true                     # default true; false when a shape has custom blocks
 *     gap: 0                           # empty cells kept around each copy; default 0
 *
 * fill:
 *   order: scattered                   # rows | scattered; default rows
 *   pieces:
 *     - {block: short_grass, density: 30, walkable: true}
 *     - {schematic: haystack, density: 6}
 *     - {furniture: "default:bucket", density: 2, size: {x: 1, y: 1, z: 1}}
 *
 * animals:
 *   - entity: sheep
 *     count: {per-cells: 12, min: 2, max: 16}
 *     movement: wander                 # wander | still; default wander
 *     baby-chance: 20                  # percent; default 0
 *     silent: false
 *
 * seasonal:                            # optional; the first entry that is on today is shown instead
 *   - when: {seasons: ["Vinse'er"]}    # written like a calendar modifier's when:
 *     look: wheat-winter               # another look file, shown whole
 * }</pre>
 * A piece is exactly one of {@code schematic}, {@code block} or {@code furniture}.
 */
public final class FieldLookParser {
    /** The folder, relative to the plugin's data folder. */
    public static final String FOLDER = "nodes/fields/looks";
    private static final List<String> PIECE_KINDS = List.of("schematic", "block", "furniture");

    private final FileRegistry<PieceShape> schematics;
    private final BlockChecker blocks;
    private final Predicate<String> entityExists;
    private final Optional<CalendarWindowParser> windows;
    private boolean leftSeasonalUnread;

    /**
     * @param schematics   the schematic files that loaded
     * @param blocks       whether the server has a block
     * @param entityExists whether an entity type of that lower-case name can be spawned
     */
    public FieldLookParser(FileRegistry<PieceShape> schematics, BlockChecker blocks, Predicate<String> entityExists) {
        this(schematics, blocks, entityExists, Optional.empty());
    }

    /**
     * @param schematics   the schematic files that loaded
     * @param blocks       whether the server has a block
     * @param entityExists whether an entity type of that lower-case name can be spawned
     * @param calendar     the installed SkysongCalendar's seasons and months; empty without one,
     *                     and {@code seasonal:} is then left unread
     */
    public FieldLookParser(FileRegistry<PieceShape> schematics, BlockChecker blocks, Predicate<String> entityExists,
                           Optional<CalendarNames> calendar) {
        this.schematics = schematics;
        this.blocks = blocks;
        this.entityExists = entityExists;
        this.windows = calendar.map(CalendarWindowParser::new);
    }

    /** @return whether a file had {@code seasonal:} entries that were left unread for want of a calendar */
    public boolean leftSeasonalUnread() {
        return leftSeasonalUnread;
    }

    /**
     * @param id the file name without {@code .yml}
     * @throws ConfigException when anything in the file is missing or wrong
     */
    public FieldLook parse(String id, ConfigSection root) {
        List<GroundBlock> ground = new ArrayList<>();
        for (ConfigSection entry : root.sections("ground")) {
            int weight = entry.integer("weight", 1);
            if (weight < 1) {
                throw entry.error("weight", "must be 1 or more");
            }
            ground.add(new GroundBlock(SchematicParser.block(entry, blocks), weight));
        }
        List<Feature> features = new ArrayList<>();
        for (ConfigSection entry : root.sections("features")) {
            features.add(new Feature(piece(entry), count(entry), where(entry)));
        }
        List<AnimalSpec> animals = new ArrayList<>();
        for (ConfigSection entry : root.sections("animals")) {
            animals.add(animal(entry));
        }
        return new FieldLook(id, ground, features, fill(root.section("fill")), animals, seasonal(id, root));
    }

    private List<FieldLook.Seasonal> seasonal(String id, ConfigSection root) {
        List<ConfigSection> entries = root.sections("seasonal");
        if (windows.isEmpty()) {
            leftSeasonalUnread |= !entries.isEmpty();
            return List.of();
        }
        List<FieldLook.Seasonal> seasonal = new ArrayList<>();
        for (ConfigSection entry : entries) {
            String other = entry.requireString("look").strip();
            if (other.equals(id)) {
                throw entry.error("look", "names the look itself; leave the entry out to show it");
            }
            seasonal.add(new FieldLook.Seasonal(windows.get().parse(entry.section("when")), other));
        }
        return seasonal;
    }

    private Fill fill(ConfigSection section) {
        List<Fill.Variant> variants = new ArrayList<>();
        for (ConfigSection entry : section.sections("pieces")) {
            if (!entry.contains("density")) {
                throw entry.error("density", "is required: the percent of the floor this piece should cover");
            }
            double density = entry.number("density", 0);
            if (!(density > 0 && density <= 100)) {
                throw entry.error("density", "must be above 0 and at most 100");
            }
            variants.add(new Fill.Variant(piece(entry), density));
        }
        Fill.Order order = switch (section.string("order", "rows").strip().toLowerCase(Locale.ROOT)) {
            case "rows" -> Fill.Order.ROWS;
            case "scattered" -> Fill.Order.SCATTERED;
            default -> throw section.error("order", "must be rows or scattered");
        };
        try {
            return new Fill(order, variants);
        } catch (IllegalArgumentException e) {
            throw section.error("pieces", e.getMessage());
        }
    }

    private Piece piece(ConfigSection entry) {
        List<String> kinds = PIECE_KINDS.stream().filter(entry::contains).toList();
        if (kinds.size() != 1) {
            throw new ConfigException(entry.path() + " needs exactly one of schematic, block or furniture");
        }
        List<PieceShape> shapes = switch (kinds.get(0)) {
            case "schematic" -> schematicShapes(entry);
            case "block" -> List.of(PieceShape.ofBlock(SchematicParser.block(entry, blocks)));
            default -> List.of(furnitureShape(entry));
        };
        boolean turnable = shapes.stream().noneMatch(PieceShape::hasCustomBlocks);
        int gap = entry.integer("gap", 0);
        if (gap < 0) {
            throw entry.error("gap", "must be 0 or more");
        }
        return new Piece(shapes, entry.bool("rotate", turnable), gap, entry.bool("walkable", false));
    }

    private List<PieceShape> schematicShapes(ConfigSection entry) {
        List<String> ids = entry.raw("schematic") instanceof List<?> ? entry.strings("schematic")
                : List.of(entry.requireString("schematic"));
        if (ids.isEmpty()) {
            throw entry.error("schematic", "needs at least one schematic");
        }
        List<PieceShape> shapes = new ArrayList<>();
        for (String name : ids) {
            String id = name.strip().toLowerCase(Locale.ROOT);
            shapes.add(schematics.find(id).orElseThrow(() -> entry.error("schematic",
                    "'" + id + "' is not a schematic in " + SchematicParser.FOLDER + " (or it didn't load)")));
        }
        return shapes;
    }

    private static PieceShape furnitureShape(ConfigSection entry) {
        ConfigSection size = entry.section("size");
        try {
            return PieceShape.ofFurniture(entry.requireString("furniture").strip().toLowerCase(Locale.ROOT),
                    SchematicParser.variant(entry), size.integer("x", 1), size.integer("y", 1), size.integer("z", 1));
        } catch (IllegalArgumentException e) {
            throw entry.error("size", e.getMessage());
        }
    }

    private static PieceCount count(ConfigSection entry) {
        Object raw = entry.raw("count");
        try {
            if (raw == null) {
                return new PieceCount.Fixed(1);
            }
            if (!(raw instanceof Map<?, ?>)) {
                return new PieceCount.Fixed(entry.integer("count", 1));
            }
            ConfigSection count = entry.section("count");
            boolean perAnimals = count.contains("per-animals");
            if (perAnimals == count.contains("per-cells")) {
                throw entry.error("count", "must be a number, {per-animals: N} or {per-cells: N}");
            }
            if (perAnimals) {
                return new PieceCount.PerAnimals(count.integer("per-animals", 0), count.integer("max", Integer.MAX_VALUE));
            }
            return new PieceCount.PerCells(count.integer("per-cells", 0), count.integer("min", 0),
                    count.integer("max", Integer.MAX_VALUE));
        } catch (IllegalArgumentException e) {
            throw entry.error("count", e.getMessage());
        }
    }

    private static Feature.Where where(ConfigSection entry) {
        String text = entry.string("where", "anywhere").strip().toLowerCase(Locale.ROOT);
        return switch (text) {
            case "edge" -> Feature.Where.EDGE;
            case "corner" -> Feature.Where.CORNER;
            case "center", "centre" -> Feature.Where.CENTER;
            case "anywhere" -> Feature.Where.ANYWHERE;
            default -> throw entry.error("where", "must be edge, corner, center or anywhere");
        };
    }

    private AnimalSpec animal(ConfigSection entry) {
        String entity = entry.requireString("entity").strip().toLowerCase(Locale.ROOT);
        if (!entityExists.test(entity)) {
            throw entry.error("entity", "'" + entity + "' is not an entity that can be spawned");
        }
        ConfigSection count = entry.section("count");
        if (!count.contains("per-cells")) {
            throw entry.error("count", "is required, like {per-cells: 12, min: 2, max: 16}");
        }
        AnimalSpec.Movement movement = switch (entry.string("movement", "wander").strip().toLowerCase(Locale.ROOT)) {
            case "wander" -> AnimalSpec.Movement.WANDER;
            case "still" -> AnimalSpec.Movement.STILL;
            default -> throw entry.error("movement", "must be wander or still");
        };
        try {
            return new AnimalSpec(entity, count.integer("per-cells", 0), count.integer("min", 1),
                    count.integer("max", Integer.MAX_VALUE), movement, entry.integer("baby-chance", 0),
                    entry.bool("silent", false));
        } catch (IllegalArgumentException e) {
            throw new ConfigException(entry.path() + " " + e.getMessage());
        }
    }
}
