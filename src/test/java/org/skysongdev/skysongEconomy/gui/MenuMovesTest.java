package org.skysongdev.skysongEconomy.gui;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuMovesTest {
    private static final int MENU_SIZE = 27;

    @Test
    void aPlainClickInTheOwnInventoryIsLeftToTheServerWhenTheMenuTakesItems() {
        assertTrue(MenuMoves.ownInventoryClickAllowed(true, false, false));
    }

    @Test
    void aMenuWithoutInputSlotsBlocksTheOwnInventoryToo() {
        assertFalse(MenuMoves.ownInventoryClickAllowed(false, false, false));
    }

    @Test
    void shiftClicksAndDoubleClicksAreNeverLeftToTheServer() {
        assertFalse(MenuMoves.ownInventoryClickAllowed(true, true, false));
        assertFalse(MenuMoves.ownInventoryClickAllowed(true, false, true));
    }

    @Test
    void aDragOverOnlyTheOwnInventoryIsAllowed() {
        assertEquals(MenuMoves.Drag.OWN_INVENTORY, MenuMoves.drag(Set.of(27, 28, 40), MENU_SIZE, true));
    }

    @Test
    void aDragOverOneMenuSlotCountsAsAClickOnIt() {
        assertEquals(MenuMoves.Drag.ONE_MENU_SLOT, MenuMoves.drag(Set.of(13), MENU_SIZE, true));
        assertEquals(MenuMoves.Drag.ONE_MENU_SLOT, MenuMoves.drag(Set.of(26), MENU_SIZE, true));
    }

    @Test
    void aDragOverSeveralSlotsThatTouchesTheMenuIsBlocked() {
        assertEquals(MenuMoves.Drag.BLOCKED, MenuMoves.drag(Set.of(12, 13), MENU_SIZE, true));
        assertEquals(MenuMoves.Drag.BLOCKED, MenuMoves.drag(Set.of(13, 30), MENU_SIZE, true));
    }

    @Test
    void everyDragIsBlockedInAMenuWithoutInputSlots() {
        assertEquals(MenuMoves.Drag.BLOCKED, MenuMoves.drag(Set.of(30), MENU_SIZE, false));
        assertEquals(MenuMoves.Drag.BLOCKED, MenuMoves.drag(Set.of(), MENU_SIZE, true));
    }
}
