package org.skysongdev.skysongEconomy.data.database;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldJournal;
import org.skysongdev.skysongEconomy.nodes.field.render.MemoryPlantedFieldRepository;
import org.skysongdev.skysongEconomy.nodes.field.render.PlantedField;

import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AsyncPlantedFieldRepositoryTest {
    private static PlantedField planted(String nodeId) {
        return new PlantedField(nodeId, "wheat", "wheat_field", 1L, PlantedField.State.POPULATING,
                new FieldJournal("world", List.of()));
    }

    @Test
    void savingTheJournalWaitsUntilItIsWritten() {
        MemoryPlantedFieldRepository database = new MemoryPlantedFieldRepository();
        BackgroundWriter writer = new BackgroundWriter(Logger.getAnonymousLogger());
        AsyncPlantedFieldRepository repository = new AsyncPlantedFieldRepository(database, writer);

        repository.save(planted("north"));

        // No close, no wait: the row is there when save returns.
        assertTrue(database.saved().containsKey("north"));
        writer.close();
    }

    @Test
    void theJournalIsWrittenBehindTheWritesQueuedBeforeIt() {
        MemoryPlantedFieldRepository database = new MemoryPlantedFieldRepository();
        BackgroundWriter writer = new BackgroundWriter(Logger.getAnonymousLogger());
        AsyncPlantedFieldRepository repository = new AsyncPlantedFieldRepository(database, writer);
        // Something slow is queued first, as a clear's delete could be.
        writer.run("wait", () -> {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        repository.delete("north");
        repository.save(planted("north"));
        repository.saveState("north", PlantedField.State.PLANTED);
        writer.close();

        assertEquals(List.of("delete north", "save north POPULATING", "state north PLANTED"), database.writes());
        assertEquals(PlantedField.State.PLANTED, database.saved().get("north").state());
    }

    @Test
    void aJournalThatCantBeWrittenFailsTheSave() {
        MemoryPlantedFieldRepository database = new MemoryPlantedFieldRepository();
        database.fail();
        BackgroundWriter writer = new BackgroundWriter(Logger.getAnonymousLogger());
        AsyncPlantedFieldRepository repository = new AsyncPlantedFieldRepository(database, writer);

        assertThrows(StorageException.class, () -> repository.save(planted("north")));
        writer.close();
    }
}
