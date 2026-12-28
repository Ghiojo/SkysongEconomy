package org.skysongdev.skysongEconomy.nodes.field;

import org.skysongdev.skysongEconomy.nodes.Node;
import org.skysongdev.skysongEconomy.nodes.NodeChangeListener;
import org.skysongdev.skysongEconomy.nodes.NodeKind;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.plan.FieldSurvey;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The fields of farm nodes: staff declare one, take it away, and the rest of the plugin asks which
 * cells it has. Fields are kept in memory and saved through the {@link FieldRepository}.
 * <p>
 * A field is only the region's id and the base blocks. Its cells are read from the world each time
 * with {@link #scan}, which must run on the server thread because it reads blocks.
 */
public final class FieldService implements NodeChangeListener {
    /** Typed before a name to use one of the base block sets of {@code nodes/fields/settings.yml}. */
    public static final String SET_PREFIX = "#";

    private final FieldRegions regions;
    private final FieldWorld world;
    private final Supplier<FieldSettings> settings;
    private final BlockChecker blocks;
    private final FieldRepository repository;
    private final Map<String, Field> fields = new TreeMap<>();
    private final List<Consumer<String>> listeners = new ArrayList<>();

    /**
     * @param regions  the regions fields are declared in
     * @param world    the blocks of the server's worlds
     * @param settings the settings in use, read again each time so a reload applies at once
     * @param blocks   says whether the server knows a base block staff typed
     */
    public FieldService(FieldRegions regions, FieldWorld world, Supplier<FieldSettings> settings, BlockChecker blocks,
                        FieldRepository repository) {
        this.regions = regions;
        this.world = world;
        this.settings = settings;
        this.blocks = blocks;
        this.repository = repository;
    }

    /** Tells {@code listener} the node id whenever that node's field is declared, replaced or taken away. */
    public void addListener(Consumer<String> listener) {
        listeners.add(listener);
    }

    private void notifyListeners(String nodeId) {
        listeners.forEach(listener -> listener.accept(nodeId));
    }

    /**
     * Loads every saved field, replacing what is in memory.
     *
     * @return how many fields there are
     */
    public int loadAll() {
        fields.clear();
        for (Field field : repository.loadAll()) {
            fields.put(field.nodeId(), field);
        }
        return fields.size();
    }

    /** @return the node's field, empty when it has none */
    public Optional<Field> find(String nodeId) {
        return Optional.ofNullable(fields.get(nodeId));
    }

    /** @return every field, sorted by node id */
    public Collection<Field> all() {
        return List.copyOf(fields.values());
    }

    /**
     * Reads the base blocks staff typed: block texts separated by commas, or {@code #name} for a
     * base block set of the settings.
     *
     * @throws FieldException when the set is unknown or a block can't be read or isn't on the server
     */
    public List<BlockText> readBaseBlocks(String typed) {
        if (typed.startsWith(SET_PREFIX)) {
            String name = typed.substring(SET_PREFIX.length()).toLowerCase(Locale.ROOT);
            return settings.get().baseSet(name).orElseThrow(() -> new FieldException("node.field.unknown-base-set",
                    Map.of("set", name, "sets", String.join(", ", settings.get().baseSets().keySet()))));
        }
        List<BlockText> read = new ArrayList<>();
        for (String text : splitBlocks(typed)) {
            BlockText block;
            try {
                block = BlockText.parse(text);
            } catch (IllegalArgumentException e) {
                throw new FieldException("node.field.invalid-block", Map.of("block", text, "reason", e.getMessage()));
            }
            Optional<String> problem = blocks.problem(block);
            if (problem.isPresent()) {
                throw new FieldException("node.field.invalid-block", Map.of("block", text, "reason", problem.get()));
            }
            read.add(block);
        }
        return read;
    }

    /** Splits at the commas between blocks, leaving the commas between a block's states alone. */
    private static List<String> splitBlocks(String typed) {
        List<String> parts = new ArrayList<>();
        int depth = 0;
        int start = 0;
        for (int i = 0; i < typed.length(); i++) {
            char letter = typed.charAt(i);
            if (letter == '[') {
                depth++;
            } else if (letter == ']') {
                depth--;
            } else if (letter == ',' && depth == 0) {
                parts.add(typed.substring(start, i));
                start = i + 1;
            }
        }
        parts.add(typed.substring(start));
        return parts;
    }

    /**
     * Declares the node's field, replacing the one it had. The region is scanned first, so a field
     * that could never be used is refused here and not when a player plants.
     *
     * @param world      the name of the world the region is in
     * @param region     the region's id
     * @param baseBlocks the floor blocks, see {@link #readBaseBlocks}
     * @return the field and the cells it has now
     * @throws FieldException when the node isn't a farm node, the region doesn't exist, is too
     *                        large, has no usable floor, or shares cells with another node's field
     */
    public Declared declare(Node node, String world, String region, List<BlockText> baseBlocks) {
        if (node.kind() != NodeKind.FARM) {
            throw new FieldException("node.field.not-a-farm", Map.of("id", node.id()));
        }
        FieldRegions.Region found = requireRegion(world, region);
        Field field = new Field(node.id(), world, found.id(), baseBlocks);
        FieldGrid grid = scan(field, found);
        if (grid.isEmpty()) {
            throw new FieldException("node.field.no-cells",
                    Map.of("region", found.id(), "blocks", describeBlocks(baseBlocks)));
        }
        refuseOverlap(field, found, grid);
        fields.put(field.nodeId(), field);
        repository.save(field);
        notifyListeners(field.nodeId());
        return new Declared(field, grid);
    }

    /** A field that was just declared, with the cells found in it. */
    public record Declared(Field field, FieldGrid grid) {
    }

    /**
     * Takes the node's field away.
     *
     * @return the field it had, empty when it had none
     */
    public Optional<Field> unset(String nodeId) {
        Field removed = fields.remove(nodeId);
        if (removed != null) {
            repository.delete(nodeId);
            notifyListeners(nodeId);
        }
        return Optional.ofNullable(removed);
    }

    /**
     * Reads the field's cells from the world. Run it on the server thread.
     *
     * @throws FieldException when the region is gone or has grown past the limits
     */
    public FieldGrid scan(Field field) {
        return scan(field, requireRegion(field.world(), field.region()));
    }

    /**
     * The space pieces may be placed in: inside the field's region, and empty by the settings in
     * use. Run it on the server thread.
     *
     * @throws FieldException when the region is gone
     */
    public FieldSurvey survey(Field field) {
        FieldRegions.Region region = requireRegion(field.world(), field.region());
        return (x, y, z) -> region.contains(x, y, z) && settings.get().isEmpty(world.blockAt(field.world(), x, y, z));
    }

    /** @return the blocks as one text for messages: {@code farmland, dirt} */
    public static String describeBlocks(List<BlockText> blocks) {
        return String.join(", ", blocks.stream().map(BlockText::toString).toList());
    }

    private FieldGrid scan(Field field, FieldRegions.Region region) {
        try {
            return new FieldScanner(settings.get().limits()).scan(new RegionSpace(field, region, world, settings));
        } catch (FieldTooLargeException e) {
            String key = switch (e.kind()) {
                case REGION -> "node.field.region-too-large";
                case CELLS -> "node.field.too-many-cells";
            };
            throw new FieldException(key, Map.of("region", region.id(), "found", Long.toString(e.found()),
                    "allowed", Long.toString(e.allowed())));
        }
    }

    private FieldRegions.Region requireRegion(String world, String region) {
        return regions.find(world, region).orElseThrow(
                () -> new FieldException("node.field.region-not-found", Map.of("region", region, "world", world)));
    }

    /** Two fields must not share a cell: each would draw over the other and neither could restore it. */
    private void refuseOverlap(Field field, FieldRegions.Region region, FieldGrid grid) {
        for (Field other : fields.values()) {
            if (other.nodeId().equals(field.nodeId()) || !other.world().equals(field.world())) {
                continue;
            }
            Optional<FieldRegions.Region> otherRegion = regions.find(other.world(), other.region());
            if (otherRegion.isEmpty() || !otherRegion.get().boxMeets(region)) {
                continue;
            }
            FieldGrid otherGrid;
            try {
                otherGrid = scan(other, otherRegion.get());
            } catch (FieldException unusable) {
                // A field that can't be scanned can't be drawn either, so it is in nobody's way.
                continue;
            }
            if (grid.cells().stream().anyMatch(otherGrid::contains)) {
                throw new FieldException("node.field.overlaps", Map.of("region", region.id(), "other", other.nodeId()));
            }
        }
    }

    /** The database deletes a deleted node's field with it; this forgets it in memory too. */
    @Override
    public void deleted(Node node) {
        if (fields.remove(node.id()) != null) {
            notifyListeners(node.id());
        }
    }
}
