package org.skysongdev.skysongEconomy.nodes.field.render;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A field with a bench and a bucket, furnished in a world that remembers what stands where. */
class FieldFurnishingTest {
    private static final FieldJournal.Furniture BENCH = new FieldJournal.Furniture(1.5, 65, 0.5, 90, "default:bench", "");
    private static final FieldJournal.Furniture BUCKET = new FieldJournal.Furniture(3.5, 65, 0.5, 0, "default:bucket", "ground");

    private final StandingFurniture world = new StandingFurniture();
    private final List<String> missing = new ArrayList<>();
    private final FieldFurnishing furnishing = new FieldFurnishing(world,
            (field, count) -> missing.add(field.nodeId() + " " + count));

    private static PlantedField field(FieldJournal.Furniture... furniture) {
        return new PlantedField("north", "wheat", "wheat_field", 1L, PlantedField.State.PLANTED,
                new FieldJournal("world", List.of(), List.of(), List.of(), List.of(furniture)));
    }

    /** Furniture by where it stands; a plugin that doesn't have an id refuses it. */
    private static final class StandingFurniture implements FurnitureWorld {
        final List<String> standing = new ArrayList<>();
        final List<String> unknown = new ArrayList<>();

        @Override
        public boolean place(String world, FieldJournal.Furniture item, String nodeId) {
            if (unknown.contains(item.id())) {
                return false;
            }
            String line = item.id() + " at " + item.x() + " of " + nodeId;
            if (!standing.contains(line)) {
                standing.add(line);
            }
            return true;
        }

        @Override
        public boolean remove(String world, FieldJournal.Furniture item) {
            return standing.removeIf(line -> line.startsWith(item.id() + " at " + item.x() + " "));
        }
    }

    @Test
    void aFieldThatHasFilledGetsItsFurniture() {
        furnishing.populated(field(BENCH, BUCKET), FieldRenderer.Result.NOTHING);

        assertEquals(List.of("default:bench at 1.5 of north", "default:bucket at 3.5 of north"), world.standing);
        assertTrue(missing.isEmpty());
    }

    @Test
    void furnishingTwiceStandsEachFurnitureOnce() {
        furnishing.populated(field(BENCH), FieldRenderer.Result.NOTHING);
        furnishing.populated(field(BENCH), FieldRenderer.Result.NOTHING);

        assertEquals(1, world.standing.size());
    }

    @Test
    void aFieldThatStartsToEmptyLosesItsFurnitureAndOnlyItsOwn() {
        furnishing.populated(field(BENCH, BUCKET), FieldRenderer.Result.NOTHING);
        world.standing.add("default:bench at 9.5 of south");

        furnishing.clearing(field(BENCH, BUCKET));
        furnishing.clearing(field(BENCH, BUCKET));

        assertEquals(List.of("default:bench at 9.5 of south"), world.standing);
    }

    @Test
    void furnitureThePluginDoesNotHaveIsCountedAndTheRestStillPlaced() {
        world.unknown.add("default:bucket");

        furnishing.populated(field(BENCH, BUCKET), FieldRenderer.Result.NOTHING);

        assertEquals(List.of("default:bench at 1.5 of north"), world.standing);
        assertEquals(List.of("north 1"), missing);
    }

    @Test
    void withoutAFurniturePluginNothingIsPlacedAndItIsSaid() {
        new FieldFurnishing(FurnitureWorld.NONE, (field, count) -> missing.add(field.nodeId() + " " + count))
                .populated(field(BENCH, BUCKET), FieldRenderer.Result.NOTHING);

        assertEquals(List.of("north 2"), missing);
    }
}
