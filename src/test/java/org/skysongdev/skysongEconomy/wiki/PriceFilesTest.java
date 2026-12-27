package org.skysongdev.skysongEconomy.wiki;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PriceFilesTest {
    private static Map<String, BigDecimal> values(Object... idsAndValues) {
        Map<String, BigDecimal> values = new TreeMap<>();
        for (int i = 0; i < idsAndValues.length; i += 2) {
            values.put((String) idsAndValues[i], new BigDecimal((String) idsAndValues[i + 1]));
        }
        return values;
    }

    @Test
    void writesOneSortedItemPerLineInTheFileOfItsFirstCharacter() {
        Map<String, String> files = PriceFiles.build(values("copper_ore", "4", "coal", "2.5", "copper_ingot", "8.7"));
        assertEquals(Map.of("c.json", "{\n\"coal\":2.5,\n\"copper_ingot\":8.7,\n\"copper_ore\":4\n}\n"), files);
    }

    @Test
    void picksLettersDigitsAndUnderscoreForEverythingElse() {
        Map<String, String> files = PriceFiles.build(values("apple", "1", "9_lives", "2", "-odd", "3", "_under", "4",
                "étoile", "5"));
        assertEquals(Set.of("a.json", "9.json", "_.json"), files.keySet());
        assertEquals("{\n\"-odd\":3,\n\"_under\":4,\n\"étoile\":5\n}\n", files.get("_.json"));
    }

    @Test
    void writesPlainNumbers() {
        assertEquals("100", PriceFiles.number(new BigDecimal("1E+2")));
        assertEquals("100", PriceFiles.number(new BigDecimal("100.0")));
        assertEquals("2.5", PriceFiles.number(new BigDecimal("2.50")));
        assertEquals("0", PriceFiles.number(new BigDecimal("0.000")));
        assertEquals("0.0001", PriceFiles.number(new BigDecimal("0.0001")));
    }

    @Test
    void usesLowerCaseIdsWithUnderscoresForSpaces() {
        assertEquals("{\n\"copper_ore\":4\n}\n", PriceFiles.build(values(" Copper Ore ", "4")).get("c.json"));
    }

    @Test
    void escapesQuotesInIds() {
        assertEquals("{\n\"a\\\"b\":1\n}\n", PriceFiles.build(values("a\"b", "1")).get("a.json"));
    }

    @Test
    void emptiesFilesThatLostTheirLastItemAndIgnoresOtherFiles() {
        Map<String, String> files = PriceFiles.build(values("coal", "1"));
        Map<String, String> all = PriceFiles.withEmptied(files, List.of("c.json", "z.json", "item_values.json", "README.md"));
        assertEquals(Set.of("c.json", "z.json"), all.keySet());
        assertEquals(PriceFiles.EMPTY, all.get("z.json"));
        assertEquals(files.get("c.json"), all.get("c.json"));
    }

    @Test
    void knowsItsOwnFileNames() {
        assertTrue(PriceFiles.isPriceFile("c.json"));
        assertTrue(PriceFiles.isPriceFile("_.json"));
        assertFalse(PriceFiles.isPriceFile("item_values.json"));
        assertFalse(PriceFiles.isPriceFile("C.json"));
    }

    @Test
    void listsFilesOverTheSizeWarning() {
        Map<String, BigDecimal> many = new TreeMap<>();
        for (int i = 0; i < 60_000; i++) {
            many.put("big_item_" + i, BigDecimal.ONE);
        }
        many.put("small", BigDecimal.ONE);
        Map<String, String> files = PriceFiles.build(many);
        assertEquals(List.of("b.json"), PriceFiles.oversized(files));
    }
}
