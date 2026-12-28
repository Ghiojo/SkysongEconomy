package org.skysongdev.skysongEconomy.nodes.field.look;

import java.util.function.Supplier;
import java.util.Optional;
import org.skysongdev.skysongEconomy.calendar.CalendarNames;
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
    private final Supplier<Optional<CalendarNames>> calendar;

    /**
     * @param dataFolder   the plugin's data folder
     * @param blocks       whether the server has a block
     * @param entityExists whether an entity type of that lower-case name can be spawned
     * @param warnings     told about every file that is skipped
     */
    public FieldFiles(Path dataFolder, BlockChecker blocks, Predicate<String> entityExists, Consumer<String> warnings) {
        this(dataFolder, blocks, entityExists, warnings, Optional::empty);
    }

    /**
     * @param dataFolder   the plugin's data folder
     * @param blocks       whether the server has a block
     * @param entityExists whether an entity type of that lower-case name can be spawned
     * @param warnings     told about every file that is skipped
     * @param calendar     the installed SkysongCalendar's seasons and months, asked at each load;
     *                     empty without one, and the looks' {@code seasonal:} entries are then ignored
     */
    public FieldFiles(Path dataFolder, BlockChecker blocks, Predicate<String> entityExists, Consumer<String> warnings,
                      Supplier<Optional<CalendarNames>> calendar) {
        this.dataFolder = Objects.requireNonNull(dataFolder, "dataFolder");
        this.blocks = Objects.requireNonNull(blocks, "blocks");
        this.entityExists = Objects.requireNonNull(entityExists, "entityExists");
        this.warnings = Objects.requireNonNull(warnings, "warnings");
        this.calendar = Objects.requireNonNull(calendar, "calendar");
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
        FieldLookParser lookParser = new FieldLookParser(schematics, blocks, entityExists, calendar.get());
        FileRegistry<FieldLook> looks = new YamlFolder(FieldLookParser.FOLDER, "field look", counted)
                .parseEach(dataFolder.resolve(FieldLookParser.FOLDER), lookParser::parse);
        if (lookParser.leftSeasonalUnread()) {
            counted.accept("SkysongCalendar is not installed: the seasonal looks in " + FieldLookParser.FOLDER
                    + " are ignored and every field shows its default look");
        }
        // A seasonal entry can name a look that comes later in the folder, so they are checked at the end.
        for (FieldLook look : looks.all()) {
            for (FieldLook.Seasonal seasonal : look.seasonal()) {
                if (looks.find(seasonal.lookId()).isEmpty()) {
                    counted.accept("The field look " + look.id() + " names the seasonal look '" + seasonal.lookId()
                            + "', which is not in " + FieldLookParser.FOLDER + ": the default look is shown then");
                }
            }
        }
        return new Loaded(schematics, looks, count.get());
    }
}
