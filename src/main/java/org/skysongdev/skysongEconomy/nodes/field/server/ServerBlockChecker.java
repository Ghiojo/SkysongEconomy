package org.skysongdev.skysongEconomy.nodes.field.server;

import org.bukkit.Server;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockChecker;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.Optional;

/**
 * Checks Minecraft's own blocks against the server: the block must exist and take the states the
 * text gives. Blocks of another source are refused until that source's plugin is connected.
 */
public final class ServerBlockChecker implements BlockChecker {
    private final Server server;

    public ServerBlockChecker(Server server) {
        this.server = server;
    }

    @Override
    public Optional<String> problem(BlockText block) {
        if (!block.isVanilla()) {
            return Optional.of("blocks of '" + block.source() + "' can't be used: its plugin is not connected");
        }
        try {
            server.createBlockData(BlockText.VANILLA + ":" + block);
            return Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.of("the server has no block '" + block + "'");
        }
    }
}
