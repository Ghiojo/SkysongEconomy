package org.skysongdev.skysongEconomy.nodes.field.animal;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldJournal;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldRenderer;
import org.skysongdev.skysongEconomy.nodes.field.render.PlantedField;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A pasture of 6 by 1 cells at y 64, x 0 to 5, with a sheep at home on x 1 and a still cow on x 4. */
class FieldHerdsTest {
    private static final FieldJournal.Animal SHEEP = new FieldJournal.Animal(new FieldCell(1, 64, 0), "sheep", false, false, false);
    private static final FieldJournal.Animal COW = new FieldJournal.Animal(new FieldCell(4, 64, 0), "cow", true, true, true);

    private final FakeWorld world = new FakeWorld();
    private final List<String> refusals = new ArrayList<>();
    private final FieldHerds herds = new FieldHerds(world, refusals::add);

    private static PlantedField pasture(String nodeId, FieldJournal.Animal... animals) {
        List<FieldCell> range = new ArrayList<>();
        for (int x = 0; x <= 5; x++) {
            range.add(new FieldCell(x, 64, 0));
        }
        return new PlantedField(nodeId, "sheep", "pasture", 1L, PlantedField.State.PLANTED,
                new FieldJournal("world", List.of(), List.of(animals), range));
    }

    /** A server that remembers what was spawned; chunks are loaded and spawns allowed unless a test says otherwise. */
    private static final class FakeWorld implements AnimalWorld {
        final List<FakeBody> bodies = new ArrayList<>();
        boolean loaded = true;
        boolean refusing;

        @Override
        public Optional<AnimalBody> spawn(String worldName, double x, double y, double z, FieldJournal.Animal animal,
                                          String nodeId) {
            if (refusing) {
                return Optional.empty();
            }
            FakeBody body = new FakeBody(animal.entity(), nodeId, x, y, z);
            bodies.add(body);
            return Optional.of(body);
        }

        @Override
        public boolean isLoaded(String worldName, int blockX, int blockZ) {
            return loaded;
        }

        List<FakeBody> alive() {
            return bodies.stream().filter(FakeBody::isAlive).toList();
        }

        /** The chunk unloads: the animals in it are gone, unsaved. */
        void unload() {
            loaded = false;
            bodies.forEach(body -> body.alive = false);
        }
    }

    private static final class FakeBody implements AnimalBody {
        final String entity;
        final String nodeId;
        double x;
        double y;
        double z;
        boolean alive = true;
        int putBack;

        FakeBody(String entity, String nodeId, double x, double y, double z) {
            this.entity = entity;
            this.nodeId = nodeId;
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public boolean isAlive() {
            return alive;
        }

        @Override
        public double x() {
            return x;
        }

        @Override
        public double y() {
            return y;
        }

        @Override
        public double z() {
            return z;
        }

        @Override
        public void moveTo(double toX, double toY, double toZ) {
            x = toX;
            y = toY;
            z = toZ;
            putBack++;
        }

        @Override
        public void remove() {
            alive = false;
        }

        void walkTo(double toX, double toZ) {
            x = toX;
            z = toZ;
        }
    }

    @Test
    void keepingAFieldSpawnsItsAnimalsOnTheirHomeCells() {
        herds.keep(pasture("north", SHEEP, COW));

        assertEquals(2, herds.present("north"));
        assertEquals(2, herds.size("north"));
        FakeBody sheep = world.bodies.get(0);
        assertEquals("sheep", sheep.entity);
        assertEquals("north", sheep.nodeId);
        assertEquals(List.of(1.5, 65.0, 0.5), List.of(sheep.x, sheep.y, sheep.z));
        assertEquals(4.5, world.bodies.get(1).x);
    }

    @Test
    void aFieldWithoutAnimalsKeepsNothing() {
        herds.keep(pasture("north"));

        assertFalse(herds.keeps("north"));
        assertTrue(world.bodies.isEmpty());
    }

    @Test
    void anAnimalInsideTheFieldWalksFreely() {
        herds.keep(pasture("north", SHEEP));
        FakeBody sheep = world.bodies.get(0);

        sheep.walkTo(3.2, 0.7);
        herds.checkBorders();
        sheep.walkTo(5.9, 0.1);
        herds.checkBorders();

        assertEquals(0, sheep.putBack);
        assertEquals(5.9, sheep.x);
    }

    @Test
    void anAnimalThatStepsOffTheCellsIsPutBackWhereItLastStoodInside() {
        herds.keep(pasture("north", SHEEP));
        FakeBody sheep = world.bodies.get(0);
        sheep.walkTo(5.8, 0.5);
        herds.checkBorders();

        // Through the open gate at the east end.
        sheep.walkTo(6.3, 0.5);
        herds.checkBorders();

        assertEquals(1, sheep.putBack);
        assertEquals(List.of(5.8, 65.0, 0.5), List.of(sheep.x, sheep.y, sheep.z));

        // And again, however often it tries, to the side as well.
        sheep.walkTo(5.8, 1.2);
        herds.checkBorders();
        assertEquals(2, sheep.putBack);
        assertEquals(0.5, sheep.z);
    }

    @Test
    void anAnimalFoundFarAwayGoesToItsHomeCell() {
        herds.keep(pasture("north", SHEEP));
        FakeBody sheep = world.bodies.get(0);
        sheep.walkTo(5.5, 0.5);
        herds.checkBorders();

        // Another plugin teleported it.
        sheep.walkTo(200, -40);
        herds.checkBorders();

        assertEquals(List.of(1.5, 65.0, 0.5), List.of(sheep.x, sheep.y, sheep.z));
    }

    @Test
    void anAnimalLiftedOutByHeightIsPutBackToo() {
        herds.keep(pasture("north", SHEEP));
        FakeBody sheep = world.bodies.get(0);

        sheep.y = 70;
        herds.checkBorders();

        assertEquals(65.0, sheep.y);
    }

    @Test
    void aStillAnimalPushedOutIsPutBackLikeAnyOther() {
        herds.keep(pasture("north", COW));
        FakeBody cow = world.bodies.get(0);

        cow.walkTo(4.5, -0.4);
        herds.checkBorders();

        assertEquals(List.of(4.5, 0.5), List.of(cow.x, cow.z));
    }

    @Test
    void releasingAFieldTakesItsAnimalsOutOfTheWorld() {
        herds.keep(pasture("north", SHEEP, COW));
        herds.keep(pasture("south", SHEEP));

        herds.release("north");

        assertFalse(herds.keeps("north"));
        assertEquals(List.of("south"), world.alive().stream().map(body -> body.nodeId).toList());

        herds.releaseAll();
        assertTrue(world.alive().isEmpty());
    }

    @Test
    void keepingAgainReplacesTheHerdWithoutDoublingIt() {
        herds.keep(pasture("north", SHEEP));

        herds.keep(pasture("north", SHEEP, COW));

        assertEquals(2, world.alive().size());
    }

    @Test
    void animalsWaitForTheirChunkAndArriveWhenItLoads() {
        world.loaded = false;
        herds.keep(pasture("north", SHEEP, COW));
        herds.sweep();
        assertEquals(0, herds.present("north"));
        assertTrue(world.bodies.isEmpty());

        world.loaded = true;
        herds.sweep();

        assertEquals(2, herds.present("north"));
    }

    @Test
    void animalsGoWithTheirChunkAndComeBackWithItWithoutDoubling() {
        herds.keep(pasture("north", SHEEP, COW));

        world.unload();
        herds.sweep();
        assertEquals(0, herds.present("north"));

        world.loaded = true;
        herds.sweep();
        herds.sweep();

        assertEquals(2, world.alive().size());
        assertEquals(0, herds.respawnMissing());
    }

    @Test
    void anAnimalKilledWhileLoadedComesBackAtTheNextRespawnCheckNotBefore() {
        herds.keep(pasture("north", SHEEP, COW));
        world.bodies.get(0).alive = false;

        herds.sweep();
        herds.sweep();
        assertEquals(1, herds.present("north"));

        assertEquals(1, herds.respawnMissing());
        assertEquals(2, herds.present("north"));
        assertEquals(0, herds.respawnMissing());
    }

    @Test
    void aRefusedSpawnIsReportedOnceAndTriedAgainAtEachRespawnCheck() {
        world.refusing = true;
        herds.keep(pasture("north", SHEEP, COW));
        herds.sweep();
        assertEquals(0, herds.respawnMissing());

        assertEquals(List.of("north"), refusals);
        assertEquals(0, herds.present("north"));

        // Staff allowed mob-spawning in the region.
        world.refusing = false;
        assertEquals(2, herds.respawnMissing());
        assertEquals(List.of("north"), refusals);
    }

    @Test
    void asARendererListenerItKeepsWhenFilledAndReleasesWhenEmptyingStarts() {
        PlantedField field = pasture("north", SHEEP);

        herds.populated(field, FieldRenderer.Result.NOTHING);
        assertEquals(1, herds.present("north"));

        herds.clearing(field);
        assertFalse(herds.keeps("north"));
        assertTrue(world.alive().isEmpty());
    }
}
