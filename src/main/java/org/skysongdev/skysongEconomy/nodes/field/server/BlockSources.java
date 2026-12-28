package org.skysongdev.skysongEconomy.nodes.field.server;

import org.bukkit.block.Block;
import org.skysongdev.skysongEconomy.nodes.field.block.BlockText;

import java.util.List;
import java.util.Optional;

/**
 * The custom block plugins that are connected, by the prefix of their block texts. Empty on a
 * server with none: every block is then Minecraft's own.
 */
public final class BlockSources {
    /** No custom block plugin. */
    public static final BlockSources NONE = new BlockSources(List.of());

    private final List<BlockSource> sources;

    public BlockSources(List<BlockSource> sources) {
        this.sources = List.copyOf(sources);
    }

    /** @return the source a block text belongs to, empty for Minecraft's own and for a plugin that isn't connected */
    public Optional<BlockSource> of(BlockText block) {
        return sources.stream().filter(source -> source.prefix().equals(block.source())).findFirst();
    }

    /**
     * Custom blocks are asked first, because one is stored in the world as a vanilla-looking
     * block state that means nothing by itself.
     *
     * @return the custom block there, empty when it is one of Minecraft's own
     */
    public Optional<BlockText> read(Block block) {
        for (BlockSource source : sources) {
            if (source.isReady()) {
                Optional<BlockText> custom = source.read(block);
                if (custom.isPresent()) {
                    return custom;
                }
            }
        }
        return Optional.empty();
    }

    /** @return whether every connected plugin has loaded its blocks */
    public boolean allReady() {
        return sources.stream().allMatch(BlockSource::isReady);
    }
}
