package org.skysongdev.skysongEconomy.nodes.field.animal;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldJournal;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldRenderer;
import org.skysongdev.skysongEconomy.nodes.field.render.PlantedField;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Keeps the animals of planted fields. Each animal of a field's journal has a <em>seat</em>: its
 * home cell and, while it is in the world, its body.
 * <ul>
 * <li>{@link #keep} starts keeping a field's animals and spawns those whose chunk is loaded.</li>
 * <li>{@link #checkBorders}, run every tick, puts back any animal that left the field's cells:
 *     to where it last stood inside, or to its home cell when it is far away.</li>
 * <li>{@link #sweep}, run about once a second, spawns animals whose chunk has loaded since and
 *     notices the ones that are gone.</li>
 * <li>{@link #respawnMissing}, run every few minutes, puts back animals that went missing while
 *     their chunk was loaded: killed by a command, removed by another plugin, refused at first.</li>
 * <li>{@link #release} takes a field's animals out of the world.</li>
 * </ul>
 * As a {@link FieldRenderer.Listener} it keeps a field's animals once the field has filled and
 * releases them as soon as it starts to empty.
 * <p>
 * Field animals are not saved with their chunk: they go when it unloads and are spawned again
 * when it loads, so a crash can never leave strays behind.
 * <p>
 * Run it on the server thread.
 */
public final class FieldHerds implements FieldRenderer.Listener {
    /** An animal found further than this from where it last stood inside goes to its home cell. */
    static final double FAR = 8;

    private final AnimalWorld world;
    private final Consumer<String> refused;
    private final Map<String, Herd> herds = new LinkedHashMap<>();

    /**
     * @param refused told a node's id when the server refuses to spawn that field's animals, once
     *                each time the field starts being kept
     */
    public FieldHerds(AnimalWorld world, Consumer<String> refused) {
        this.world = world;
        this.refused = refused;
    }

    /** One field's animals. */
    private static final class Herd {
        private final String nodeId;
        private final String world;
        private final FieldBorder border;
        private final List<Seat> seats = new ArrayList<>();
        private boolean refusalReported;

        Herd(PlantedField field) {
            this.nodeId = field.nodeId();
            this.world = field.journal().world();
            this.border = new FieldBorder(field.journal().range());
            field.journal().animals().forEach(animal -> seats.add(new Seat(animal)));
        }
    }

    /** One animal's place in a herd. */
    private static final class Seat {
        private final FieldJournal.Animal animal;
        private Optional<AnimalBody> body = Optional.empty();
        /** Whether it went missing while its chunk was loaded, and so waits for {@link #respawnMissing}. */
        private boolean missing;
        private double lastX;
        private double lastY;
        private double lastZ;

        Seat(FieldJournal.Animal animal) {
            this.animal = animal;
            toHome();
        }

        void toHome() {
            FieldCell home = animal.home();
            lastX = home.x() + 0.5;
            lastY = home.y() + 1;
            lastZ = home.z() + 0.5;
        }

        boolean isPresent() {
            return body.isPresent() && body.get().isAlive();
        }
    }

    /** A field finished filling: its animals arrive. */
    @Override
    public void populated(PlantedField field, FieldRenderer.Result result) {
        keep(field);
    }

    /** A field starts to empty: its animals leave first. */
    @Override
    public void clearing(PlantedField field) {
        release(field.nodeId());
    }

    /**
     * Starts keeping the field's animals, replacing a herd the node already had. Animals whose
     * chunk is loaded are spawned now; the others when {@link #sweep} finds their chunk loaded.
     */
    public void keep(PlantedField field) {
        release(field.nodeId());
        if (field.journal().animals().isEmpty()) {
            return;
        }
        Herd herd = new Herd(field);
        herds.put(herd.nodeId, herd);
        herd.seats.forEach(seat -> spawnIfLoaded(herd, seat));
    }

    /** Takes the animals of that node's field out of the world and forgets them. */
    public void release(String nodeId) {
        Herd herd = herds.remove(nodeId);
        if (herd != null) {
            herd.seats.forEach(seat -> seat.body.ifPresent(AnimalBody::remove));
        }
    }

    /** Takes every field's animals out of the world, for example before the server stops. */
    public void releaseAll() {
        List.copyOf(herds.keySet()).forEach(this::release);
    }

    /** @return whether that node's field has animals kept */
    public boolean keeps(String nodeId) {
        return herds.containsKey(nodeId);
    }

    /** @return how many animals of that node's field are in the world right now */
    public int present(String nodeId) {
        Herd herd = herds.get(nodeId);
        return herd == null ? 0 : (int) herd.seats.stream().filter(Seat::isPresent).count();
    }

    /** @return how many animals that node's field should have */
    public int size(String nodeId) {
        Herd herd = herds.get(nodeId);
        return herd == null ? 0 : herd.seats.size();
    }

    /**
     * Puts back every animal that is outside its field's cells, and remembers where the others
     * stand. Call it every tick, or every few by {@code animals.border-check-ticks}.
     */
    public void checkBorders() {
        for (Herd herd : herds.values()) {
            for (Seat seat : herd.seats) {
                if (!seat.isPresent()) {
                    continue;
                }
                AnimalBody body = seat.body.get();
                if (herd.border.holds(body.x(), body.y(), body.z())) {
                    seat.lastX = body.x();
                    seat.lastY = body.y();
                    seat.lastZ = body.z();
                    continue;
                }
                double away = Math.hypot(Math.hypot(body.x() - seat.lastX, body.z() - seat.lastZ), body.y() - seat.lastY);
                if (away > FAR) {
                    // Teleported or thrown: where it last stood is no longer a step back.
                    seat.toHome();
                }
                body.moveTo(seat.lastX, seat.lastY, seat.lastZ);
            }
        }
    }

    /**
     * Looks at every seat without an animal: one whose chunk is not loaded is simply away, one
     * whose chunk has loaded since is spawned, and one that vanished while its chunk was loaded is
     * marked missing. Call it about once a second.
     */
    public void sweep() {
        for (Herd herd : herds.values()) {
            for (Seat seat : herd.seats) {
                if (seat.isPresent()) {
                    continue;
                }
                boolean hadBody = seat.body.isPresent();
                seat.body = Optional.empty();
                FieldCell home = seat.animal.home();
                if (!world.isLoaded(herd.world, home.x(), home.z())) {
                    // It went with its chunk and comes back with it.
                    seat.missing = false;
                } else if (hadBody) {
                    seat.missing = true;
                } else if (!seat.missing) {
                    spawnIfLoaded(herd, seat);
                }
            }
        }
    }

    /**
     * Spawns again every animal that went missing while its chunk was loaded. Call it every
     * {@code animals.respawn-check-minutes}.
     *
     * @return how many were put back
     */
    public int respawnMissing() {
        int back = 0;
        for (Herd herd : herds.values()) {
            for (Seat seat : herd.seats) {
                if (seat.missing && !seat.isPresent()) {
                    seat.missing = false;
                    seat.body = Optional.empty();
                    spawnIfLoaded(herd, seat);
                    if (seat.isPresent()) {
                        back++;
                    }
                }
            }
        }
        return back;
    }

    /** Spawns the seat's animal on its home cell when the chunk is loaded; a refused spawn waits as missing. */
    private void spawnIfLoaded(Herd herd, Seat seat) {
        FieldCell home = seat.animal.home();
        if (!world.isLoaded(herd.world, home.x(), home.z())) {
            return;
        }
        seat.toHome();
        seat.body = world.spawn(herd.world, seat.lastX, seat.lastY, seat.lastZ, seat.animal, herd.nodeId);
        if (seat.body.isEmpty()) {
            seat.missing = true;
            if (!herd.refusalReported) {
                herd.refusalReported = true;
                refused.accept(herd.nodeId);
            }
        }
    }
}
