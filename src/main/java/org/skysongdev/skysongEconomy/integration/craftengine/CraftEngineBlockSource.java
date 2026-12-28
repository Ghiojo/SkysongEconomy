package org.skysongdev.skysongEconomy.integration.craftengine;

import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.UpdateFlags;
import net.momirealms.craftengine.core.block.parser.BlockStateParser;
import org.bukkit.block.Block;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;
import org.skysongdev.skysongEconomy.nodes.field.server.BlockSource;

import java.util.Optional;

/**
 * CraftEngine's custom blocks, through its public API. A custom block is written by its own id,
 * {@code ce:<namespace>:<id>[properties]}, never by the numbered block state the server stores it
 * as: that number can change when CraftEngine's files do.
 * <p>
 * Only loaded when CraftEngine is installed.
 */
public final class CraftEngineBlockSource implements BlockSource {
    /** Shown to players, but not to neighbouring blocks: nothing pops off, connects or updates. */
    private static final int PLACE_FLAGS = UpdateFlags.UPDATE_CLIENTS | UpdateFlags.UPDATE_KNOWN_SHAPE;

    private boolean reloaded;

    /** Call when CraftEngine has announced that its files are loaded. */
    public void markReady() {
        reloaded = true;
    }

    @Override
    public String prefix() {
        return BlockText.CRAFT_ENGINE;
    }

    /** Ready once CraftEngine has said so, or when it already has blocks, as after a plugin reload. */
    @Override
    public boolean isReady() {
        return reloaded || !CraftEngineBlocks.loadedBlocks().isEmpty();
    }

    @Override
    public Optional<BlockText> read(Block block) {
        ImmutableBlockState state = CraftEngineBlocks.getCustomBlockState(block);
        if (state == null || state.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(text(state));
    }

    /** Before CraftEngine has loaded its blocks nothing can be said, so nothing is: files are read again once it has. */
    @Override
    public Optional<String> problem(BlockText block) {
        if (!isReady()) {
            return Optional.empty();
        }
        return state(block).isPresent() ? Optional.empty()
                : Optional.of("CraftEngine has no block '" + block + "', or it doesn't take those properties");
    }

    @Override
    public BlockText exact(BlockText block) {
        return state(block).map(CraftEngineBlockSource::text)
                .orElseThrow(() -> new IllegalArgumentException("CraftEngine has no block '" + block + "'"));
    }

    @Override
    public boolean place(Block block, BlockText exact) {
        Optional<ImmutableBlockState> state = state(exact);
        return state.isPresent() && CraftEngineBlocks.place(block.getLocation(), state.get(), PLACE_FLAGS, false);
    }

    /** @return CraftEngine's block state for a text, empty when it has none */
    private static Optional<ImmutableBlockState> state(BlockText block) {
        ImmutableBlockState state = BlockStateParser.deserialize(block.inSource());
        return state == null || state.isEmpty() ? Optional.empty() : Optional.of(state);
    }

    /** @return a state as field files write it: CraftEngine's own text behind the prefix */
    private static BlockText text(ImmutableBlockState state) {
        return BlockText.parse(BlockText.CRAFT_ENGINE + ":" + state);
    }
}
