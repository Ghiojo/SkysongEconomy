package org.skysongdev.skysongEconomy.nodes.field.look;

import org.skysongdev.skysongEconomy.config.FileEntry;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * The blocks and furniture of one thing a field can place, relative to its north-west bottom
 * corner. Its lowest layer ({@code y} 0) sits directly on top of the ground. A schematic file is
 * one shape; a single block or a single furniture is a shape too.
 * <p>
 * The <em>footprint</em> is the columns the shape needs a usable cell under. Immutable.
 *
 * @param id        the schematic file's name, or the block's or furniture's text
 * @param sizeX     blocks west to east
 * @param sizeY     blocks bottom to top
 * @param sizeZ     blocks north to south
 * @param footprint which columns the shape reserves
 * @param blocks    its blocks; air is never listed
 * @param furniture its furniture
 */
public record PieceShape(String id, int sizeX, int sizeY, int sizeZ, Footprint footprint, List<Block> blocks,
                         List<Furniture> furniture) implements FileEntry {
    /** Which columns a shape reserves on the floor. */
    public enum Footprint {
        /** Only the columns that hold a block or a furniture: the tightest shape that can't overhang. */
        COLUMNS,
        /** Every column of the box, for furniture whose model is wider than its blocks. */
        BOX
    }

    /**
     * One block of a shape.
     *
     * @param block what to place
     * @param turns quarter turns clockwise, seen from above, the block was turned by with its shape
     */
    public record Block(int x, int y, int z, BlockText block, int turns) {
        public Block {
            Objects.requireNonNull(block, "block");
        }
    }

    /**
     * One furniture of a shape. Furniture is an entity, so its position is exact, not a block.
     *
     * @param x       blocks east of the shape's west side
     * @param y       blocks above the top of the ground
     * @param z       blocks south of the shape's north side
     * @param yaw     the way it faces, in degrees
     * @param id      the furniture's id in its plugin, such as {@code default:bench}
     * @param variant the furniture's variant, {@code null} for its default one
     */
    public record Furniture(double x, double y, double z, float yaw, String id, String variant) {
        public Furniture {
            Objects.requireNonNull(id, "id");
        }
    }

    /** A column of a shape, by its place in the shape's box. */
    public record Column(int x, int z) implements Comparable<Column> {
        @Override
        public int compareTo(Column other) {
            return z != other.z ? Integer.compare(z, other.z) : Integer.compare(x, other.x);
        }
    }

    public PieceShape {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(footprint, "footprint");
        blocks = List.copyOf(blocks);
        furniture = List.copyOf(furniture);
        if (sizeX < 1 || sizeY < 1 || sizeZ < 1) {
            throw new IllegalArgumentException("a size must be 1 or more");
        }
        if (blocks.isEmpty() && furniture.isEmpty()) {
            throw new IllegalArgumentException("it holds no block and no furniture");
        }
        Set<List<Integer>> taken = new HashSet<>();
        for (Block block : blocks) {
            if (block.x() < 0 || block.x() >= sizeX || block.y() < 0 || block.y() >= sizeY || block.z() < 0
                    || block.z() >= sizeZ) {
                throw new IllegalArgumentException("the block at " + block.x() + ", " + block.y() + ", " + block.z()
                        + " is outside the size");
            }
            if (!taken.add(List.of(block.x(), block.y(), block.z()))) {
                throw new IllegalArgumentException("two blocks are at " + block.x() + ", " + block.y() + ", " + block.z());
            }
        }
        for (Furniture item : furniture) {
            if (item.x() < 0 || item.x() > sizeX || item.y() < 0 || item.y() > sizeY || item.z() < 0 || item.z() > sizeZ) {
                throw new IllegalArgumentException("the furniture " + item.id() + " is outside the size");
            }
        }
    }

    /** @return the shape of one block */
    public static PieceShape ofBlock(BlockText block) {
        return new PieceShape(block.toString(), 1, 1, 1, Footprint.COLUMNS, List.of(new Block(0, 0, 0, block, 0)), List.of());
    }

    /**
     * @return the shape of one furniture standing in the middle of a box of that size, which it
     *         reserves whole because the plugin can't see how large its model is
     */
    public static PieceShape ofFurniture(String id, String variant, int sizeX, int sizeY, int sizeZ) {
        return new PieceShape(id, sizeX, sizeY, sizeZ, Footprint.BOX, List.of(),
                List.of(new Furniture(sizeX / 2.0, 0, sizeZ / 2.0, 0, id, variant)));
    }

    /** @return the columns that need a usable cell under them, row by row; never empty */
    public Set<Column> columns() {
        Set<Column> columns = new TreeSet<>();
        if (footprint == Footprint.BOX) {
            for (int z = 0; z < sizeZ; z++) {
                for (int x = 0; x < sizeX; x++) {
                    columns.add(new Column(x, z));
                }
            }
            return columns;
        }
        blocks.forEach(block -> columns.add(new Column(block.x(), block.z())));
        // A furniture on the very east or south side still stands in the last column.
        furniture.forEach(item -> columns.add(new Column(
                Math.min(sizeX - 1, (int) Math.floor(item.x())), Math.min(sizeZ - 1, (int) Math.floor(item.z())))));
        return columns;
    }

    /** @return how many columns the shape reserves */
    public int area() {
        return columns().size();
    }

    /** @return whether a block of it comes from a custom block plugin */
    public boolean hasCustomBlocks() {
        return blocks.stream().anyMatch(block -> !block.block().isVanilla());
    }

    /**
     * Turns the shape clockwise, seen from above. Blocks move and remember the turn, so the
     * server can turn stairs, logs and the like with them; furniture turns its facing.
     *
     * @param quarterTurns how many quarter turns; any whole number
     * @return the turned shape, this one for a multiple of 4
     */
    public PieceShape rotated(int quarterTurns) {
        int turns = Math.floorMod(quarterTurns, 4);
        PieceShape shape = this;
        for (int i = 0; i < turns; i++) {
            shape = shape.quarterTurn();
        }
        return shape;
    }

    private PieceShape quarterTurn() {
        List<Block> turnedBlocks = new ArrayList<>(blocks.size());
        for (Block block : blocks) {
            turnedBlocks.add(new Block(sizeZ - 1 - block.z(), block.y(), block.x(), block.block(),
                    (block.turns() + 1) % 4));
        }
        List<Furniture> turnedFurniture = new ArrayList<>(furniture.size());
        for (Furniture item : furniture) {
            turnedFurniture.add(new Furniture(sizeZ - item.z(), item.y(), item.x(), (item.yaw() + 90) % 360, item.id(),
                    item.variant()));
        }
        return new PieceShape(id, sizeZ, sizeY, sizeX, footprint, turnedBlocks, turnedFurniture);
    }
}
