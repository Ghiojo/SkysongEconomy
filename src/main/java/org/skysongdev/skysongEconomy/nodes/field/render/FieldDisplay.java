package org.skysongdev.skysongEconomy.nodes.field.render;

import org.skysongdev.skysongEconomy.nodes.field.Field;
import org.skysongdev.skysongEconomy.nodes.field.FieldException;
import org.skysongdev.skysongEconomy.nodes.field.FieldGrid;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;
import org.skysongdev.skysongEconomy.nodes.field.FieldSettings;
import org.skysongdev.skysongEconomy.nodes.field.look.FieldLook;
import org.skysongdev.skysongEconomy.nodes.field.plan.FieldPlan;
import org.skysongdev.skysongEconomy.nodes.field.plan.FieldPlanner;

import java.util.Collection;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Keeps each field showing what is planted in its node. It has one rule, {@link #sync}: look at
 * what should be drawn and what is drawn, and make them agree. Planting, taking out, primers
 * given back, a field declared or taken away, a deleted node and a restart all end in that one
 * call, so none of them needs a rule of its own.
 * <p>
 * What should be drawn: the look of the planted resource, when the node has a field, something
 * is planted, the resource names a look and that look is loaded. A field that already shows the
 * planted resource is left as it is, also after its look file changed; {@link #redraw} draws it
 * anew.
 * <p>
 * Run it on the server thread.
 */
public final class FieldDisplay {
    private final FieldService fields;
    private final FieldRenderer renderer;
    private final Supplier<FieldSettings> settings;
    private final Sources sources;
    private final LongSupplier seeds;
    private final Consumer<String> log;

    /**
     * What the display asks the farm system and the look files.
     *
     * @param plantedResource the id of the farm resource planted in a node, by node id; empty when nothing is
     * @param lookOf          the id of the look a farm resource names, by resource id; empty when it names none
     * @param look            a loaded look, by its id; empty when there is no such look file
     */
    public record Sources(Function<String, Optional<String>> plantedResource,
                          Function<String, Optional<String>> lookOf,
                          Function<String, Optional<FieldLook>> look) {
    }

    /**
     * @param settings the settings in use, read each time so a reload applies to the next drawing
     * @param seeds    gives each drawing its random seed
     * @param log      gets a line when a field can't be drawn or was only partly drawn or cleared
     */
    public FieldDisplay(FieldService fields, FieldRenderer renderer, Supplier<FieldSettings> settings, Sources sources,
                        LongSupplier seeds, Consumer<String> log) {
        this.fields = fields;
        this.renderer = renderer;
        this.settings = settings;
        this.sources = sources;
        this.seeds = seeds;
        this.log = log;
    }

    /** What should be drawn in a field. */
    private record Wanted(Field field, String resourceId, FieldLook look) {
    }

    /**
     * Makes the node's field show what is planted there: clears a drawing that no longer belongs,
     * draws one that is missing, and leaves a right one alone.
     */
    public void sync(String nodeId) {
        Optional<Wanted> wanted = wanted(nodeId);
        Optional<PlantedField> drawn = renderer.find(nodeId);
        if (drawn.isPresent()
                && (wanted.isEmpty() || !wanted.get().resourceId().equals(drawn.get().resourceId()))) {
            clear(nodeId);
            drawn = Optional.empty();
        }
        if (wanted.isPresent() && drawn.isEmpty()) {
            draw(wanted.get());
        }
    }

    /** Clears the node's field and draws it anew, for example after its region or its look changed. */
    public void redraw(String nodeId) {
        clear(nodeId);
        sync(nodeId);
    }

    /**
     * Finishes what a restart interrupted, then syncs every field. Call it once at start, after
     * nodes, plantings, fields and planted fields are loaded.
     */
    public void start() {
        renderer.recover().forEach(nodeId -> log.accept("Finished the interrupted drawing of node " + nodeId + "'s field"));
        syncAll();
    }

    /**
     * Syncs every node that has a field or a drawing, for example after the look files were read
     * again: a planted field whose look only now exists is drawn, and fields already drawn stay.
     */
    public void syncAll() {
        Collection<String> nodeIds = new TreeSet<>();
        fields.all().forEach(field -> nodeIds.add(field.nodeId()));
        renderer.all().forEach(planted -> nodeIds.add(planted.nodeId()));
        nodeIds.forEach(this::sync);
    }

    private Optional<Wanted> wanted(String nodeId) {
        Optional<Field> field = fields.find(nodeId);
        Optional<String> resource = sources.plantedResource().apply(nodeId);
        if (field.isEmpty() || resource.isEmpty()) {
            return Optional.empty();
        }
        Optional<String> lookId = sources.lookOf().apply(resource.get());
        if (lookId.isEmpty()) {
            return Optional.empty();
        }
        Optional<FieldLook> look = sources.look().apply(lookId.get());
        if (look.isEmpty()) {
            log.accept("The field of node " + nodeId + " shows nothing: the farm resource " + resource.get()
                    + " names the look '" + lookId.get() + "', which is not in nodes/fields/looks");
            return Optional.empty();
        }
        return Optional.of(new Wanted(field.get(), resource.get(), look.get()));
    }

    private void draw(Wanted wanted) {
        Field field = wanted.field();
        FieldSettings now = settings.get();
        FieldRenderer.Result result;
        try {
            FieldGrid grid = fields.scan(field);
            long seed = seeds.getAsLong();
            FieldPlan plan = new FieldPlanner(now.maxHeight(), now.maxAnimals())
                    .plan(grid, wanted.look(), fields.survey(field), seed);
            result = renderer.populate(field.nodeId(), wanted.resourceId(), wanted.look().id(), seed, field.world(), plan);
        } catch (FieldException unusable) {
            log.accept("The field of node " + field.nodeId() + " can't be drawn (" + unusable.messageKey() + " "
                    + unusable.placeholders() + ")");
            return;
        } catch (RuntimeException failed) {
            // Planting itself went through, so the failure stops here. If the journal could not be
            // saved, nothing was placed; if placing failed part-way, the next start finishes it.
            log.accept("The field of node " + field.nodeId() + " was not drawn, or not completely: " + failed);
            return;
        }
        if (result.skipped() > 0 || result.leftAlone() > 0) {
            log.accept("The field of node " + field.nodeId() + " was drawn without " + result.skipped()
                    + " piece(s) and " + result.leftAlone() + " block(s) whose space was taken");
        }
    }

    private void clear(String nodeId) {
        FieldRenderer.Result result = renderer.clear(nodeId);
        if (result.leftAlone() > 0) {
            log.accept("Clearing the field of node " + nodeId + " left " + result.leftAlone()
                    + " block(s) as they are: someone changed them after they were placed");
        }
    }
}
