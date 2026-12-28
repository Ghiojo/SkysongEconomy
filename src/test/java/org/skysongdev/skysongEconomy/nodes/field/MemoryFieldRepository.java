package org.skysongdev.skysongEconomy.nodes.field;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A {@link FieldRepository} that keeps fields in memory, for tests. */
public final class MemoryFieldRepository implements FieldRepository {
    private final Map<String, Field> saved = new LinkedHashMap<>();

    @Override
    public List<Field> loadAll() {
        return new ArrayList<>(saved.values());
    }

    @Override
    public void save(Field field) {
        saved.put(field.nodeId(), field);
    }

    @Override
    public void delete(String nodeId) {
        saved.remove(nodeId);
    }

    /** @return what is saved now, by node id */
    public Map<String, Field> saved() {
        return saved;
    }
}
