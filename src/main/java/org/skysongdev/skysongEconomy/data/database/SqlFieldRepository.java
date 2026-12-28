package org.skysongdev.skysongEconomy.data.database;

import org.skysongdev.skysongEconomy.nodes.field.Field;
import org.skysongdev.skysongEconomy.nodes.field.FieldRepository;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Saves fields in the {@code node_fields} table, one row per farm node, with the base blocks as
 * their texts, one per line. It blocks on the database, so wrap it in {@link AsyncFieldRepository}
 * on the server. A row that can't be read is skipped with a warning, so one bad row doesn't stop
 * the rest loading.
 */
public final class SqlFieldRepository implements FieldRepository {
    private final ConnectionProvider connections;
    private final Logger logger;

    public SqlFieldRepository(ConnectionProvider connections, Logger logger) {
        this.connections = connections;
        this.logger = logger;
    }

    @Override
    public List<Field> loadAll() {
        List<Field> fields = new ArrayList<>();
        try (PreparedStatement statement = connections.getConnection().prepareStatement("SELECT * FROM node_fields");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                String nodeId = rows.getString("node_id");
                try {
                    fields.add(new Field(nodeId, rows.getString("world"), rows.getString("region"),
                            readBlocks(rows.getString("base_blocks"))));
                } catch (IllegalArgumentException e) {
                    logger.warning("Skipped the field of node " + nodeId + ", which can't be read: " + e.getMessage());
                }
            }
        } catch (SQLException e) {
            throw new StorageException("Failed to load node fields", e);
        }
        return fields;
    }

    @Override
    public void save(Field field) {
        try (PreparedStatement statement = connections.getConnection().prepareStatement(
                "INSERT INTO node_fields (node_id, world, region, base_blocks) VALUES (?, ?, ?, ?) "
                        + "ON DUPLICATE KEY UPDATE world = VALUES(world), region = VALUES(region), "
                        + "base_blocks = VALUES(base_blocks)")) {
            statement.setString(1, field.nodeId());
            statement.setString(2, field.world());
            statement.setString(3, field.region());
            statement.setString(4, writeBlocks(field.baseBlocks()));
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Failed to save the field of node " + field.nodeId(), e);
        }
    }

    @Override
    public void delete(String nodeId) {
        try (PreparedStatement statement = connections.getConnection().prepareStatement(
                "DELETE FROM node_fields WHERE node_id = ?")) {
            statement.setString(1, nodeId);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Failed to delete the field of node " + nodeId, e);
        }
    }

    /** @return the blocks as the column keeps them: one text per line */
    static String writeBlocks(List<BlockText> blocks) {
        return blocks.stream().map(BlockText::toString).collect(Collectors.joining("\n"));
    }

    /**
     * @return the blocks a column holds
     * @throws IllegalArgumentException when a line isn't a block text
     */
    static List<BlockText> readBlocks(String column) {
        return column.lines().filter(line -> !line.isBlank()).map(BlockText::parse).toList();
    }
}
