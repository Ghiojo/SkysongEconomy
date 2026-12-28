package org.skysongdev.skysongEconomy.nodes.field.plan;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.FieldGrid;
import org.skysongdev.skysongEconomy.nodes.field.look.Piece;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceShape;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.NavigableSet;
import java.util.Set;
import java.util.TreeSet;

/**
 * What is taken on a field while it is being planned, and the fit test every piece must pass.
 * <p>
 * A shape fits at a place when:
 * <ol>
 *   <li>every column of its footprint stands on a usable cell that is still free, all at one floor height;</li>
 *   <li>every block of it lands in free space inside the region ({@link FieldSurvey});</li>
 *   <li>none of it is higher above the floor than the height limit;</li>
 *   <li>no block lands where an earlier piece of the plan already has one.</li>
 * </ol>
 * A fence post stands on a block that is not a cell, so rule 1 keeps every piece off it and a
 * canopy reaching over it fails the same rule. A shape that reserves its whole box must have the
 * whole box free. Not thread-safe.
 */
final class Occupancy {
    private final FieldGrid grid;
    private final FieldSurvey survey;
    private final int maxHeight;
    private final NavigableSet<FieldCell> free;
    private final Set<FieldCell> blocked = new HashSet<>();
    private final Set<List<Integer>> takenSpace = new HashSet<>();

    /**
     * @param grid      the field's cells
     * @param survey    the space above them
     * @param maxHeight how many blocks above the floor a piece may reach
     */
    Occupancy(FieldGrid grid, FieldSurvey survey, int maxHeight) {
        this.grid = grid;
        this.survey = survey;
        this.maxHeight = maxHeight;
        this.free = new TreeSet<>(grid.cells());
    }

    /** @return the cells no piece stands on or keeps clear, in cell order; a live view */
    NavigableSet<FieldCell> free() {
        return free;
    }

    boolean isFree(FieldCell cell) {
        return free.contains(cell);
    }

    /** @return the cells animals may stand on: every cell not under a piece they can't walk on */
    List<FieldCell> walkable() {
        List<FieldCell> walkable = new ArrayList<>();
        for (FieldCell cell : grid.cells()) {
            if (!blocked.contains(cell)) {
                walkable.add(cell);
            }
        }
        return walkable;
    }

    /**
     * The fit test.
     *
     * @param shape the shape, already turned
     * @param x     the world x of its west side
     * @param floor the floor height it would stand on
     * @param z     the world z of its north side
     */
    boolean fits(PieceShape shape, int x, int floor, int z) {
        if (shape.sizeY() > maxHeight) {
            return false;
        }
        for (PieceShape.Column column : shape.columns()) {
            if (!free.contains(new FieldCell(x + column.x(), floor, z + column.z()))) {
                return false;
            }
        }
        for (List<Integer> space : spaceOf(shape, x, floor, z)) {
            if (takenSpace.contains(space) || !survey.isFree(space.get(0), space.get(1), space.get(2))) {
                return false;
            }
        }
        return true;
    }

    /** Takes the cells and the space of a piece that {@link #fits}, and keeps its gap clear. */
    Placement place(Piece piece, PieceShape shape, int x, int floor, int z, boolean feature) {
        Placement placement = new Placement(shape, x, floor, z, feature, piece.walkable());
        for (FieldCell cell : placement.cells()) {
            free.remove(cell);
            if (!piece.walkable()) {
                blocked.add(cell);
            }
            for (int dz = -piece.gap(); dz <= piece.gap(); dz++) {
                for (int dx = -piece.gap(); dx <= piece.gap(); dx++) {
                    free.remove(cell.offset(dx, dz));
                }
            }
        }
        takenSpace.addAll(spaceOf(shape, x, floor, z));
        return placement;
    }

    /** The blocks of space a shape needs: its own blocks and furniture, or its whole box. */
    private static List<List<Integer>> spaceOf(PieceShape shape, int x, int floor, int z) {
        List<List<Integer>> space = new ArrayList<>();
        int bottom = floor + 1;
        if (shape.footprint() == PieceShape.Footprint.BOX) {
            for (int dy = 0; dy < shape.sizeY(); dy++) {
                for (int dz = 0; dz < shape.sizeZ(); dz++) {
                    for (int dx = 0; dx < shape.sizeX(); dx++) {
                        space.add(List.of(x + dx, bottom + dy, z + dz));
                    }
                }
            }
            return space;
        }
        for (PieceShape.Block block : shape.blocks()) {
            space.add(List.of(x + block.x(), bottom + block.y(), z + block.z()));
        }
        for (PieceShape.Furniture item : shape.furniture()) {
            space.add(List.of(x + Math.min(shape.sizeX() - 1, (int) Math.floor(item.x())),
                    bottom + Math.min(shape.sizeY() - 1, (int) Math.floor(item.y())),
                    z + Math.min(shape.sizeZ() - 1, (int) Math.floor(item.z()))));
        }
        return space;
    }
}
