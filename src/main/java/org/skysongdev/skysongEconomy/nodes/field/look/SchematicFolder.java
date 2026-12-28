package org.skysongdev.skysongEconomy.nodes.field.look;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

/**
 * The {@code nodes/fields/schematics} folder as commands change it: a schematic is saved as
 * {@code <id>.yml} and deleted again. Reading the folder stays with {@link FieldFiles}.
 */
public final class SchematicFolder {
    private static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,64}");

    private final Path folder;

    /** @param dataFolder the plugin's data folder */
    public SchematicFolder(Path dataFolder) {
        this.folder = dataFolder.resolve(SchematicParser.FOLDER);
    }

    /** @return whether the text can be a schematic's id: lower-case letters, digits, - and _, at most 64 */
    public static boolean isValidId(String id) {
        return ID.matcher(id).matches();
    }

    /** @return whether a schematic file of that id exists */
    public boolean exists(String id) {
        return isValidId(id) && Files.isRegularFile(file(id));
    }

    /**
     * Writes the shape as {@code <id>.yml}, replacing a file of the same id.
     *
     * @throws IllegalArgumentException when the shape's id isn't a valid id
     * @throws UncheckedIOException     when the file can't be written
     */
    public void save(PieceShape shape) {
        requireValid(shape.id());
        try {
            Files.createDirectories(folder);
            Files.writeString(file(shape.id()), SchematicWriter.write(shape), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * @return whether there was a file to delete
     * @throws UncheckedIOException when the file can't be deleted
     */
    public boolean delete(String id) {
        requireValid(id);
        try {
            return Files.deleteIfExists(file(id));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path file(String id) {
        return folder.resolve(id + ".yml");
    }

    private static void requireValid(String id) {
        if (!isValidId(id)) {
            throw new IllegalArgumentException("'" + id + "' is not a schematic id");
        }
    }
}
