package org.skysongdev.skysongEconomy.nodes.field;

import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The settings every field shares, from {@code nodes/fields/settings.yml}.
 *
 * @param enabled         whether fields are on at all
 * @param baseSets        named lists of base blocks, which the field command takes as {@code #name}
 * @param emptyBlocks     the blocks that count as free space above a base block
 * @param limits          how large a field may be
 * @param maxHeight       how far above the floor anything may be placed, in blocks
 * @param maxAnimals      the most animals one field gets, whatever its look asks for
 * @param animation       how populating and clearing are shown
 * @param playersMayBreak whether players without the staff permission may change field blocks
 * @param animals         how field animals are kept
 */
public record FieldSettings(boolean enabled, Map<String, List<BlockText>> baseSets, List<BlockText> emptyBlocks,
                            FieldLimits limits, int maxHeight, int maxAnimals, Animation animation,
                            boolean playersMayBreak, Animals animals) {
    /** How blocks appear and disappear. */
    public enum Style {
        /** In rings outward from the node's block. */
        RIPPLE,
        /** Row by row. */
        SWEEP,
        /** All at once. */
        INSTANT
    }

    /**
     * How populating and clearing are shown.
     *
     * @param style            the order pieces appear in when a primer is planted or taken out
     * @param piecesPerTick    how many pieces change each tick, 1 or more
     * @param seasonChange     the order used when a new season redraws a field
     * @param populateSound    the sound of a piece appearing, as a Minecraft sound key; empty for none
     * @param clearSound       the sound of a piece going, as a Minecraft sound key; empty for none
     * @param volume           how loud the sounds are, 0 to 1
     * @param populateParticle the particle of a piece appearing, by name; empty for none
     * @param clearParticle    the particle of a piece going, by name; empty for none
     */
    public record Animation(Style style, int piecesPerTick, Style seasonChange, String populateSound, String clearSound,
                            float volume, String populateParticle, String clearParticle) {
        /** The animation used when the file sets none. */
        public static final Animation DEFAULT = new Animation(Style.RIPPLE, 6, Style.INSTANT, "block.grass.place",
                "block.grass.break", 0.6f, "happy_villager", "cloud");

        public Animation {
            Objects.requireNonNull(style, "style");
            Objects.requireNonNull(seasonChange, "seasonChange");
            Objects.requireNonNull(populateSound, "populateSound");
            Objects.requireNonNull(clearSound, "clearSound");
            Objects.requireNonNull(populateParticle, "populateParticle");
            Objects.requireNonNull(clearParticle, "clearParticle");
            if (piecesPerTick < 1) {
                throw new IllegalArgumentException("pieces-per-tick must be 1 or more");
            }
        }
    }

    /**
     * How field animals are kept.
     *
     * @param borderCheckTicks    how often animals are checked against the field's border, in ticks
     * @param respawnCheckMinutes how often missing animals are put back, in minutes
     */
    public record Animals(int borderCheckTicks, int respawnCheckMinutes) {
        /** The animal rules used when the file sets none. */
        public static final Animals DEFAULT = new Animals(1, 5);

        public Animals {
            if (borderCheckTicks < 1 || respawnCheckMinutes < 1) {
                throw new IllegalArgumentException("the animal checks must be 1 or more");
            }
        }
    }

    /** The settings used when the file sets nothing: fields on, only air is free space. */
    public static final FieldSettings DEFAULT = new FieldSettings(true, Map.of(), List.of(BlockText.parse("air")),
            FieldLimits.DEFAULT, 16, 24, Animation.DEFAULT, false, Animals.DEFAULT);

    public FieldSettings {
        Map<String, List<BlockText>> sets = new LinkedHashMap<>();
        baseSets.forEach((name, blocks) -> sets.put(name, List.copyOf(blocks)));
        baseSets = Collections.unmodifiableMap(sets);
        emptyBlocks = List.copyOf(emptyBlocks);
        Objects.requireNonNull(limits, "limits");
        Objects.requireNonNull(animation, "animation");
        Objects.requireNonNull(animals, "animals");
        if (emptyBlocks.isEmpty()) {
            throw new IllegalArgumentException("empty-blocks needs at least one block");
        }
        if (maxHeight < 1 || maxAnimals < 0) {
            throw new IllegalArgumentException("max-height must be 1 or more and max-animals 0 or more");
        }
    }

    /** @return the base blocks of that named set, empty when there is no such set */
    public Optional<List<BlockText>> baseSet(String name) {
        return Optional.ofNullable(baseSets.get(name));
    }

    /** @return whether a block in the world counts as free space */
    public boolean isEmpty(BlockText actual) {
        return emptyBlocks.stream().anyMatch(empty -> empty.covers(actual));
    }
}
