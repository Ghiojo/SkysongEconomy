package org.skysongdev.skysongEconomy.nodes.field.look;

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
}
