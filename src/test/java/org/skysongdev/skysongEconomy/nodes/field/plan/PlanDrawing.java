package org.skysongdev.skysongEconomy.nodes.field.plan;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.FieldGrid;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.look.Feature;
import org.skysongdev.skysongEconomy.nodes.field.look.Fill;
import org.skysongdev.skysongEconomy.nodes.field.look.Piece;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceCount;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceShape;

import java.util.ArrayList;
import java.util.List;

/** Draws plans as text for tests, and builds the pieces they use. */
final class PlanDrawing {
    private PlanDrawing() {
    }

    /**
     * @return the plan seen from above at floor 0: each piece's cells as the first letter of its
     *         shape's id, animals as {@code @}, free cells as {@code .}, everything else as {@code #}
     */
    static List<String> draw(FieldGrid grid, FieldPlan plan, int width, int depth) {
        char[][] rows = new char[depth][width];
        for (int z = 0; z < depth; z++) {
            for (int x = 0; x < width; x++) {
                rows[z][x] = grid.contains(new FieldCell(x, 0, z)) ? '.' : '#';
            }
        }
        for (Placement placement : plan.placements()) {
            for (FieldCell cell : placement.cells()) {
                rows[cell.z()][cell.x()] = placement.shape().id().charAt(0);
            }
        }
        for (AnimalSeat seat : plan.animals()) {
            rows[seat.cell().z()][seat.cell().x()] = '@';
        }
        List<String> drawn = new ArrayList<>();
        for (char[] row : rows) {
            drawn.add(new String(row));
        }
        return drawn;
    }

    /** @return a solid box of one block kind, {@code sizeX} by {@code sizeZ} and {@code sizeY} high */
    static PieceShape box(String id, int sizeX, int sizeY, int sizeZ) {
        List<PieceShape.Block> blocks = new ArrayList<>();
        for (int y = 0; y < sizeY; y++) {
            for (int z = 0; z < sizeZ; z++) {
                for (int x = 0; x < sizeX; x++) {
                    blocks.add(new PieceShape.Block(x, y, z, BlockText.parse("stone"), 0));
                }
            }
        }
        return new PieceShape(id, sizeX, sizeY, sizeZ, PieceShape.Footprint.COLUMNS, blocks, List.of());
    }

    static Piece piece(PieceShape shape) {
        return new Piece(List.of(shape), true, 0, false);
    }

    static Feature feature(PieceShape shape, int count, Feature.Where where) {
        return new Feature(piece(shape), new PieceCount.Fixed(count), where);
    }

    static Fill.Variant variant(PieceShape shape, double density) {
        return new Fill.Variant(piece(shape), density);
    }

    /** @return how many cells of the plan's fill belong to shapes of that id */
    static int cellsOf(FieldPlan plan, String shapeId) {
        return plan.placements().stream().filter(placement -> placement.shape().id().equals(shapeId))
                .mapToInt(placement -> placement.cells().size()).sum();
    }
}
