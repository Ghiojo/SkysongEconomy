package org.skysongdev.skysongEconomy.data.database;

import org.skysongdev.skysongEconomy.nodes.field.render.PlantedField;
import org.skysongdev.skysongEconomy.nodes.field.render.PlantedFieldRepository;

import java.util.List;
import java.util.concurrent.CompletionException;

/**
 * Runs another repository's writes on a {@link BackgroundWriter}, with one exception: saving a
 * planted field with its journal <em>waits</em> until the row is written. The journal must be in
 * the database before the first block changes, or a crash right after could leave blocks nobody
 * can take out again. It still goes through the writer, behind the writes already queued, so an
 * earlier delete of the same node can't overtake it. One row is written per planting, so the wait
 * is a few milliseconds.
 * <p>
 * State changes and deletes don't wait: losing one only means the next start finishes a step
 * that was already finished, which changes nothing.
 */
public final class AsyncPlantedFieldRepository implements PlantedFieldRepository {
    private final PlantedFieldRepository delegate;
    private final BackgroundWriter writer;

    public AsyncPlantedFieldRepository(PlantedFieldRepository delegate, BackgroundWriter writer) {
        this.delegate = delegate;
        this.writer = writer;
    }

    @Override
    public List<PlantedField> loadAll() {
        return delegate.loadAll();
    }

    /** @throws StorageException when the row could not be written; nothing may be placed then */
    @Override
    public void save(PlantedField planted) {
        try {
            writer.read(() -> {
                delegate.save(planted);
                return planted;
            }).join();
        } catch (CompletionException e) {
            throw new StorageException("Failed to save the planted field of node " + planted.nodeId(), e.getCause());
        }
    }

    @Override
    public void saveState(String nodeId, PlantedField.State state) {
        writer.run("save the state of the planted field of node " + nodeId, () -> delegate.saveState(nodeId, state));
    }

    @Override
    public void delete(String nodeId) {
        writer.run("delete the planted field of node " + nodeId, () -> delegate.delete(nodeId));
    }
}
