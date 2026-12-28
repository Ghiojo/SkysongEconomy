package org.skysongdev.skysongEconomy.nodes.field.server;

import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.Map;
import java.util.TreeMap;

/** Turns the server's own spelling of a block into a {@link BlockText}. */
public final class BlockTexts {
    private BlockTexts() {
    }

    /**
     * @param blockData a block as the server writes it: {@code minecraft:wheat[age=7]}, or
     *                  {@code other_plugin:name[...]} for a block another plugin registered
     * @return the block with every state; a block that isn't Minecraft's own gets its namespace as
     *         the source, so it matches no vanilla text
     */
    public static BlockText of(String blockData) {
        String name = blockData;
        Map<String, String> states = new TreeMap<>();
        int bracket = blockData.indexOf('[');
        if (bracket >= 0 && blockData.endsWith("]")) {
            name = blockData.substring(0, bracket);
            for (String pair : blockData.substring(bracket + 1, blockData.length() - 1).split(",")) {
                int equals = pair.indexOf('=');
                if (equals > 0) {
                    states.put(pair.substring(0, equals), pair.substring(equals + 1));
                }
            }
        }
        int colon = name.indexOf(':');
        if (colon < 0) {
            return new BlockText(BlockText.VANILLA, name, states);
        }
        return new BlockText(name.substring(0, colon), name.substring(colon + 1), states);
    }
}
