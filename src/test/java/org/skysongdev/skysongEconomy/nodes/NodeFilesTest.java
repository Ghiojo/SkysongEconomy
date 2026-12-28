package org.skysongdev.skysongEconomy.nodes;

import org.skysongdev.skysongEconomy.items.ItemIdResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.skysongdev.skysongEconomy.calendar.CalendarNamesTest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NodeFilesTest {
    @TempDir
    Path dataFolder;

    private final List<String> warnings = new ArrayList<>();

    private NodeFiles files() {
        return new NodeFiles(dataFolder, ItemIdResolver.keeping(Set.of("coal", "copper", "wheat", "wheat_seeds")::contains),
                Set.of("mining", "farming")::contains, warnings::add);
    }

    private void write(String path, String text) throws IOException {
        Path file = dataFolder.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    @Test
    void missingFoldersLoadNothing() {
        NodeFiles.Loaded loaded = files().load();

        assertEquals(Set.of(), loaded.groups().ids());
        assertEquals(0, loaded.random().size());
        assertEquals(0, loaded.farmResources().size());
        assertEquals(0, loaded.farmTypes().size());
        assertEquals(0, loaded.warnings());
    }

    @Test
    void tablesRollOnTheGroupsAndBrokenFilesAreCountedAndSkipped() throws IOException {
        write("nodes/groups/ores.yml", "entries:\n  - {item: coal}\n  - {item: copper}");
        write("nodes/random/mine.yml", "skill: mining\ntiers:\n  1: {cost: 1, rolls: [{times: 2, group: ores}]}");
        write("nodes/random/broken.yml", "skill: mining\ntiers:\n  1: {cost: 1, rolls: [{group: gems}]}");

        NodeFiles.Loaded loaded = files().load();

        assertEquals(Set.of("ores"), loaded.groups().ids());
        assertTrue(loaded.random().find("mine").isPresent());
        assertTrue(loaded.random().find("broken").isEmpty());
        assertEquals(1, loaded.warnings());
        assertTrue(warnings.get(0).contains("broken"), warnings.get(0));
    }

    @Test
    void calendarModifiersLoadLastAndAreCheckedAgainstTheCalendar() throws IOException {
        write("nodes/random/mine.yml", "skill: mining\ntype: mining\ntiers:\n  1: {cost: 1, guaranteed: [{item: coal}]}");
        write("nodes/modifiers/frost.yml", "when: {seasons: [vinse_er]}\napplies-to: {random-tables: [mine]}\neffect: max-50%");
        write("nodes/modifiers/winter.yml", "when: {seasons: [winter]}\napplies-to: {random-tables: [mine]}\neffect: max-50%");

        NodeFiles.Loaded loaded = new NodeFiles(dataFolder, ItemIdResolver.keeping(Set.of("coal")::contains), Set.of("mining")::contains,
                Optional.of(CalendarNamesTest.atmos()), warnings::add).load();

        assertEquals(Set.of("frost"), loaded.modifiers().ids());
        assertEquals(1, loaded.warnings());
        assertTrue(warnings.getFirst().contains("winter"), warnings.getFirst());
    }

    @Test
    void withoutACalendarModifiersAreNotLoadedAndThatIsSaidOnce() throws IOException {
        write("nodes/modifiers/frost.yml", "when: {seasons: [vinse_er]}\napplies-to: {random-tables: [mine]}\neffect: max-50%");

        NodeFiles.Loaded loaded = files().load();

        assertEquals(0, loaded.modifiers().size());
        assertEquals(1, loaded.warnings());
        assertTrue(warnings.getFirst().contains("SkysongCalendar"), warnings.getFirst());
    }

    @Test
    void loadingAgainReadsTheFilesAsTheyAreNow() throws IOException {
        NodeFiles files = files();
        assertEquals(0, files.load().random().size());

        write("nodes/random/mine.yml", "skill: mining\ntiers:\n  1: {cost: 1, guaranteed: [{item: coal}]}");

        assertEquals(1, files.load().random().size());
    }

    @Test
    void farmResourcesRollOnTheGroupsAndTypesBundleThem() throws IOException {
        write("nodes/groups/grains.yml", "entries:\n  - {item: wheat}");
        write("nodes/farm/resources/wheat.yml",
                "primer: {item: wheat_seeds}\ntiers:\n  1: {cost: 1, rolls: [{times: 2, group: grains}]}");
        write("nodes/farm/resources/broken.yml", "tiers:\n  1: {cost: 1, guaranteed: [{item: wheat}]}");
        write("nodes/farm/types/crop.yml", "skill: farming\nresources: [wheat, broken]");

        NodeFiles.Loaded loaded = files().load();

        assertEquals(Set.of("wheat"), loaded.farmResources().ids());
        assertEquals(List.of("wheat"), loaded.farmTypes().find("crop").orElseThrow().resources());
        assertEquals(2, loaded.warnings(), "the broken resource, then the type leaving it out");
        assertTrue(warnings.get(0).contains("farm resource 'broken'"), warnings.get(0));
        assertTrue(warnings.get(1).contains("broken"), warnings.get(1));
    }
}
