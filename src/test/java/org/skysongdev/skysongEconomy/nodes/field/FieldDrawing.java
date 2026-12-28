package org.skysongdev.skysongEconomy.nodes.field;

import java.util.ArrayList;
import java.util.List;

/**
 * Fields drawn as text for tests, seen from above with north at the top. Each row is a line of z,
 * each character a block of x. {@code .} is a usable cell; any other character is not.
 */
public final class FieldDrawing {
    private FieldDrawing() {
    }

    /** @return the grid of the {@code .} characters, all at floor height 0 */
    public static FieldGrid grid(String... rows) {
        return gridAt(0, rows);
    }

    /** @return the grid of the {@code .} characters at that floor height */
    public static FieldGrid gridAt(int y, String... rows) {
        return FieldGrid.of(cellsAt(y, rows));
    }

    /** @return the cells of the {@code .} characters at that floor height */
    public static List<FieldCell> cellsAt(int y, String... rows) {
        List<FieldCell> cells = new ArrayList<>();
        for (int z = 0; z < rows.length; z++) {
            for (int x = 0; x < rows[z].length(); x++) {
                if (rows[z].charAt(x) == '.') {
                    cells.add(new FieldCell(x, y, z));
                }
            }
        }
        return cells;
    }

    /** @return the grid's ring numbers drawn back as text, with {@code #} where there is no cell */
    public static List<String> rings(FieldGrid grid, int y, int width, int depth) {
        List<String> rows = new ArrayList<>();
        for (int z = 0; z < depth; z++) {
            StringBuilder row = new StringBuilder();
            for (int x = 0; x < width; x++) {
                FieldCell cell = new FieldCell(x, y, z);
                row.append(grid.contains(cell) ? Character.forDigit(grid.ring(cell), 36) : '#');
            }
            rows.add(row.toString());
        }
        return rows;
    }
}
