package org.skysongdev.skysongEconomy.nodes.field.render;

import org.skysongdev.skysongEconomy.nodes.field.FieldCell;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Everything one planting puts in a field: every block it changes (where, what was there, and what
 * the plugin puts there), every furniture it stands in it and every animal it keeps. It is written before the first block changes
 * and is all that clearing reads, so clearing never depends on the look, the schematics or the
 * region still being what they were.
 *
 * @param world   the name of the world the field is in
 * @param entries the changes, in the order they are placed: the ground first, then each piece
 * @param animals the field's animals, each with the cell it starts on
 * @param range   the cells the animals may stand on; they are never let off them. Empty when
 *                there are no animals.
 * @param furniture the furniture of the pieces that were placed
 */
public record FieldJournal(String world, List<Entry> entries, List<Animal> animals, List<FieldCell> range,
                           List<Furniture> furniture) {
    /**
     * The newest format {@link #toBytes} writes. A new format gets a new number and
     * {@link #fromBytes} keeps reading the old ones: 1 had blocks only, 2 added animals and their range,
     * 3 added furniture.
     */
    private static final int FORMAT = 3;

    /**
     * One changed block.
     *
     * @param before the exact block that was there, which clearing puts back
     * @param after  the exact block the plugin places
     * @param piece  which piece the block belongs to: 0 for the ground, then 1, 2, 3 in the order
     *               pieces are placed, so a piece can appear and disappear as a whole
     */
    public record Entry(int x, int y, int z, BlockText before, BlockText after, int piece) {
        public Entry {
            Objects.requireNonNull(before, "before");
            Objects.requireNonNull(after, "after");
        }
    }

    /**
     * One animal a field keeps.
     *
     * @param home   the cell it starts on, and is put back on when it is found far outside the field
     * @param entity the entity type's name in lower case, such as {@code sheep}
     * @param baby   whether it is a baby, and stays one
     * @param silent whether it makes no sound
     * @param still  whether it stays on its cell, with a movement speed of 0
     */
    public record Animal(FieldCell home, String entity, boolean baby, boolean silent, boolean still) {
        public Animal {
            Objects.requireNonNull(home, "home");
            Objects.requireNonNull(entity, "entity");
        }
    }

    /**
     * One furniture a field stands in itself. Furniture is an entity of a custom block plugin, so
     * its position is exact, not a block.
     *
     * @param yaw     the way it faces, in degrees
     * @param id      the furniture's id in its plugin, such as {@code default:bench}
     * @param variant its variant, empty for the default one
     */
    public record Furniture(double x, double y, double z, float yaw, String id, String variant) {
        public Furniture {
            Objects.requireNonNull(id, "id");
            variant = variant == null ? "" : variant;
        }
    }

    /** A journal of blocks and animals, without furniture. */
    public FieldJournal(String world, List<Entry> entries, List<Animal> animals, List<FieldCell> range) {
        this(world, entries, animals, range, List.of());
    }

    /** A journal of blocks only. */
    public FieldJournal(String world, List<Entry> entries) {
        this(world, entries, List.of(), List.of());
    }

    public FieldJournal {
        Objects.requireNonNull(world, "world");
        entries = List.copyOf(entries);
        animals = List.copyOf(animals);
        range = List.copyOf(range);
        furniture = List.copyOf(furniture);
    }

    /** @return how many blocks the planting changes */
    public int size() {
        return entries.size();
    }

    /**
     * @return the journal as one compressed value for the database. Each different block is
     *         written once and entries point at it, so a field of thousands of wheat stays small.
     */
    public byte[] toBytes() {
        Map<BlockText, Integer> palette = new LinkedHashMap<>();
        for (Entry entry : entries) {
            palette.putIfAbsent(entry.before(), palette.size());
            palette.putIfAbsent(entry.after(), palette.size());
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(bytes))) {
            out.writeByte(FORMAT);
            out.writeUTF(world);
            out.writeInt(palette.size());
            for (BlockText block : palette.keySet()) {
                out.writeUTF(block.source());
                out.writeUTF(block.id());
                out.writeShort(block.states().size());
                for (Map.Entry<String, String> state : block.states().entrySet()) {
                    out.writeUTF(state.getKey());
                    out.writeUTF(state.getValue());
                }
            }
            out.writeInt(entries.size());
            for (Entry entry : entries) {
                out.writeInt(entry.x());
                out.writeInt(entry.y());
                out.writeInt(entry.z());
                out.writeInt(palette.get(entry.before()));
                out.writeInt(palette.get(entry.after()));
                out.writeInt(entry.piece());
            }
            out.writeInt(animals.size());
            for (Animal animal : animals) {
                writeCell(out, animal.home());
                out.writeUTF(animal.entity());
                out.writeBoolean(animal.baby());
                out.writeBoolean(animal.silent());
                out.writeBoolean(animal.still());
            }
            out.writeInt(range.size());
            for (FieldCell cell : range) {
                writeCell(out, cell);
            }
            out.writeInt(furniture.size());
            for (Furniture item : furniture) {
                out.writeDouble(item.x());
                out.writeDouble(item.y());
                out.writeDouble(item.z());
                out.writeFloat(item.yaw());
                out.writeUTF(item.id());
                out.writeUTF(item.variant());
            }
        } catch (IOException e) {
            throw new IllegalStateException("Writing to memory can't fail", e);
        }
        return bytes.toByteArray();
    }

    /**
     * Reads what {@link #toBytes} wrote.
     *
     * @throws IllegalArgumentException when the value isn't a journal, or is cut short
     */
    public static FieldJournal fromBytes(byte[] value) {
        try (DataInputStream in = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(value)))) {
            int format = in.readByte();
            if (format < 1 || format > FORMAT) {
                throw new IllegalArgumentException("unknown journal format " + format);
            }
            String world = in.readUTF();
            List<BlockText> palette = new ArrayList<>();
            int blocks = in.readInt();
            for (int i = 0; i < blocks; i++) {
                String source = in.readUTF();
                String id = in.readUTF();
                Map<String, String> states = new LinkedHashMap<>();
                int stateCount = in.readShort();
                for (int state = 0; state < stateCount; state++) {
                    states.put(in.readUTF(), in.readUTF());
                }
                palette.add(new BlockText(source, id, states));
            }
            List<Entry> entries = new ArrayList<>();
            int count = in.readInt();
            for (int i = 0; i < count; i++) {
                entries.add(new Entry(in.readInt(), in.readInt(), in.readInt(), palette.get(in.readInt()),
                        palette.get(in.readInt()), in.readInt()));
            }
            List<Animal> animals = new ArrayList<>();
            List<FieldCell> range = new ArrayList<>();
            if (format >= 2) {
                int animalCount = in.readInt();
                for (int i = 0; i < animalCount; i++) {
                    animals.add(new Animal(readCell(in), in.readUTF(), in.readBoolean(), in.readBoolean(),
                            in.readBoolean()));
                }
                int cells = in.readInt();
                for (int i = 0; i < cells; i++) {
                    range.add(readCell(in));
                }
            }
            List<Furniture> furniture = new ArrayList<>();
            if (format >= 3) {
                int items = in.readInt();
                for (int i = 0; i < items; i++) {
                    furniture.add(new Furniture(in.readDouble(), in.readDouble(), in.readDouble(), in.readFloat(),
                            in.readUTF(), in.readUTF()));
                }
            }
            return new FieldJournal(world, entries, animals, range, furniture);
        } catch (IOException | IndexOutOfBoundsException | NegativeArraySizeException e) {
            throw new IllegalArgumentException("the journal can't be read (" + e.getMessage() + ")", e);
        }
    }

    private static void writeCell(DataOutputStream out, FieldCell cell) throws IOException {
        out.writeInt(cell.x());
        out.writeInt(cell.y());
        out.writeInt(cell.z());
    }

    private static FieldCell readCell(DataInputStream in) throws IOException {
        return new FieldCell(in.readInt(), in.readInt(), in.readInt());
    }
}
