package org.skysongdev.skysongEconomy.data.database;

import org.skysongdev.skysongEconomy.nodes.field.render.FieldJournal;
import org.skysongdev.skysongEconomy.nodes.field.render.PlantedField;
import org.skysongdev.skysongEconomy.nodes.field.render.PlantedFieldRepository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * Saves planted fields in the {@code node_field_plantings} table, one row per farm node, with the
 * journal as one compressed value (see {@link FieldJournal#toBytes()}). It blocks on the database,
 * so wrap it in {@link AsyncPlantedFieldRepository} on the server. A row that can't be read is
 * skipped with a severe log line and left in the table, so its journal is not lost.
 */
public final class SqlPlantedFieldRepository implements PlantedFieldRepository {
    private final ConnectionProvider connections;
    private final Logger logger;

    public SqlPlantedFieldRepository(ConnectionProvider connections, Logger logger) {
        this.connections = connections;
        this.logger = logger;
    }

    @Override
    public List<PlantedField> loadAll() {
        List<PlantedField> planted = new ArrayList<>();
        try (PreparedStatement statement = connections.getConnection()
                .prepareStatement("SELECT * FROM node_field_plantings");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                String nodeId = rows.getString("node_id");
                try {
                    planted.add(new PlantedField(nodeId, rows.getString("resource_id"), rows.getString("look_id"),
                            rows.getLong("seed"), PlantedField.State.valueOf(rows.getString("state")),
                            FieldJournal.fromBytes(rows.getBytes("journal"))));
                } catch (IllegalArgumentException e) {
                    logger.severe("The planted field of node " + nodeId + " can't be read, so its blocks stay as they are: "
                            + e.getMessage());
                }
            }
        } catch (SQLException e) {
            throw new StorageException("Failed to load planted fields", e);
        }
        return planted;
    }

    @Override
    public void save(PlantedField planted) {
        try (PreparedStatement statement = connections.getConnection().prepareStatement(
                "INSERT INTO node_field_plantings (node_id, resource_id, look_id, seed, state, journal) "
                        + "VALUES (?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE "
                        + "resource_id = VALUES(resource_id), look_id = VALUES(look_id), seed = VALUES(seed), "
                        + "state = VALUES(state), journal = VALUES(journal)")) {
            statement.setString(1, planted.nodeId());
            statement.setString(2, planted.resourceId());
            statement.setString(3, planted.lookId());
            statement.setLong(4, planted.seed());
            statement.setString(5, planted.state().name());
            statement.setBytes(6, planted.journal().toBytes());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Failed to save the planted field of node " + planted.nodeId(), e);
        }
    }

    @Override
    public void saveState(String nodeId, PlantedField.State state) {
        try (PreparedStatement statement = connections.getConnection().prepareStatement(
                "UPDATE node_field_plantings SET state = ? WHERE node_id = ?")) {
            statement.setString(1, state.name());
            statement.setString(2, nodeId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Failed to save the state of the planted field of node " + nodeId, e);
        }
    }

    @Override
    public void delete(String nodeId) {
        try (PreparedStatement statement = connections.getConnection().prepareStatement(
                "DELETE FROM node_field_plantings WHERE node_id = ?")) {
            statement.setString(1, nodeId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Failed to delete the planted field of node " + nodeId, e);
        }
    }
}
