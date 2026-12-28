package org.skysongdev.skysongEconomy.gui;

import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.DragType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.inventory.InventoryView;
import org.bukkit.plugin.Plugin;
import org.bukkit.inventory.ItemStack;

/**
 * Runs {@link Menu}s. Every click and drag on the menu itself is cancelled, so the server never
 * moves an item in or out of it on its own. In a menu with input slots the player's own inventory
 * stays usable, so they can pick an item up and carry it over; a menu without any blocks that
 * too. Clicks on the menu run its buttons. On an input slot, a click
 * with an item on the cursor offers that stack (a right-click offers one), a click with an
 * empty cursor takes back what the slot holds, and a shift-click in the player's inventory
 * offers that stack to the first input slot that takes it. Closing a menu gives back whatever
 * its input slots still hold.
 */
public final class MenuListener implements Listener {
    private final Plugin plugin;

    /** @param plugin runs the follow-up of a drag one tick later, once the server has put the cursor back */
    public MenuListener(Plugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Menu menu)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getClickedInventory() == event.getView().getTopInventory()) {
            clickMenu(event, menu, player);
        } else if (event.getClickedInventory() == event.getView().getBottomInventory()) {
            if (event.isShiftClick()) {
                shiftIntoMenu(event, menu, player);
            } else if (MenuMoves.ownInventoryClickAllowed(!menu.inputSlots().isEmpty(), false,
                    event.getAction() == InventoryAction.COLLECT_TO_CURSOR)) {
                event.setCancelled(false);
            }
        }
    }

    private static void clickMenu(InventoryClickEvent event, Menu menu, Player player) {
        int slot = event.getSlot();
        ItemStack cursor = event.getView().getCursor();
        if (isEmpty(cursor) && menu.holds(slot)) {
            menu.giveBack(slot, player);
        } else if (!menu.isInputSlot(slot) || isEmpty(cursor)) {
            menu.click(slot, player, event.getClick());
        } else {
            offerCursor(event.getView(), menu, player, slot, event.getClick() == ClickType.RIGHT);
        }
    }

    /** Offers what is on the cursor to an input slot, and leaves on the cursor what the slot did not take. */
    private static void offerCursor(InventoryView view, Menu menu, Player player, int slot, boolean onlyOne) {
        ItemStack cursor = view.getCursor();
        if (isEmpty(cursor)) {
            return;
        }
        ItemStack offered = onlyOne && cursor.getAmount() > 1 ? cursor.asQuantity(1) : cursor;
        ItemStack left = menu.offer(slot, player, offered);
        int taken = offered.getAmount() - (left == null ? 0 : left.getAmount());
        int remaining = cursor.getAmount() - taken;
        view.setCursor(remaining > 0 ? cursor.asQuantity(remaining) : null);
    }

    private static void shiftIntoMenu(InventoryClickEvent event, Menu menu, Player player) {
        ItemStack stack = event.getCurrentItem();
        if (isEmpty(stack)) {
            return;
        }
        for (int slot : menu.shiftClickSlots(stack)) {
            ItemStack left = menu.offer(slot, player, stack);
            if (left != stack) {
                event.getClickedInventory().setItem(event.getSlot(), left);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Menu menu)) {
            return;
        }
        MenuMoves.Drag drag = MenuMoves.drag(event.getRawSlots(), event.getView().getTopInventory().getSize(),
                !menu.inputSlots().isEmpty());
        if (drag == MenuMoves.Drag.OWN_INVENTORY) {
            return;
        }
        event.setCancelled(true);
        if (drag != MenuMoves.Drag.ONE_MENU_SLOT || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        // A click during which the mouse moved a little arrives as a drag over one slot. The
        // server puts the cursor back after a cancelled drag, so the offer waits one tick.
        int slot = event.getRawSlots().iterator().next();
        boolean onlyOne = event.getType() == DragType.SINGLE;
        if (menu.isInputSlot(slot)) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                InventoryView view = player.getOpenInventory();
                if (view.getTopInventory().getHolder() == menu) {
                    offerCursor(view, menu, player, slot, onlyOne);
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof Menu menu && event.getPlayer() instanceof Player player) {
            menu.giveEverythingBack(player);
        }
    }

    /**
     * Closes every open menu, giving back what its input slots hold. Called when the plugin
     * stops, so nothing a player put in a menu is lost.
     */
    public static void closeAll(Server server) {
        for (Player player : server.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Menu menu) {
                menu.giveEverythingBack(player);
                player.closeInventory();
            }
        }
    }

    private static boolean isEmpty(ItemStack stack) {
        return stack == null || stack.getType().isAir() || stack.getAmount() <= 0;
    }
}
