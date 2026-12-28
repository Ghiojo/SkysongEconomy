package org.skysongdev.skysongEconomy.nodes.field.block;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * A block as field files write it. The same text is used for base blocks, ground, pieces and
 * schematic files:
 * <pre>
 * dirt                          a vanilla block in its default state
 * minecraft:wheat[age=7]        a vanilla block with states
 * ce:default:rich_soil          a CraftEngine block
 * ce:default:palm_log[axis=y]   a CraftEngine block with properties
 * </pre>
 * The part before the first colon of a three-part name is the block's <em>source</em>, the plugin
 * it comes from. Another custom block plugin is one more source.
 *
 * @param source {@link #VANILLA}, {@link #CRAFT_ENGINE}, or another plugin's prefix
 * @param id     the block's id inside its source: {@code wheat}, or {@code default:palm_log}
 * @param states the states or properties the text gives, sorted by name; the rest are the block's defaults
 */
public record BlockText(String source, String id, Map<String, String> states) {
    /** The source of Minecraft's own blocks. */
    public static final String VANILLA = "minecraft";
    /** The source of CraftEngine's custom blocks. */
    public static final String CRAFT_ENGINE = "ce";

    private static final Pattern NAME = Pattern.compile("[a-z0-9_./-]+");

    public BlockText {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(id, "id");
        states = Collections.unmodifiableMap(new TreeMap<>(states));
    }

    /**
     * Reads a block's text. Letter case and spaces around it don't matter.
     *
     * @throws IllegalArgumentException with what is wrong, when it can't be read
     */
    public static BlockText parse(String text) {
        String trimmed = text == null ? "" : text.strip().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("a block is required");
        }
        String name = trimmed;
        Map<String, String> states = new TreeMap<>();
        int bracket = trimmed.indexOf('[');
        if (bracket >= 0) {
            if (!trimmed.endsWith("]")) {
                throw new IllegalArgumentException("'" + text + "' opens [ without closing it");
            }
            name = trimmed.substring(0, bracket);
            readStates(text, trimmed.substring(bracket + 1, trimmed.length() - 1), states);
        }
        String[] parts = name.split(":", -1);
        for (String part : parts) {
            if (!NAME.matcher(part).matches()) {
                throw new IllegalArgumentException("'" + text + "' is not a block name");
            }
        }
        return switch (parts.length) {
            case 1 -> new BlockText(VANILLA, parts[0], states);
            case 2 -> {
                if (!parts[0].equals(VANILLA)) {
                    throw new IllegalArgumentException("'" + text + "' has an unknown prefix; write CraftEngine blocks as "
                            + CRAFT_ENGINE + ":<namespace>:<id>");
                }
                yield new BlockText(VANILLA, parts[1], states);
            }
            case 3 -> new BlockText(parts[0], parts[1] + ":" + parts[2], states);
            default -> throw new IllegalArgumentException("'" + text + "' has too many colons");
        };
    }

    private static void readStates(String text, String inside, Map<String, String> into) {
        if (inside.isBlank()) {
            return;
        }
        for (String pair : inside.split(",")) {
            String[] sides = pair.split("=", -1);
            if (sides.length != 2 || sides[0].isBlank() || sides[1].isBlank()) {
                throw new IllegalArgumentException("'" + text + "' has a state that is not written name=value");
            }
            if (into.put(sides[0].strip(), sides[1].strip()) != null) {
                throw new IllegalArgumentException("'" + text + "' sets " + sides[0].strip() + " twice");
            }
        }
    }

    /** @return whether this is one of Minecraft's own blocks */
    public boolean isVanilla() {
        return source.equals(VANILLA);
    }

    /** @return the block without its states: every state of it */
    public BlockText anyState() {
        return states.isEmpty() ? this : new BlockText(source, id, Map.of());
    }

    /**
     * Whether a block in the world is this block. States this text doesn't give are not looked
     * at, so {@code farmland} covers wet and dry farmland alike.
     *
     * @param actual the block in the world, with every state it has
     */
    public boolean covers(BlockText actual) {
        return source.equals(actual.source) && id.equals(actual.id)
                && states.entrySet().stream().allMatch(state -> state.getValue().equals(actual.states.get(state.getKey())));
    }

    /** @return the text again, in one spelling: {@code wheat[age=7]}, {@code ce:default:palm_log[axis=y]} */
    @Override
    public String toString() {
        return isVanilla() ? inSource() : source + ":" + inSource();
    }

    /**
     * @return the block as its own source writes it, without the source in front:
     *         {@code default:palm_log[axis=y]} for {@code ce:default:palm_log[axis=y]}
     */
    public String inSource() {
        if (states.isEmpty()) {
            return id;
        }
        return id + states.entrySet().stream().map(state -> state.getKey() + "=" + state.getValue())
                .collect(Collectors.joining(",", "[", "]"));
    }

    /** @return whether that is the same block, whatever its states: grown wheat is still wheat */
    public boolean sameBlock(BlockText other) {
        return source.equals(other.source) && id.equals(other.id);
    }
}
