package org.skysongdev.skysongEconomy.data.database;

import org.skysongdev.skysongEconomy.nodes.field.Field;
import org.skysongdev.skysongEconomy.nodes.field.FieldRepository;

import java.util.List;

/**
 * Runs another repository's writes on a {@link BackgroundWriter}. Loading stays on the calling
 * thread because the plugin needs the data before it can start.
 */
public final class AsyncFieldRepository implements FieldRepository {
    private final FieldRepository delegate;
    private final BackgroundWriter writer;

    public AsyncFieldRepository(FieldRepository delegate, BackgroundWriter writer) {
        this.delegate = delegate;
        this.writer = writer;
    }

    @Override
    public List<Field> loadAll() {
        return delegate.loadAll();
    }

    @Override
    public void save(Field field) {
        writer.run("save the field of node " + field.nodeId(), () -> delegate.save(field));
    }

    @Override
    public void delete(String nodeId) {
        writer.run("delete the field of node " + nodeId, () -> delegate.delete(nodeId));
    }
}
