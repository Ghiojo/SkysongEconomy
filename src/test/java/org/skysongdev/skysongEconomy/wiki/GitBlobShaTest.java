package org.skysongdev.skysongEconomy.wiki;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GitBlobShaTest {
    @Test
    void matchesGitHashObject() {
        // The values git hash-object gives for the same content.
        assertEquals("e69de29bb2d1d6434b8b29ae775ad8c2e48c5391", GitBlobSha.of(new byte[0]));
        assertEquals("ce013625030ba8dba906f756967f9e9ca394464a",
                GitBlobSha.of("hello\n".getBytes(StandardCharsets.UTF_8)));
        assertEquals("05cec5fc66a8a06c9029c8ee696944fdb13deaac", GitBlobSha.of("{\n\"coal\":2.5\n}\n".getBytes(StandardCharsets.UTF_8)));
    }
}
