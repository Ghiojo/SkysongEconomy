package org.skysongdev.skysongEconomy.wiki;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Turns base values into the files the wiki reads. This shape is the contract with the wiki:
 * tell Agustín before changing it.
 * <ul>
 *     <li>One file per first character of the material id: {@code a.json} to {@code z.json},
 *     {@code 0.json} to {@code 9.json}, and {@code _.json} for anything else.</li>
 *     <li>Each is a flat JSON object from lower-case material id (spaces as {@code _}) to a plain
 *     number, alphabetical, one entry per line with no spaces, so the history shows which prices
 *     changed.</li>
 *     <li>A file whose last item went away is {@code {}}.</li>
 * </ul>
 */
public final class PriceFiles {
    /** Above this size a file is still sent, with a warning: the wiki can't show a file near 2 MB. */
    public static final int SIZE_WARNING_BYTES = 1_000_000;
    /** The content of a file whose items have all gone. */
    public static final String EMPTY = "{}\n";

    private static final Pattern FILE_NAME = Pattern.compile("[a-z0-9_]\\.json");

    private PriceFiles() {
    }

    /**
     * @param values base values by material id, as players see them
     * @return each file's content by file name, alphabetically; only letters that have items
     */
    public static SortedMap<String, String> build(Map<String, BigDecimal> values) {
        SortedMap<String, SortedMap<String, BigDecimal>> byFile = new TreeMap<>();
        values.forEach((materialId, value) -> {
            String id = key(materialId);
            if (!id.isEmpty()) {
                byFile.computeIfAbsent(fileName(id), name -> new TreeMap<>()).putIfAbsent(id, value);
            }
        });
        SortedMap<String, String> files = new TreeMap<>();
        byFile.forEach((name, items) -> files.put(name, content(items)));
        return Collections.unmodifiableSortedMap(files);
    }

    /**
     * Adds {@link #EMPTY} for every file that exists but has no items now, so the wiki stops showing
     * their old prices.
     *
     * @param files    what {@link #build} made
     * @param existing the price file names there are now; other names are ignored
     * @return the files to have, by name
     */
    public static SortedMap<String, String> withEmptied(Map<String, String> files, Collection<String> existing) {
        SortedMap<String, String> all = new TreeMap<>(files);
        existing.stream().filter(PriceFiles::isPriceFile).forEach(name -> all.putIfAbsent(name, EMPTY));
        return Collections.unmodifiableSortedMap(all);
    }

    /** @return whether a file with that name is one of ours, such as {@code c.json} */
    public static boolean isPriceFile(String name) {
        return FILE_NAME.matcher(name).matches();
    }

    /** @return the names of the files over {@link #SIZE_WARNING_BYTES} */
    public static List<String> oversized(Map<String, String> files) {
        return files.entrySet().stream()
                .filter(file -> file.getValue().getBytes(StandardCharsets.UTF_8).length > SIZE_WARNING_BYTES)
                .map(Map.Entry::getKey).toList();
    }

    /** @return the file a material id goes in, such as {@code c.json} for {@code copper_ore} */
    static String fileName(String id) {
        char first = id.charAt(0);
        boolean plain = (first >= 'a' && first <= 'z') || (first >= '0' && first <= '9');
        return (plain ? String.valueOf(first) : "_") + ".json";
    }

    private static String key(String materialId) {
        return materialId.strip().toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    private static String content(SortedMap<String, BigDecimal> items) {
        StringBuilder json = new StringBuilder("{\n");
        items.forEach((id, value) -> {
            if (json.length() > 2) {
                json.append(",\n");
            }
            json.append('"').append(escape(id)).append("\":").append(number(value));
        });
        return json.append("\n}\n").toString();
    }

    /** {@code 100}, {@code 2.5} or {@code 0}: never {@code 1E+2} or {@code 2.50}. */
    static String number(BigDecimal value) {
        return value.signum() == 0 ? "0" : value.stripTrailingZeros().toPlainString();
    }

    private static String escape(String text) {
        StringBuilder escaped = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            switch (c) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                default -> {
                    if (c < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) c));
                    } else {
                        escaped.append(c);
                    }
                }
            }
        }
        return escaped.toString();
    }
}
