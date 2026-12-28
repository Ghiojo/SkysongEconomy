package org.skysongdev.skysongEconomy.nodes.field;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.YamlFiles;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldSettingsParserTest {
    private static FieldSettings parse(String text) {
        return new FieldSettingsParser(BlockChecker.ANY).parse(YamlFiles.parse(FieldSettingsParser.FILE, new StringReader(text)));
    }

    private static String error(String text) {
        return assertThrows(ConfigException.class, () -> parse(text)).getMessage();
    }

    @Test
    void anEmptyFileKeepsEveryDefault() {
        assertEquals(FieldSettings.DEFAULT, parse("{}"));
    }

    @Test
    void theBundledFileIsTheDefaultsPlusTheSoilSet() throws Exception {
        try (Reader reader = new InputStreamReader(Objects.requireNonNull(
                getClass().getResourceAsStream("/" + FieldSettingsParser.FILE)), StandardCharsets.UTF_8)) {
            FieldSettings bundled = new FieldSettingsParser(BlockChecker.ANY).parse(YamlFiles.parse(FieldSettingsParser.FILE, reader));
            FieldSettings defaults = FieldSettings.DEFAULT;

            assertEquals(Map.of("soil", List.of(BlockText.parse("dirt"), BlockText.parse("coarse_dirt"),
                    BlockText.parse("grass_block"))), bundled.baseSets());
            assertEquals(new FieldSettings(defaults.enabled(), bundled.baseSets(), defaults.emptyBlocks(), defaults.limits(),
                    defaults.maxHeight(), defaults.maxAnimals(), defaults.animation(), defaults.playersMayBreak(),
                    defaults.animals()), bundled);
        }
    }

    @Test
    void readsEveryKey() {
        FieldSettings settings = parse("""
                enabled: false
                base-sets:
                  Rich: [dirt, "ce:default:rich_soil"]
                empty-blocks: [air, short_grass]
                limits: {max-region-blocks: 1000, max-cells: 50, max-height: 4, max-animals: 3}
                animation:
                  style: sweep
                  pieces-per-tick: 2
                  season-change-style: ripple
                  sound: {populate: block.crop.break, clear: none, volume: 1}
                  particles: {populate: None, clear: SMOKE}
                protection: {players-may-break: true}
                animals: {border-check-ticks: 5, respawn-check-minutes: 10}
                """);

        assertFalse(settings.enabled());
        assertEquals(Optional.of(List.of(BlockText.parse("dirt"), BlockText.parse("ce:default:rich_soil"))),
                settings.baseSet("rich"));
        assertEquals(Optional.empty(), settings.baseSet("soil"));
        assertTrue(settings.isEmpty(BlockText.parse("short_grass")));
        assertFalse(settings.isEmpty(BlockText.parse("stone")));
        assertEquals(new FieldLimits(1000, 50), settings.limits());
        assertEquals(4, settings.maxHeight());
        assertEquals(3, settings.maxAnimals());
        assertEquals(new FieldSettings.Animation(FieldSettings.Style.SWEEP, 2, FieldSettings.Style.RIPPLE,
                "block.crop.break", "", 1f, "", "smoke"), settings.animation());
        assertTrue(settings.playersMayBreak());
        assertEquals(new FieldSettings.Animals(5, 10), settings.animals());
    }

    @Test
    void mistakesNameTheKeyAtFault() {
        assertTrue(error("base-sets: {soil: []}").contains("base-sets.soil needs at least one block"));
        assertTrue(error("base-sets: {'My Soil': [dirt]}").contains("lowercase"));
        assertTrue(error("empty-blocks: ['air[']").contains("empty-blocks"));
        assertTrue(error("empty-blocks: []").contains("at least one block"));
        assertTrue(error("limits: {max-cells: 0}").contains("1 or more"));
        assertTrue(error("animation: {style: slow}").contains("ripple, sweep or instant"));
        assertTrue(error("animation: {pieces-per-tick: 0}").contains("pieces-per-tick"));
        assertTrue(error("animation: {sound: {volume: 3}}").contains("0 to 1"));
        assertTrue(error("animals: {border-check-ticks: 0}").contains("1 or more"));
    }

    @Test
    void aBlockTheServerLacksIsRefused() {
        BlockChecker checker = block -> block.isVanilla() ? Optional.empty() : Optional.of("CraftEngine is not installed");

        String message = assertThrows(ConfigException.class, () -> new FieldSettingsParser(checker).parse(
                YamlFiles.parse(FieldSettingsParser.FILE, new StringReader("base-sets: {rich: ['ce:default:rich_soil']}"))))
                .getMessage();

        assertTrue(message.contains("CraftEngine is not installed"), message);
    }
}
