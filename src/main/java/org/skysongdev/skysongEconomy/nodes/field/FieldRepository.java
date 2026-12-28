package org.skysongdev.skysongEconomy.nodes.field;

import java.util.List;

/** Where fields are saved, one per farm node. */
public interface FieldRepository {
    /** @return every saved field */
    List<Field> loadAll();

    /** Saves the field, replacing any earlier one of the same node. */
    void save(Field field);

    /** Deletes that node's field, if it has one. */
    void delete(String nodeId);
}
