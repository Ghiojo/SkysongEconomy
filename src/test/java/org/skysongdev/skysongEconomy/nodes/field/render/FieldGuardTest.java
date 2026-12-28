package org.skysongdev.skysongEconomy.nodes.field.render;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.nodes.field.DrawnWorld;
import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.FieldSettings;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceShape;
import org.skysongdev.skysongEconomy.nodes.field.plan.FieldPlan;
import org.skysongdev.skysongEconomy.nodes.field.plan.Placement;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A 4 by 1 strip of dirt at y 64. The plan turns x 0 to farmland and puts wheat on x 0 and x 1. */
class FieldGuardTest {
    private static final BlockText AIR = BlockText.parse("air");

    private final DrawnWorld world = new DrawnWorld().floor(0, 0, 3, 0, 64, "dirt");
    private final MemoryPlantedFieldRepository repository = new MemoryPlantedFieldRepository();
    private final FieldRenderer renderer = new FieldRenderer(world, AIR::covers, repository);
    private FieldSettings settings = FieldSettings.DEFAULT;
    private final FieldGuard guard = new FieldGuard(renderer, () -> settings);

    private static Placement wheat(int x) {
        return new Placement(PieceShape.ofBlock(BlockText.parse("wheat[age=7]")), x, 64, 0, false, true);
    }

    private void populate() {
        renderer.populate("north", "wheat", "wheat_field", 1L, DrawnWorld.WORLD, new FieldPlan(
                Map.of(new FieldCell(0, 64, 0), BlockText.parse("farmland")), List.of(wheat(0), wheat(1)), List.of()));
    }

    private boolean guarded(int x, int y) {
        return guard.isFieldBlock(DrawnWorld.WORLD, x, y, 0);
    }

    @Test
    void whatThePluginPlacedIsGuardedAndNothingElse() {
        populate();

        assertTrue(guarded(0, 64), "swapped ground");
        assertTrue(guarded(0, 65), "a piece");
        assertTrue(guarded(1, 65), "a piece");
        assertFalse(guarded(1, 64), "ground the look left alone");
        assertFalse(guarded(2, 65), "free air in the field");
        assertFalse(guarded(0, 66), "above a piece");
        assertFalse(guard.isFieldBlock("world_nether", 0, 65, 0));
    }

    @Test
    void nothingIsGuardedBeforePlantingOrAfterClearing() {
        assertFalse(guarded(0, 65));
        populate();

        renderer.clear("north");

        assertFalse(guarded(0, 64));
        assertFalse(guarded(0, 65));
    }

    @Test
    void theGuardIsBackAfterARestart() {
        populate();

        FieldRenderer restarted = new FieldRenderer(world, AIR::covers, repository);
        restarted.loadAll();

        assertTrue(new FieldGuard(restarted, () -> settings).isFieldBlock(DrawnWorld.WORLD, 1, 65, 0));
    }

    @Test
    void aFieldCaughtMidDrawingIsGuardedAsAWhole() {
        // The journal is saved before the first block: also the blocks not placed yet are the field's.
        world.crashAfter(1);
        assertThrows(IllegalStateException.class, this::populate);

        assertTrue(guarded(1, 65));
    }

    @Test
    void staffMayAlwaysChangeFieldBlocksAndPlayersOnlyWhenTheSettingsSaySo() {
        assertTrue(guard.mayChange(true));
        assertFalse(guard.mayChange(false));

        FieldSettings base = FieldSettings.DEFAULT;
        settings = new FieldSettings(base.enabled(), base.baseSets(), base.emptyBlocks(), base.limits(), base.maxHeight(),
                base.maxAnimals(), base.animation(), true, base.animals());

        assertTrue(guard.mayChange(false));
    }
}
