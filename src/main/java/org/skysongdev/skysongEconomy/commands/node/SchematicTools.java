package org.skysongdev.skysongEconomy.commands.node;

import org.skysongdev.skysongEconomy.config.FileRegistry;
import org.skysongdev.skysongEconomy.nodes.field.FieldException;
import org.skysongdev.skysongEconomy.nodes.field.look.FieldLook;
import org.skysongdev.skysongEconomy.nodes.field.look.PieceShape;
import org.skysongdev.skysongEconomy.nodes.field.look.SchematicCapture;
import org.skysongdev.skysongEconomy.nodes.field.look.SchematicFolder;
import org.skysongdev.skysongEconomy.nodes.field.look.SelectionSource;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldCanvas;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * What the /skyeco node schematic commands share.
 *
 * @param folder     the schematic files
 * @param capture    turns a box of the world into a schematic
 * @param selections the players' WorldEdit selections; empty when WorldEdit is not installed
 * @param schematics the schematics loaded now
 * @param looks      the looks loaded now, which name the schematics they use
 * @param reload     reads the schematic and look files again, after one was saved or deleted
 * @param canvas     the world, to paste a schematic into
 */
public record SchematicTools(SchematicFolder folder, SchematicCapture capture, Optional<SelectionSource> selections,
                             Supplier<FileRegistry<PieceShape>> schematics, Supplier<FileRegistry<FieldLook>> looks,
                             Runnable reload, FieldCanvas canvas) {
    /**
     * @return the loaded schematic of that id
     * @throws FieldException when there is none
     */
    PieceShape require(String typed) {
        String id = typed.toLowerCase(Locale.ROOT);
        return schematics.get().find(id)
                .orElseThrow(() -> new FieldException("node.schematic.not-found", Map.of("id", id)));
    }

    /** @return the ids of the loaded schematics that start with what was typed */
    List<String> ids(String typed) {
        String prefix = typed.toLowerCase(Locale.ROOT);
        return schematics.get().ids().stream().filter(id -> id.startsWith(prefix)).sorted().toList();
    }

    /** @return the ids of the looks that place the schematic of that id, sorted */
    List<String> looksUsing(String id) {
        return looks.get().all().stream().filter(look -> look.places(id)).map(FieldLook::id).sorted().toList();
    }
}
