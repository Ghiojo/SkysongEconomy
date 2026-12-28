package org.skysongdev.skysongEconomy.listeners;

import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.block.MoistureChangeEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.skysongdev.skysongEconomy.messaging.Messenger;
import org.skysongdev.skysongEconomy.nodes.field.render.FieldGuard;

import java.util.List;

/**
 * Keeps the blocks of planted fields as the plugin placed them. The world may not change them:
 * crops don't grow or pop off, farmland doesn't dry, leaves don't decay, liquids don't flow out,
 * nothing spreads, burns, explodes or is pushed. Players may not change them either, unless the
 * {@link FieldGuard} lets them, and are told why.
 * <p>
 * Every handler first asks the guard whether the block is a field's, which for almost every block
 * on the server is one map lookup that says no.
 */
public final class FieldGuardListener implements Listener {
    private final FieldGuard guard;
    private final Messenger messenger;

    public FieldGuardListener(FieldGuard guard, Messenger messenger) {
        this.guard = guard;
        this.messenger = messenger;
    }

    // --- what the world does by itself ---

    /** Crops and stems growing, and snow, ice and the like forming ({@code BlockFormEvent} is a grow event). */
    @EventHandler(ignoreCancelled = true)
    public void onGrow(BlockGrowEvent event) {
        cancelIfField(event, event.getBlock());
    }

    /** Saplings and mushrooms becoming trees, also by bone meal: refused when any block of it would be a field's. */
    @EventHandler(ignoreCancelled = true)
    public void onStructureGrow(StructureGrowEvent event) {
        if (isField(event.getLocation().getBlock()) || anyField(event.getBlocks())) {
            event.setCancelled(true);
        }
    }

    /** Grass, vines, fire and mushrooms spreading from or onto a field block. */
    @EventHandler(ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent event) {
        if (isField(event.getBlock()) || isField(event.getSource())) {
            event.setCancelled(true);
        }
    }

    /** Farmland drying or getting wet. */
    @EventHandler(ignoreCancelled = true)
    public void onMoistureChange(MoistureChangeEvent event) {
        cancelIfField(event, event.getBlock());
    }

    /** Snow and ice melting, coral dying, farmland turning to dirt. */
    @EventHandler(ignoreCancelled = true)
    public void onFade(BlockFadeEvent event) {
        cancelIfField(event, event.getBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void onLeavesDecay(LeavesDecayEvent event) {
        cancelIfField(event, event.getBlock());
    }

    /** Block updates: a crop on the wrong ground, a torch without a wall, a fence reconnecting. */
    @EventHandler(ignoreCancelled = true)
    public void onPhysics(BlockPhysicsEvent event) {
        cancelIfField(event, event.getBlock());
    }

    /** Water and lava flowing out of a piece, or over one. */
    @EventHandler(ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        if (isField(event.getBlock()) || isField(event.getToBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        cancelIfField(event, event.getBlock());
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isField);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isField);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (isField(event.getBlock()) || event.getBlocks().stream().anyMatch(this::isField)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (isField(event.getBlock()) || event.getBlocks().stream().anyMatch(this::isField)) {
            event.setCancelled(true);
        }
    }

    /** Trampling, sheep eating grass, endermen, falling blocks, and a player's hoe, axe or shovel changing the block. */
    @EventHandler(ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        cancelIfField(event, event.getBlock());
    }

    // --- what players do ---

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        refuse(event, event.getPlayer(), event.getBlock());
    }

    /** Placing into a field block that can be replaced, such as grass. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        refuse(event, event.getPlayer(), event.getBlock());
    }

    /** Bone meal: refused when any block it would change is a field's. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFertilize(BlockFertilizeEvent event) {
        Player player = event.getPlayer();
        if (!isField(event.getBlock()) && !anyField(event.getBlocks())) {
            return;
        }
        if (player == null) {
            event.setCancelled(true);
        } else if (!guard.mayChange(player.hasPermission(FieldGuard.STAFF_PERMISSION))) {
            event.setCancelled(true);
            messenger.send(player, FieldGuard.PROTECTED_MESSAGE);
        }
    }

    /**
     * Using a field block: picking berries, opening a trapdoor, stepping on farmland or a pressure
     * plate. Only the block's own use is refused, silently; the item in hand still works, so a
     * player can eat while looking at a crop. What an item would do to the block (till, strip, bone
     * meal, place, bucket) is refused by the other handlers.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (block == null || !isField(block)) {
            return;
        }
        if (event.getAction() == Action.PHYSICAL) {
            event.setCancelled(true);
        } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK
                && !guard.mayChange(event.getPlayer().hasPermission(FieldGuard.STAFF_PERMISSION))) {
            event.setUseInteractedBlock(Event.Result.DENY);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        refuse(event, event.getPlayer(), event.getBlock());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        refuse(event, event.getPlayer(), event.getBlock());
    }

    /** Cancels a player's change to a field block and says why, unless the guard lets that player. */
    private void refuse(Cancellable event, Player player, Block block) {
        if (isField(block) && !guard.mayChange(player.hasPermission(FieldGuard.STAFF_PERMISSION))) {
            event.setCancelled(true);
            messenger.send(player, FieldGuard.PROTECTED_MESSAGE);
        }
    }

    private void cancelIfField(Cancellable event, Block block) {
        if (isField(block)) {
            event.setCancelled(true);
        }
    }

    private boolean anyField(List<BlockState> blocks) {
        return blocks.stream().anyMatch(state -> guard.isFieldBlock(state.getWorld().getName(), state.getX(),
                state.getY(), state.getZ()));
    }

    private boolean isField(Block block) {
        return guard.isFieldBlock(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }
}
