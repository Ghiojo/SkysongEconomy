package org.skysongdev.skysongEconomy.nodes.field.look;

import org.skysongdev.skysongEconomy.config.FileRegistry;
import org.skysongdev.skysongEconomy.config.YamlFolder;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;

import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Reads the field files in the order they depend on each other: the schematics in
 * {@code nodes/fields/schematics}, then the looks in {@code nodes/fields/looks}, which name them.
 */
public final class FieldFiles {
    private final Path dataFolder;
    private final BlockChecker blocks;
    private final Predicate<String> entityExists;
    private final Consumer<String> warnings;

    /**
     * @param dataFolder   the plugin's data folder
     * @param blocks       whether the server has a block
     * @param entityExists whether an entity type of that lower-case name can be spawned
     * @param warnings     told about every file that is skipped
     */
    public FieldFiles(Path dataFolder, BlockChecker blocks, Predicate<String> entityExists, Consumer<String> warnings) {
        this.dataFolder = Objects.requireNonNull(dataFolder, "dataFolder");
        this.blocks = Objects.requireNonNull(blocks, "blocks");
        this.entityExists = Objects.requireNonNull(entityExists, "entityExists");
        this.warnings = Objects.requireNonNull(warnings, "warnings");
    }

    /**
     * What one load read.
     *
     * @param schematics the schematics that loaded
     * @param looks      the looks that loaded
     * @param warnings   how many problems were found; each was logged
     */
    public record Loaded(FileRegistry<PieceShape> schematics, FileRegistry<FieldLook> looks, int warnings) {
        /** Nothing loaded: what fields use before the first load, and when they are switched off. */
        public static final Loaded NONE = new Loaded(FileRegistry.empty(), FileRegistry.empty(), 0);
    }

    /** Reads every file again. Broken files are skipped with a warning, so this never fails. */
    public Loaded load() {
        AtomicInteger count = new AtomicInteger();
        Consumer<String> counted = warning -> {
            count.incrementAndGet();
            warnings.accept(warning);
        };
        SchematicParser schematicParser = new SchematicParser(blocks);
        FileRegistry<PieceShape> schematics = new YamlFolder(SchematicParser.FOLDER, "field schematic", counted)
                .parseEach(dataFolder.resolve(SchematicParser.FOLDER), schematicParser::parse);
        FieldLookParser lookParser = new FieldLookParser(schematics, blocks, entityExists);
        FileRegistry<FieldLook> looks = new YamlFolder(FieldLookParser.FOLDER, "field look", counted)
                .parseEach(dataFolder.resolve(FieldLookParser.FOLDER), lookParser::parse);
        return new Loaded(schematics, looks, count.get());
    }
}
