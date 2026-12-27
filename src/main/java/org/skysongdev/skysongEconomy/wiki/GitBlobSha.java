package org.skysongdev.skysongEconomy.wiki;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * The sha git gives a file's content, which GitHub lists for every file. Working it out for our own
 * version tells whether a file changed without downloading it.
 */
public final class GitBlobSha {
    private GitBlobSha() {
    }

    /** @return the lower-case hex SHA-1 of {@code "blob " + length + "\0" + content} */
    public static String of(byte[] content) {
        try {
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            sha1.update(("blob " + content.length + "\0").getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(sha1.digest(content));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java runtime has SHA-1", e);
        }
    }
}
