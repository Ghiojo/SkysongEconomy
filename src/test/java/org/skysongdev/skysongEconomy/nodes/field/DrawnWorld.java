package org.skysongdev.skysongEconomy.nodes.field;

import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldCanvas;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * One world drawn for tests, with box regions in it. It is stone everywhere until a test puts
 * blocks down. Every world name reads the same blocks; regions belong to the world they are added to.
 * It is also a {@link FieldCanvas}: the renderer can draw in it, and a test can make it fail
 * part-way to stand in for a crash.
 */
public final class DrawnWorld implements FieldCanvas, FieldRegions {
    /** The world most tests use. */
    public static final String WORLD = "world";

    private final Map<FieldCell, BlockText> blocks = new HashMap<>();
    private final Map<String, Region> regions = new HashMap<>();
    private int setsUntilCrash = -1;
    private int sets;

    /** Fills a box with one block. */
    public DrawnWorld fill(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        BlockText text = BlockText.parse(block);
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    blocks.put(new FieldCell(x, y, z), text);
                }
            }
        }
        return this;
    }

    /**
     * Lays a floor of one block at height {@code y} with air above it, up to {@code y + 3}.
     */
    public DrawnWorld floor(int x1, int z1, int x2, int z2, int y, String block) {
        fill(x1, y, z1, x2, y, z2, block);
        return fill(x1, y + 1, z1, x2, y + 3, z2, "air");
    }

    /** Adds a box region to {@link #WORLD}. */
    public DrawnWorld region(String id, int x1, int y1, int z1, int x2, int y2, int z2) {
        return region(WORLD, id, x1, y1, z1, x2, y2, z2);
    }

    /** Adds a box region to that world. */
    public DrawnWorld region(String world, String id, int x1, int y1, int z1, int x2, int y2, int z2) {
        regions.put(world + "/" + id, new Box(id, new FieldSpace.Corner(x1, y1, z1), new FieldSpace.Corner(x2, y2, z2)));
        return this;
    }

    /** Deletes a region of {@link #WORLD}. */
    public void removeRegion(String id) {
        regions.remove(WORLD + "/" + id);
    }

    @Override
    public BlockText blockAt(String world, int x, int y, int z) {
        return blocks.getOrDefault(new FieldCell(x, y, z), BlockText.parse("stone"));
    }

    /** @return the block there, as a test writes it: {@code wheat[age=7]} */
    public String at(int x, int y, int z) {
        return blockAt(WORLD, x, y, z).toString();
    }

    /**
     * A turned block gets the state {@code turned=<quarter turns>}, standing in for the facing a
     * real block would get.
     */
    @Override
    public BlockText exact(BlockText block, int turns) {
        if (turns == 0) {
            return block;
        }
        Map<String, String> states = new TreeMap<>(block.states());
        states.put("turned", Integer.toString(turns));
        return new BlockText(block.source(), block.id(), states);
    }

    @Override
    public void set(String world, int x, int y, int z, BlockText block) {
        if (setsUntilCrash == 0) {
            throw new IllegalStateException("the server crashed");
        }
        if (setsUntilCrash > 0) {
            setsUntilCrash--;
        }
        sets++;
        blocks.put(new FieldCell(x, y, z), block);
    }

    /** Makes the world fail once that many more blocks have been set; a negative number never fails. */
    public void crashAfter(int moreSets) {
        setsUntilCrash = moreSets;
    }

    /** @return how many blocks were set through the canvas so far */
    public int sets() {
        return sets;
    }

    @Override
    public Optional<Region> find(String world, String region) {
        return Optional.ofNullable(regions.get(world + "/" + region.toLowerCase(Locale.ROOT)));
    }

    @Override
    public List<String> ids(String world) {
        return regions.keySet().stream().filter(key -> key.startsWith(world + "/"))
                .map(key -> key.substring(world.length() + 1)).sorted().toList();
    }

    private record Box(String id, FieldSpace.Corner lowest, FieldSpace.Corner highest) implements Region {
        @Override
        public boolean contains(int x, int y, int z) {
            return x >= lowest.x() && x <= highest.x() && y >= lowest.y() && y <= highest.y()
                    && z >= lowest.z() && z <= highest.z();
        }
    }
}
