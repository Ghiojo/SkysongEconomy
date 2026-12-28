package org.skysongdev.skysongEconomy.nodes.field.look;

import java.util.Optional;
import org.skysongdev.skysongEconomy.calendar.CalendarNamesTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldFilesTest {
    @TempDir
    Path dataFolder;
    private final List<String> warnings = new ArrayList<>();

    private void write(String path, String text) throws IOException {
        Path file = dataFolder.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    private FieldFiles.Loaded load() {
        return new FieldFiles(dataFolder, BlockChecker.ANY, Set.of("sheep")::contains, warnings::add).load();
    }

    @Test
    void looksCanNameTheSchematicsThatLoaded() throws IOException {
        write("nodes/fields/schematics/sheaf.yml", "size: {x: 2, y: 1, z: 2}\nblocks: [{at: [0, 0, 0], block: hay_block}]");
        write("nodes/fields/looks/wheat.yml", """
                ground: [{block: 'farmland[moisture=7]'}]
                fill:
                  pieces:
                    - {block: 'wheat[age=7]', density: 80}
                    - {schematic: sheaf, density: 20}
                """);

        FieldFiles.Loaded loaded = load();

        assertEquals(Set.of("sheaf"), loaded.schematics().ids());
        assertEquals(Set.of("wheat"), loaded.looks().ids());
        assertEquals(100.0, loaded.looks().find("wheat").orElseThrow().fill().totalDensity());
        assertEquals(0, loaded.warnings());
    }

    @Test
    void aBrokenFileIsSkippedAndTheOthersStillLoad() throws IOException {
        write("nodes/fields/schematics/broken.yml", "blocks: []");
        write("nodes/fields/looks/barn.yml", "features: [{schematic: broken}]");
        write("nodes/fields/looks/meadow.yml", "fill: {pieces: [{block: short_grass, density: 40}]}");

        FieldFiles.Loaded loaded = load();

        assertEquals(Set.of("meadow"), loaded.looks().ids());
        assertEquals(2, loaded.warnings());
        assertTrue(warnings.get(0).contains("field schematic 'broken'"), warnings.toString());
        assertTrue(warnings.get(1).contains("field look 'barn'"), warnings.toString());
    }

    @Test
    void missingFoldersLoadNothing() {
        FieldFiles.Loaded loaded = load();

        assertEquals(0, loaded.looks().size());
        assertEquals(0, loaded.warnings());
    }

    private static final String SEASONAL_WHEAT = """
            fill: {pieces: [{block: 'wheat[age=7]', density: 80}]}
            seasonal:
              - when: {seasons: ["Vinse'er"]}
                look: wheat-winter
            """;

    private FieldFiles.Loaded loadWithCalendar() {
        return new FieldFiles(dataFolder, BlockChecker.ANY, Set.of("sheep")::contains, warnings::add,
                () -> Optional.of(CalendarNamesTest.atmos())).load();
    }

    @Test
    void aSeasonalLookMayComeLaterInTheFolder() throws IOException {
        write("nodes/fields/looks/wheat.yml", SEASONAL_WHEAT);
        write("nodes/fields/looks/wheat-winter.yml", "fill: {pieces: [{block: dead_bush, density: 80}]}");

        FieldFiles.Loaded loaded = loadWithCalendar();

        assertEquals(0, loaded.warnings(), warnings.toString());
        assertEquals("wheat-winter", loaded.looks().find("wheat").orElseThrow().seasonal().get(0).lookId());
    }

    @Test
    void aSeasonalLookThatIsMissingIsWarnedAboutAndTheLookStillLoads() throws IOException {
        write("nodes/fields/looks/wheat.yml", SEASONAL_WHEAT);

        FieldFiles.Loaded loaded = loadWithCalendar();

        assertEquals(Set.of("wheat"), loaded.looks().ids());
        assertEquals(1, loaded.warnings());
        assertTrue(warnings.get(0).contains("names the seasonal look 'wheat-winter'"), warnings.toString());
    }

    @Test
    void withoutACalendarOneNoteSaysSeasonalLooksAreIgnored() throws IOException {
        write("nodes/fields/looks/wheat.yml", SEASONAL_WHEAT);
        write("nodes/fields/looks/barley.yml", SEASONAL_WHEAT);

        FieldFiles.Loaded loaded = load();

        assertEquals(Set.of("wheat", "barley"), loaded.looks().ids());
        assertEquals(1, warnings.size(), warnings.toString());
        assertTrue(warnings.get(0).contains("SkysongCalendar is not installed"), warnings.toString());
    }
}
