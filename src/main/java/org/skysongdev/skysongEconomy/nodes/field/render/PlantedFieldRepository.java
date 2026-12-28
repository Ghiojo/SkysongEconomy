package org.skysongdev.skysongEconomy.nodes.field.render;

import java.util.List;

/** Where planted fields and their journals are saved, one per farm node. */
public interface PlantedFieldRepository {
    /** @return every saved planted field */
    List<PlantedField> loadAll();

    /** Saves the planted field with its journal, replacing any earlier one of the same node. */
    void save(PlantedField planted);

    /** Saves only the new state of that node's planted field; the journal never changes. */
    void saveState(String nodeId, PlantedField.State state);

    /** Deletes that node's planted field, if it has one. */
    void delete(String nodeId);
}
