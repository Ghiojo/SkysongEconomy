package org.skysongdev.skysongEconomy.nodes.field.look;

import org.skysongdev.skysongEconomy.config.FileEntry;
import org.skysongdev.skysongEconomy.nodes.modifiers.CalendarWindow;

import java.util.List;
import java.util.stream.Stream;
import java.util.Objects;

/**
 * What a field shows while a primer is planted, from {@code nodes/fields/looks/<id>.yml}. A farm
 * resource names its look; several resources may share one.
 *
 * @param id       the file name
 * @param ground   the blocks the floor turns into, picked by weight; none to keep the base blocks
 * @param features the counted pieces, in the order they are placed
 * @param fill     the pieces packed over the rest of the floor
 * @param animals  the animals
 * @param seasonal other looks to show at given times of the IC year, the first that is on wins;
 *                 none to always show this one
 */
public record FieldLook(String id, List<GroundBlock> ground, List<Feature> features, Fill fill,
                        List<AnimalSpec> animals, List<Seasonal> seasonal) implements FileEntry {
    /**
     * Another look to show instead of this one at a time of the IC year. It is a whole look of
     * its own, with its own ground, pieces and animals.
     *
     * @param when   when it is shown
     * @param lookId the other look's id, its file name
     */
    public record Seasonal(CalendarWindow when, String lookId) {
        public Seasonal {
            Objects.requireNonNull(when, "when");
            Objects.requireNonNull(lookId, "lookId");
        }
    }

    /** A look that is the same all year. */
    public FieldLook(String id, List<GroundBlock> ground, List<Feature> features, Fill fill, List<AnimalSpec> animals) {
        this(id, ground, features, fill, animals, List.of());
    }

    public FieldLook {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(fill, "fill");
        ground = List.copyOf(ground);
        features = List.copyOf(features);
        animals = List.copyOf(animals);
        seasonal = List.copyOf(seasonal);
    }

    /** @return whether the look changes nothing at all */
    public boolean isEmpty() {
        return ground.isEmpty() && features.isEmpty() && fill.variants().isEmpty() && animals.isEmpty();
    }

    /**
     * @param shapeId a shape's id; for a schematic, its file name
     * @return whether a feature or a fill piece of this look places that shape
     */
    public boolean places(String shapeId) {
        return Stream.concat(features.stream().map(Feature::piece), fill.variants().stream().map(Fill.Variant::piece))
                .flatMap(piece -> piece.shapes().stream())
                .anyMatch(shape -> shape.id().equals(shapeId));
    }
}
