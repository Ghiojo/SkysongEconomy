package org.skysongdev.skysongEconomy.nodes.field.look;

import org.skysongdev.skysongEconomy.nodes.field.FieldSpace;
import org.skysongdev.skysongEconomy.nodes.field.FieldWorld;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Turns a box of the world into a schematic: every block in it that isn't empty, with its exact
 * states, at its place counted from the box's north-west bottom corner, and every furniture
 * standing in it. The box is kept as
 * selected, so staff decide how much room a piece takes; with the default footprint only the
 * columns that hold a block are reserved on the floor.
 */
public final class SchematicCapture {
    /** The most blocks a selection may hold: 32 by 32 on the floor and 32 high. */
    public static final int MAX_VOLUME = 32 * 32 * 32;

    private final FieldWorld world;
    private final Predicate<BlockText> isEmpty;
    private final FurnitureFinder furniture;

    /**
     * @param world   the blocks to read
     * @param isEmpty whether a block counts as empty and is left out, as air is
     */
    public SchematicCapture(FieldWorld world, Predicate<BlockText> isEmpty) {
        this(world, isEmpty, FurnitureFinder.NONE);
    }

    /**
     * @param world     the blocks to read
     * @param isEmpty   whether a block counts as empty and is left out, as air is
     * @param furniture finds the furniture standing in a box
     */
    public SchematicCapture(FieldWorld world, Predicate<BlockText> isEmpty, FurnitureFinder furniture) {
        this.world = world;
        this.isEmpty = isEmpty;
        this.furniture = furniture;
    }

    /**
     * A box of blocks in a world, both corners included.
     *
     * @param world   the world's name
     * @param lowest  the corner with the lowest x, y and z
     * @param highest the corner with the highest x, y and z
     */
    public record Box(String world, FieldSpace.Corner lowest, FieldSpace.Corner highest) {
        /** @return how many blocks the box holds */
        public long volume() {
            return (long) (highest.x() - lowest.x() + 1) * (highest.y() - lowest.y() + 1)
                    * (highest.z() - lowest.z() + 1);
        }
    }

    /**
     * What a capture found.
     *
     * @param shape   the schematic; empty when the box holds nothing that can be saved
     * @param leftOut how many blocks were left out because they are neither Minecraft's own nor
     *                from a custom block plugin the field code can place
     */
    public record Captured(Optional<PieceShape> shape, int leftOut) {
    }

    /**
     * @param id        the schematic's id, its file name
     * @param footprint which columns the piece reserves on the floor
     * @throws IllegalArgumentException when the box holds more than {@link #MAX_VOLUME} blocks
     */
    public Captured capture(String id, Box box, PieceShape.Footprint footprint) {
        if (box.volume() > MAX_VOLUME) {
            throw new IllegalArgumentException("The box holds " + box.volume() + " blocks, more than " + MAX_VOLUME);
        }
        FieldSpace.Corner low = box.lowest();
        FieldSpace.Corner high = box.highest();
        List<PieceShape.Block> blocks = new ArrayList<>();
        int leftOut = 0;
        for (int y = low.y(); y <= high.y(); y++) {
            for (int z = low.z(); z <= high.z(); z++) {
                for (int x = low.x(); x <= high.x(); x++) {
                    BlockText block = world.blockAt(box.world(), x, y, z);
                    if (isEmpty.test(block)) {
                        continue;
                    }
                    if (block.isVanilla() || block.source().equals(BlockText.CRAFT_ENGINE)) {
                        blocks.add(new PieceShape.Block(x - low.x(), y - low.y(), z - low.z(), block, 0));
                    } else {
                        leftOut++;
                    }
                }
            }
        }
        // Furniture keeps its exact place and facing, counted from the same corner as the blocks.
        List<PieceShape.Furniture> items = furniture.within(box).stream()
                .sorted(Comparator.comparingDouble(FurnitureFinder.Found::y).thenComparingDouble(FurnitureFinder.Found::z)
                        .thenComparingDouble(FurnitureFinder.Found::x))
                .map(found -> new PieceShape.Furniture(found.x() - low.x(), found.y() - low.y(), found.z() - low.z(),
                        found.yaw(), found.id(), found.variant()))
                .toList();
        if (blocks.isEmpty() && items.isEmpty()) {
            return new Captured(Optional.empty(), leftOut);
        }
        return new Captured(Optional.of(new PieceShape(id, high.x() - low.x() + 1, high.y() - low.y() + 1,
                high.z() - low.z() + 1, footprint, blocks, items)), leftOut);
    }
}
