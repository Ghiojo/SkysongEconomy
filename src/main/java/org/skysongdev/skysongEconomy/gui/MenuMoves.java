package org.skysongdev.skysongEconomy.gui;

import java.util.Set;

/**
 * Decides which item moves the server may make on its own while a {@link Menu} is open. The menu's
 * own slots are never left to the server; the player's own inventory is, in a menu that takes
 * items, so they can pick an item up and carry it to an input slot.
 */
final class MenuMoves {
    /** What a drag (holding the button while moving over slots) touches. */
    enum Drag {
        /** Only slots of the player's own inventory: the server may spread the items. */
        OWN_INVENTORY,
        /** One slot of the menu, as happens when the mouse moves a little during a click. */
        ONE_MENU_SLOT,
        /** Anything else, which never happens on its own. */
        BLOCKED
    }

    private MenuMoves() {
    }

    /**
     * @param menuTakesItems  whether the open menu has input slots
     * @param shiftClick      whether the click would send the stack to the other inventory
     * @param gathersLikeItems whether the click (a double click) gathers matching items from
     *                         every slot, the menu's included
     * @return whether the server may handle this click in the player's own inventory
     */
    static boolean ownInventoryClickAllowed(boolean menuTakesItems, boolean shiftClick, boolean gathersLikeItems) {
        return menuTakesItems && !shiftClick && !gathersLikeItems;
    }

    /**
     * @param rawSlots       the slots the drag covers, counted over the whole window: the menu's
     *                       slots come first, then the player's inventory
     * @param menuSize       how many slots the menu has
     * @param menuTakesItems whether the open menu has input slots
     */
    static Drag drag(Set<Integer> rawSlots, int menuSize, boolean menuTakesItems) {
        if (!menuTakesItems || rawSlots.isEmpty()) {
            return Drag.BLOCKED;
        }
        long inMenu = rawSlots.stream().filter(slot -> slot < menuSize).count();
        if (inMenu == 0) {
            return Drag.OWN_INVENTORY;
        }
        return rawSlots.size() == 1 ? Drag.ONE_MENU_SLOT : Drag.BLOCKED;
    }
}
