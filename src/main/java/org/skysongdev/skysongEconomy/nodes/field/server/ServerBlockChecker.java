package org.skysongdev.skysongEconomy.nodes.field.server;

import org.bukkit.Server;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.Optional;

/**
 * Checks a block that a file names against the server. One of Minecraft's own must exist and take
 * the states the text gives; a custom block is checked by the {@link BlockSource} its prefix
 * names, and refused when no such plugin is connected.
 */
public final class ServerBlockChecker implements BlockChecker {
    private final Server server;
    private final BlockSources sources;

    public ServerBlockChecker(Server server, BlockSources sources) {
        this.server = server;
        this.sources = sources;
    }

    @Override
    public Optional<String> problem(BlockText block) {
        if (!block.isVanilla()) {
            return sources.of(block).map(source -> source.problem(block)).orElseGet(() -> Optional.of(
                    "blocks of '" + block.source() + "' can't be used: its plugin is not installed"));
        }
        try {
            server.createBlockData(block.toString());
            return Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.of("the server has no block '" + block + "'");
        }
    }
}
