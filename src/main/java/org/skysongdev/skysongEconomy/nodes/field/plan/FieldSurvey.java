package org.skysongdev.skysongEconomy.nodes.field.plan;

/**
 * The space above a field as the planner sees it. The server's implementation asks the
 * WorldGuard region and the world's blocks; tests draw one.
 */
@FunctionalInterface
public interface FieldSurvey {
    /** A field with nothing above it and no region top. For tests. */
    FieldSurvey OPEN = (x, y, z) -> true;

    /** @return whether that block is inside the field's region and is free space right now */
    boolean isFree(int x, int y, int z);
}
