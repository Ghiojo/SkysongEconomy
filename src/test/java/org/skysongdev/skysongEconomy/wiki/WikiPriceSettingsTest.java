package org.skysongdev.skysongEconomy.wiki;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.YamlFiles;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WikiPriceSettingsTest {
    private static WikiPriceSettings parse(String yaml, Map<String, String> environment) {
        return WikiPriceSettings.parse(YamlFiles.parse(WikiPriceSettings.FILE, new StringReader(yaml)), environment::get);
    }

    private static WikiPriceSettings parse(String yaml) {
        return parse(yaml, Map.of());
    }

    @Test
    void theBundledFileIsOff() throws IOException {
        try (Reader reader = new InputStreamReader(Objects.requireNonNull(
                WikiPriceSettingsTest.class.getResourceAsStream("/" + WikiPriceSettings.FILE)), StandardCharsets.UTF_8)) {
            WikiPriceSettings bundled = WikiPriceSettings.parse(YamlFiles.parse(WikiPriceSettings.FILE, reader), name -> null);
            assertEquals(WikiPriceSettings.OFF, bundled);
        }
        assertEquals(WikiPriceSettings.OFF, parse("{}"));
    }

    @Test
    void readsEverySetting() {
        WikiPriceSettings settings = parse("""
                enabled: true
                repository: "Someone/Prices"
                branch: "live"
                folder: "/data/prices/"
                publish-delay-seconds: 5
                token: " abc "
                """);
        assertEquals(new WikiPriceSettings(true, "Someone/Prices", "live", "data/prices", Duration.ofSeconds(5), "abc"),
                settings);
    }

    @Test
    void theEnvironmentVariableWinsOverTheFile() {
        assertEquals("from-env", parse("enabled: true\ntoken: from-file",
                Map.of(WikiPriceSettings.TOKEN_VARIABLE, "from-env")).token());
        assertEquals("from-env", parse("enabled: true", Map.of(WikiPriceSettings.TOKEN_VARIABLE, "from-env")).token());
    }

    @Test
    void refusesMalformedValues() {
        assertThrows(ConfigException.class, () -> parse("repository: SkysongPriceData"));
        assertThrows(ConfigException.class, () -> parse("repository: a/b/c"));
        assertThrows(ConfigException.class, () -> parse("branch: ' '"));
        assertThrows(ConfigException.class, () -> parse("folder: '../x'"));
        assertThrows(ConfigException.class, () -> parse("publish-delay-seconds: 0"));
    }

    @Test
    void refusesPublishingWithoutAToken() {
        assertThrows(ConfigException.class, () -> parse("enabled: true"));
        assertThrows(ConfigException.class, () -> parse("enabled: true\ntoken: ' '"));
    }

    @Test
    void neverShowsTheToken() {
        String shown = parse("enabled: true\ntoken: secret-token").toString();
        assertFalse(shown.contains("secret-token"), shown);
    }
}
