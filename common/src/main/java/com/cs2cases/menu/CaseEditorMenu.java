package com.cs2cases.menu;

import com.cs2cases.CS2CasesCommon;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Container menu for the OP In-Game Visual Case Editor.
 * Exposes the player's own 36 inventory slots as read-only click targets so an admin
 * can click any vanilla or modded item in their inventory to add/clone it directly
 * into a case prize pool without ever losing or moving their items.
 */
public class CaseEditorMenu extends AbstractContainerMenu {
    public static final int GUI_WIDTH = 380;
    public static final int GUI_HEIGHT = 248;
    public static final int INV_START_X = 110;
    public static final int INV_START_Y = 164;

    private final String initialCaseId;

    public CaseEditorMenu(int containerId, Inventory playerInventory, String initialCaseId) {
        super(CS2CasesCommon.CASE_EDITOR_MENU.get(), containerId);
        this.initialCaseId = initialCaseId == null ? "" : initialCaseId;

        // Player main inventory (3 rows x 9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new ReadOnlyPickerSlot(
                        playerInventory,
                        col + row * 9 + 9,
                        INV_START_X + col * 18,
                        INV_START_Y + row * 18
                ));
            }
        }
        // Player hotbar (1 row x 9)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new ReadOnlyPickerSlot(
                    playerInventory,
                    col,
                    INV_START_X + col * 18,
                    INV_START_Y + 58
            ));
        }
    }

    public CaseEditorMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, "");
    }

    public String getInitialCaseId() {
        return initialCaseId;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player != null && player.isAlive();
    }

    private static final class ReadOnlyPickerSlot extends Slot {
        ReadOnlyPickerSlot(Inventory inventory, int slot, int x, int y) {
            super(inventory, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }
}
