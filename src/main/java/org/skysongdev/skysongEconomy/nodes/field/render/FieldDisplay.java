package org.skysongdev.skysongEconomy.nodes.field.render;

import org.skysongdev.skysongEconomy.business.BlockPosition;
import org.skysongdev.skysongEconomy.nodes.field.Field;
import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.FieldException;
import org.skysongdev.skysongEconomy.nodes.field.FieldGrid;
import org.skysongdev.skysongEconomy.nodes.field.FieldService;
import org.skysongdev.skysongEconomy.nodes.field.FieldSettings;
import org.skysongdev.skysongEconomy.nodes.field.look.FieldLook;
import org.skysongdev.skysongEconomy.nodes.field.plan.FieldPlan;
import org.skysongdev.skysongEconomy.nodes.field.plan.FieldPlanner;

import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.BiFunction;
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
 * anew. The one thing that changes a drawing by itself is the season: see {@link #seasonChanged}.
 * <p>
 * Fields fill and empty at the pace of {@code nodes/fields/settings.yml}'s {@code animation}, as a
 * ripple from the node's block or a sweep. When something new must be drawn while the old drawing
 * is still emptying, the emptying is finished at once first.
 * <p>
 * Run it on the server thread.
 */
public final class FieldDisplay implements FieldRenderer.Listener {
    private final FieldService fields;
    private final FieldRenderer renderer;
    private final Supplier<FieldSettings> settings;
    private final Sources sources;
    private final LongSupplier seeds;
    private final Consumer<String> log;
    /** The nodes whose fields must change with the season once they can: nobody was near, or they were still filling. */
    private final Set<String> waiting = new TreeSet<>();

    /**
     * What the display asks the farm system and the look files.
     *
     * @param plantedResource the id of the farm resource planted in a node, by node id; empty when nothing is
     * @param lookOf          the id of the look a farm resource names, by resource id; empty when it names none
     * @param look            a loaded look, by its id; empty when there is no such look file
     * @param nodeBlock       where a node's block is, by node id, which a ripple starts from; empty
     *                        when the node has no block
     * @param season          the look a node's field shows today, by node id and the look its
     *                        resource names: that look, or one of its seasonal looks
     * @param near            whether a drawn field is in loaded chunks, so players may be looking at it
     */
    public record Sources(Function<String, Optional<String>> plantedResource,
                          Function<String, Optional<String>> lookOf,
                          Function<String, Optional<FieldLook>> look,
                          Function<String, Optional<BlockPosition>> nodeBlock,
                          BiFunction<String, FieldLook, FieldLook> season,
                          Predicate<PlantedField> near) {
        /** Sources without seasons: a look is the same all year. */
        public Sources(Function<String, Optional<String>> plantedResource, Function<String, Optional<String>> lookOf,
                       Function<String, Optional<FieldLook>> look, Function<String, Optional<BlockPosition>> nodeBlock) {
            this(plantedResource, lookOf, look, nodeBlock, (nodeId, named) -> named, drawn -> true);
        }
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
        renderer.addListener(this);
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
        boolean belongs = drawn.isPresent() && drawn.get().state() != PlantedField.State.CLEARING
                && wanted.isPresent() && wanted.get().resourceId().equals(drawn.get().resourceId());
        if (belongs) {
            return;
        }
        if (drawn.isPresent()) {
            if (wanted.isPresent()) {
                // Something new goes in: the old drawing can't take its time leaving.
                renderer.clear(nodeId);
            } else if (drawn.get().state() != PlantedField.State.CLEARING) {
                renderer.clear(nodeId, pace(drawn.get().journal().world(), nodeId));
            }
        }
        wanted.ifPresent(this::draw);
    }

    /** Clears the node's field at once and draws it anew, for example after its region or its look changed. */
    public void redraw(String nodeId) {
        renderer.clear(nodeId);
        sync(nodeId);
    }

    /**
     * Draws a farm resource's look in a node's field although nothing is planted there, so staff
     * can tune a look. The preview replaces an earlier one. It is an ordinary drawing: the next
     * {@link #sync} of the node takes it away, which planting, a reload and a restart all cause.
     *
     * @return what was drawn; empty when it could not be drawn, with the reason in the log
     * @throws FieldException when the node has no field, something is planted in it, or the
     *                        resource names no look that is loaded
     */
    public Optional<PlantedField> preview(String nodeId, String resourceId) {
        Field field = fields.find(nodeId)
                .orElseThrow(() -> new FieldException("node.field.none", Map.of("id", nodeId)));
        if (sources.plantedResource().apply(nodeId).isPresent()) {
            throw new FieldException("node.field.preview-planted", Map.of("id", nodeId));
        }
        FieldLook look = sources.lookOf().apply(resourceId).flatMap(sources.look())
                .map(named -> sources.season().apply(nodeId, named))
                .orElseThrow(() -> new FieldException("node.field.preview-no-look", Map.of("resource", resourceId)));
        renderer.clear(nodeId);
        draw(new Wanted(field, resourceId, look));
        return renderer.find(nodeId);
    }

    /** Takes a node's preview away. Does nothing to a field that shows what is planted. */
    public void clearPreview(String nodeId) {
        if (sources.plantedResource().apply(nodeId).isEmpty()) {
            renderer.clear(nodeId);
        }
    }

    /**
     * Draws every drawn field anew from the files as they are now, and draws planted fields that
     * show nothing. Previews go.
     *
     * @return how many fields show something afterwards
     */
    public int refreshAll() {
        Collection<String> nodeIds = new TreeSet<>();
        fields.all().forEach(field -> nodeIds.add(field.nodeId()));
        renderer.all().forEach(planted -> nodeIds.add(planted.nodeId()));
        nodeIds.forEach(this::redraw);
        return renderer.all().size();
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

    /**
     * Checks every drawn field against today's season, for a new IC day, a calendar reload or
     * look files read again. A field whose look for today is another than the one drawn is drawn
     * anew with the same seed, so a seasonal look with the same shapes puts every piece where it
     * was. A field nobody is near waits for {@link #redrawWaiting} instead, so a new season does
     * not load the whole map.
     */
    public void seasonChanged() {
        renderer.all().forEach(drawn -> followSeason(drawn.nodeId()));
    }

    /** Draws the waiting fields that someone is near now. Call it every few seconds. */
    public void redrawWaiting() {
        List.copyOf(waiting).forEach(this::followSeason);
    }

    /** @return how many fields wait for someone to come near before they change with the season */
    public int waiting() {
        return waiting.size();
    }

    private void followSeason(String nodeId) {
        waiting.remove(nodeId);
        Optional<PlantedField> drawn = renderer.find(nodeId);
        if (drawn.isEmpty() || drawn.get().state() == PlantedField.State.CLEARING) {
            return;
        }
        Optional<Wanted> wanted = wanted(nodeId);
        if (wanted.isEmpty() || !wanted.get().resourceId().equals(drawn.get().resourceId())
                || wanted.get().look().id().equals(drawn.get().lookId())) {
            return;
        }
        if (drawn.get().state() != PlantedField.State.PLANTED || !sources.near().test(drawn.get())) {
            waiting.add(nodeId);
            return;
        }
        renderer.clear(nodeId);
        FieldSettings.Animation animation = settings.get().animation();
        draw(wanted.get(), drawn.get().seed(), new Pace(animation.seasonChange(), animation.piecesPerTick(),
                pace(drawn.get().journal().world(), nodeId).origin()));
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
        return Optional.of(new Wanted(field.get(), resource.get(), sources.season().apply(nodeId, look.get())));
    }

    private void draw(Wanted wanted) {
        draw(wanted, seeds.getAsLong(), pace(wanted.field().world(), wanted.field().nodeId()));
    }

    private void draw(Wanted wanted, long seed, Pace pace) {
        Field field = wanted.field();
        FieldSettings now = settings.get();
        FieldRenderer.Result result;
        try {
            FieldGrid grid = fields.scan(field);
            FieldPlan plan = new FieldPlanner(now.maxHeight(), now.maxAnimals())
                    .plan(grid, wanted.look(), fields.survey(field), seed);
            result = renderer.populate(field.nodeId(), wanted.resourceId(), wanted.look().id(), seed, field.world(),
                    plan, pace);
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
        if (result.skipped() > 0) {
            log.accept("The field of node " + field.nodeId() + " is drawn without " + result.skipped()
                    + " piece(s) whose space was taken");
        }
    }

    /** @return the pace of the settings in use, with a ripple starting at the node's block when it is in that world */
    private Pace pace(String world, String nodeId) {
        FieldSettings.Animation animation = settings.get().animation();
        Optional<FieldCell> origin = sources.nodeBlock().apply(nodeId)
                .filter(block -> block.world().equals(world))
                .map(block -> new FieldCell(block.x(), block.y(), block.z()));
        return new Pace(animation.style(), animation.piecesPerTick(), origin);
    }

    @Override
    public void populated(PlantedField field, FieldRenderer.Result result) {
        if (result.leftAlone() > 0) {
            log.accept("The field of node " + field.nodeId() + " was drawn without " + result.leftAlone()
                    + " block(s) whose space was taken while it filled");
        }
    }

    @Override
    public void cleared(PlantedField field, FieldRenderer.Result result) {
        if (result.leftAlone() > 0) {
            log.accept("Clearing the field of node " + field.nodeId() + " left " + result.leftAlone()
                    + " block(s) as they are: someone changed them after they were placed");
        }
    }
}
