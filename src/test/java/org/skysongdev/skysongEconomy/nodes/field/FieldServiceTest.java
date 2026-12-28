package org.skysongdev.skysongEconomy.nodes.field;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.nodes.Node;
import org.skysongdev.skysongEconomy.nodes.NodeKind;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldServiceTest {
    private static final List<BlockText> FARMLAND = List.of(BlockText.parse("farmland"));

    private final DrawnWorld world = new DrawnWorld();
    private final MemoryFieldRepository repository = new MemoryFieldRepository();
    private FieldSettings settings = FieldSettings.DEFAULT;
    private BlockChecker checker = BlockChecker.ANY;
    private final FieldService service = new FieldService(world, world, () -> settings,
            block -> checker.problem(block), repository);

    private static Node farm(String id) {
        return Node.create(id, NodeKind.FARM, "crops", null);
    }

    private static FieldSettings withLimits(FieldLimits limits) {
        FieldSettings base = FieldSettings.DEFAULT;
        return new FieldSettings(base.enabled(), base.baseSets(), base.emptyBlocks(), limits, base.maxHeight(),
                base.maxAnimals(), base.animation(), base.playersMayBreak(), base.animals());
    }

    private static FieldSettings withBaseSets(Map<String, List<BlockText>> sets) {
        FieldSettings base = FieldSettings.DEFAULT;
        return new FieldSettings(base.enabled(), sets, base.emptyBlocks(), base.limits(), base.maxHeight(),
                base.maxAnimals(), base.animation(), base.playersMayBreak(), base.animals());
    }

    private String refusal(Runnable action) {
        return assertThrows(FieldException.class, action::run).messageKey();
    }

    @Test
    void declaringAFieldSavesItAndCountsItsCells() {
        world.floor(0, 0, 3, 2, 64, "farmland").region("wheat_field", 0, 60, 0, 3, 70, 2);

        FieldService.Declared declared = service.declare(farm("north"), DrawnWorld.WORLD, "Wheat_Field", FARMLAND);

        assertEquals(new Field("north", DrawnWorld.WORLD, "wheat_field", FARMLAND), declared.field());
        assertEquals(12, declared.grid().size());
        assertEquals(Optional.of(declared.field()), service.find("north"));
        assertEquals(declared.field(), repository.saved().get("north"));
    }

    @Test
    void onlyBaseBlocksWithFreeSpaceAboveAreCells() {
        world.floor(0, 0, 3, 0, 64, "farmland").region("field", 0, 60, 0, 3, 70, 0);
        world.fill(1, 64, 0, 1, 64, 0, "dirt");
        world.fill(2, 65, 0, 2, 65, 0, "oak_fence");

        FieldGrid grid = service.declare(farm("north"), DrawnWorld.WORLD, "field", FARMLAND).grid();

        assertEquals(List.of(new FieldCell(0, 64, 0), new FieldCell(3, 64, 0)), List.copyOf(grid.cells()));
    }

    @Test
    void aBaseBlockWithoutStatesCoversEveryStateOfIt() {
        world.floor(0, 0, 1, 0, 64, "farmland[moisture=7]").region("field", 0, 60, 0, 1, 70, 0);

        assertEquals(2, service.declare(farm("north"), DrawnWorld.WORLD, "field", FARMLAND).grid().size());
    }

    @Test
    void declaringAgainReplacesTheNodesField() {
        world.floor(0, 0, 3, 0, 64, "farmland").region("old", 0, 60, 0, 1, 70, 0).region("new", 2, 60, 0, 3, 70, 0);
        service.declare(farm("north"), DrawnWorld.WORLD, "old", FARMLAND);

        service.declare(farm("north"), DrawnWorld.WORLD, "new", FARMLAND);

        assertEquals("new", service.find("north").orElseThrow().region());
        assertEquals(1, service.all().size());
    }

    @Test
    void onlyFarmNodesHaveFields() {
        world.floor(0, 0, 1, 0, 64, "farmland").region("field", 0, 60, 0, 1, 70, 0);
        Node mine = Node.create("mine", NodeKind.RANDOM, "ores", null);

        assertEquals("node.field.not-a-farm",
                refusal(() -> service.declare(mine, DrawnWorld.WORLD, "field", FARMLAND)));
    }

    @Test
    void anUnknownRegionOrWorldIsRefused() {
        world.region("field", 0, 60, 0, 1, 70, 0);

        assertEquals("node.field.region-not-found",
                refusal(() -> service.declare(farm("north"), DrawnWorld.WORLD, "feild", FARMLAND)));
        assertEquals("node.field.region-not-found",
                refusal(() -> service.declare(farm("north"), "nether", "field", FARMLAND)));
    }

    @Test
    void aRegionWithoutUsableFloorIsRefused() {
        world.region("field", 0, 60, 0, 1, 70, 0);

        FieldException refused = assertThrows(FieldException.class,
                () -> service.declare(farm("north"), DrawnWorld.WORLD, "field", FARMLAND));

        assertEquals("node.field.no-cells", refused.messageKey());
        assertEquals("farmland", refused.placeholders().get("blocks"));
        assertTrue(service.find("north").isEmpty());
    }

    @Test
    void aRegionPastTheLimitsIsRefused() {
        world.floor(0, 0, 9, 9, 64, "farmland").region("field", 0, 60, 0, 9, 70, 9);

        settings = withLimits(new FieldLimits(500, 4_096));
        FieldException tooLarge = assertThrows(FieldException.class,
                () -> service.declare(farm("north"), DrawnWorld.WORLD, "field", FARMLAND));
        assertEquals("node.field.region-too-large", tooLarge.messageKey());
        assertEquals("1100", tooLarge.placeholders().get("found"));
        assertEquals("500", tooLarge.placeholders().get("allowed"));

        settings = withLimits(new FieldLimits(250_000, 50));
        assertEquals("node.field.too-many-cells",
                refusal(() -> service.declare(farm("north"), DrawnWorld.WORLD, "field", FARMLAND)));
    }

    @Test
    void twoFieldsMayNotShareACell() {
        world.floor(0, 0, 5, 0, 64, "farmland")
                .region("west", 0, 60, 0, 3, 70, 0)
                .region("east", 3, 60, 0, 5, 70, 0);
        service.declare(farm("north"), DrawnWorld.WORLD, "west", FARMLAND);

        FieldException refused = assertThrows(FieldException.class,
                () -> service.declare(farm("south"), DrawnWorld.WORLD, "east", FARMLAND));

        assertEquals("node.field.overlaps", refused.messageKey());
        assertEquals("north", refused.placeholders().get("other"));
        assertTrue(service.find("south").isEmpty());
    }

    @Test
    void regionsThatOverlapWithoutSharingACellAreFine() {
        // The regions cross, but the shared column is a path, not floor.
        world.floor(0, 0, 5, 0, 64, "farmland")
                .region("west", 0, 60, 0, 3, 70, 0)
                .region("east", 3, 60, 0, 5, 70, 0);
        world.fill(3, 64, 0, 3, 64, 0, "dirt_path");
        service.declare(farm("north"), DrawnWorld.WORLD, "west", FARMLAND);

        service.declare(farm("south"), DrawnWorld.WORLD, "east", FARMLAND);

        assertEquals(2, service.all().size());
    }

    @Test
    void theSameSpotInAnotherWorldIsNotAnOverlap() {
        world.floor(0, 0, 3, 0, 64, "farmland")
                .region("field", 0, 60, 0, 3, 70, 0)
                .region("nether", "field", 0, 60, 0, 3, 70, 0);
        service.declare(farm("north"), DrawnWorld.WORLD, "field", FARMLAND);

        service.declare(farm("south"), "nether", "field", FARMLAND);

        assertEquals(2, service.all().size());
    }

    @Test
    void aFieldWhoseRegionIsGoneIsInNobodysWay() {
        world.floor(0, 0, 3, 0, 64, "farmland").region("old", 0, 60, 0, 3, 70, 0).region("new", 0, 60, 0, 3, 70, 0);
        service.declare(farm("north"), DrawnWorld.WORLD, "old", FARMLAND);
        world.removeRegion("old");

        service.declare(farm("south"), DrawnWorld.WORLD, "new", FARMLAND);

        assertEquals("node.field.region-not-found", refusal(() -> service.scan(service.find("north").orElseThrow())));
    }

    @Test
    void scanningFollowsWhatIsBuiltInTheField() {
        world.floor(0, 0, 3, 0, 64, "farmland").region("field", 0, 60, 0, 3, 70, 0);
        Field field = service.declare(farm("north"), DrawnWorld.WORLD, "field", FARMLAND).field();

        world.fill(0, 65, 0, 0, 65, 0, "hay_block");

        assertEquals(3, service.scan(field).size());
    }

    @Test
    void theBlocksCountedAsEmptyComeFromTheSettingsInUse() {
        world.floor(0, 0, 3, 0, 64, "farmland").region("field", 0, 60, 0, 3, 70, 0);
        world.fill(0, 65, 0, 0, 65, 0, "short_grass");
        Field field = service.declare(farm("north"), DrawnWorld.WORLD, "field", FARMLAND).field();
        assertEquals(3, service.scan(field).size());

        FieldSettings base = FieldSettings.DEFAULT;
        settings = new FieldSettings(base.enabled(), base.baseSets(),
                List.of(BlockText.parse("air"), BlockText.parse("short_grass")), base.limits(), base.maxHeight(),
                base.maxAnimals(), base.animation(), base.playersMayBreak(), base.animals());

        assertEquals(4, service.scan(field).size());
    }

    @Test
    void unsettingForgetsAndDeletesTheField() {
        world.floor(0, 0, 3, 0, 64, "farmland").region("field", 0, 60, 0, 3, 70, 0);
        Field field = service.declare(farm("north"), DrawnWorld.WORLD, "field", FARMLAND).field();

        assertEquals(Optional.of(field), service.unset("north"));

        assertTrue(service.find("north").isEmpty());
        assertTrue(repository.saved().isEmpty());
        assertEquals(Optional.empty(), service.unset("north"));
    }

    @Test
    void aDeletedNodesFieldIsForgotten() {
        world.floor(0, 0, 3, 0, 64, "farmland").region("field", 0, 60, 0, 3, 70, 0);
        Node node = farm("north");
        service.declare(node, DrawnWorld.WORLD, "field", FARMLAND);

        service.deleted(node);

        assertTrue(service.find("north").isEmpty());
    }

    @Test
    void savedFieldsLoadAgain() {
        Field saved = new Field("north", DrawnWorld.WORLD, "field", FARMLAND);
        repository.save(saved);

        assertEquals(1, service.loadAll());

        assertEquals(List.of(saved), List.copyOf(service.all()));
    }

    @Test
    void baseBlocksAreTypedWithCommasBetweenThem() {
        assertEquals(List.of(BlockText.parse("farmland[moisture=7]"), BlockText.parse("dirt"),
                        BlockText.parse("ce:default:rich_soil[wet=true,tilled=true]")),
                service.readBaseBlocks("farmland[moisture=7],Dirt,ce:default:rich_soil[wet=true,tilled=true]"));
    }

    @Test
    void aBaseBlockSetIsTypedWithAHash() {
        settings = withBaseSets(Map.of("soil", List.of(BlockText.parse("farmland"), BlockText.parse("dirt"))));

        assertEquals(settings.baseSets().get("soil"), service.readBaseBlocks("#Soil"));

        FieldException unknown = assertThrows(FieldException.class, () -> service.readBaseBlocks("#sand"));
        assertEquals("node.field.unknown-base-set", unknown.messageKey());
        assertEquals("soil", unknown.placeholders().get("sets"));
    }

    @Test
    void aBaseBlockThatCantBeReadOrIsntOnTheServerIsRefused() {
        assertEquals("node.field.invalid-block", refusal(() -> service.readBaseBlocks("farm land")));
        assertEquals("node.field.invalid-block", refusal(() -> service.readBaseBlocks("dirt,")));

        checker = block -> block.id().equals("farmlnad") ? Optional.of("there is no such block") : Optional.empty();
        FieldException refused = assertThrows(FieldException.class, () -> service.readBaseBlocks("dirt,farmlnad"));
        assertEquals("farmlnad", refused.placeholders().get("block"));
        assertEquals("there is no such block", refused.placeholders().get("reason"));
    }

    @Test
    void regionBoxesMeetWhenTheyShareABlock() {
        world.region("a", 0, 0, 0, 4, 4, 4).region("touching", 4, 4, 4, 8, 8, 8).region("apart", 5, 0, 0, 9, 4, 4);
        FieldRegions.Region a = world.find(DrawnWorld.WORLD, "a").orElseThrow();

        assertTrue(a.boxMeets(world.find(DrawnWorld.WORLD, "touching").orElseThrow()));
        assertFalse(a.boxMeets(world.find(DrawnWorld.WORLD, "apart").orElseThrow()));
    }

    @Test
    void aFieldNeedsABaseBlock() {
        assertThrows(IllegalArgumentException.class, () -> new Field("north", DrawnWorld.WORLD, "field", List.of()));
    }
}
