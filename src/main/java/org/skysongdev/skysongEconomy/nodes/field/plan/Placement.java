package org.skysongdev.skysongEconomy.nodes.field.plan;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceShape;

import java.util.List;
import java.util.Objects;

/**
 * One piece of a look at its place on a field.
 *
 * @param shape    the shape, already turned
 * @param x        the world x of the shape's west side
 * @param floor    the floor height it stands on; its lowest layer is at {@code floor + 1}
 * @param z        the world z of the shape's north side
 * @param feature  whether it is a counted feature, not fill
 * @param walkable whether animals may stand on its cells
 */
public record Placement(PieceShape shape, int x, int floor, int z, boolean feature, boolean walkable) {
    /**
     * A block of a placed piece, at its place in the world.
     *
     * @param block what to place
     * @param turns quarter turns clockwise the block was turned by with its shape
     */
    public record PlacedBlock(int x, int y, int z, BlockText block, int turns) {
    }

    /**
     * A furniture of a placed piece, at its place in the world.
     *
     * @param yaw     the way it faces, in degrees
     * @param id      the furniture's id in its plugin
     * @param variant its variant, {@code null} for the default one
     */
    public record PlacedFurniture(double x, double y, double z, float yaw, String id, String variant) {
    }

    public Placement {
        Objects.requireNonNull(shape, "shape");
    }

    /** @return the cells the piece stands on, row by row */
    public List<FieldCell> cells() {
        return shape.columns().stream().map(column -> new FieldCell(x + column.x(), floor, z + column.z())).toList();
    }

    /** @return its blocks at their places in the world, in the shape's order */
    public List<PlacedBlock> blocks() {
        return shape.blocks().stream()
                .map(block -> new PlacedBlock(x + block.x(), floor + 1 + block.y(), z + block.z(), block.block(), block.turns()))
                .toList();
    }

    /** @return its furniture at their places in the world */
    public List<PlacedFurniture> furniture() {
        return shape.furniture().stream()
                .map(item -> new PlacedFurniture(x + item.x(), floor + 1 + item.y(), z + item.z(), item.yaw(), item.id(),
                        item.variant()))
                .toList();
    }

    /** @return the middle of its box on the floor, for measuring how far pieces are apart */
    double centreX() {
        return x + shape.sizeX() / 2.0;
    }

    double centreZ() {
        return z + shape.sizeZ() / 2.0;
    }
}
