package org.skysongdev.skysongEconomy.nodes.field.render;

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
 * Every block one planting changes: where, what was there, and what the plugin puts there. It is
 * written before the first block changes and is all that clearing reads, so clearing never
 * depends on the look, the schematics or the region still being what they were.
 *
 * @param world   the name of the world the field is in
 * @param entries the changes, in the order they are placed: the ground first, then each piece
 */
public record FieldJournal(String world, List<Entry> entries) {
    /** The format {@link #toBytes} writes. A new format gets a new number and {@link #fromBytes} keeps reading the old. */
    private static final int FORMAT = 1;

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

    public FieldJournal {
        Objects.requireNonNull(world, "world");
        entries = List.copyOf(entries);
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
            if (format != FORMAT) {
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
            return new FieldJournal(world, entries);
        } catch (IOException | IndexOutOfBoundsException | NegativeArraySizeException e) {
            throw new IllegalArgumentException("the journal can't be read (" + e.getMessage() + ")", e);
        }
    }
}
