package org.skysongdev.skysongEconomy.nodes.field.block;

import java.util.Optional;

/**
 * Says whether the server can place a block that a file names, so a mistyped block is refused
 * when the file loads and not when a player plants.
 */
@FunctionalInterface
public interface BlockChecker {
    /** Accepts every block. For tests, and for sources that can't be checked yet. */
    BlockChecker ANY = block -> Optional.empty();

    /** @return what is wrong with that block, empty when the server has it */
    Optional<String> problem(BlockText block);
}
