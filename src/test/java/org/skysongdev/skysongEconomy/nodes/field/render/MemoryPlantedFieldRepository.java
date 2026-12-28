package org.skysongdev.skysongEconomy.nodes.field.render;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A {@link PlantedFieldRepository} that keeps planted fields in memory, for tests. Like the
 * database, it keeps what was saved through a "restart": a second renderer on the same repository
 * loads it again.
 */
public final class MemoryPlantedFieldRepository implements PlantedFieldRepository {
    private final Map<String, PlantedField> saved = new LinkedHashMap<>();
    private final List<String> writes = new ArrayList<>();
    private boolean failing;

    @Override
    public List<PlantedField> loadAll() {
        return new ArrayList<>(saved.values());
    }

    @Override
    public void save(PlantedField planted) {
        if (failing) {
            throw new IllegalStateException("the database is down");
        }
        saved.put(planted.nodeId(), planted);
        writes.add("save " + planted.nodeId() + " " + planted.state());
    }

    @Override
    public void saveState(String nodeId, PlantedField.State state) {
        saved.computeIfPresent(nodeId, (id, planted) -> planted.in(state));
        writes.add("state " + nodeId + " " + state);
    }

    @Override
    public void delete(String nodeId) {
        saved.remove(nodeId);
        writes.add("delete " + nodeId);
    }

    /** Makes every later {@link #save} fail. */
    public void fail() {
        failing = true;
    }

    /** @return what is saved now, by node id */
    public Map<String, PlantedField> saved() {
        return saved;
    }

    /** @return every write so far, in order: {@code save north POPULATING}, {@code state north PLANTED}, {@code delete north} */
    public List<String> writes() {
        return writes;
    }
}
