package dev.biosplice.chimera.menu;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.item.BioBagItem;
import dev.biosplice.chimera.item.BioBagLogic;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Container menu for the Portable Bio Bag: 2x5 vial slots, 1 coolant slot, player inventory.
 *
 * <p>The server-side instance is bound to the exact bag {@link ItemStack} in the player's hand; every change to the
 * bag container is written straight back to that stack's {@code minecraft:container} component. The inventory
 * slot holding the bag is locked (no pickup, no hotbar/offhand swap) so the bag can't be moved while it's open.
 */
public final class BioBagMenu extends AbstractContainerMenu {
    public static final int VIAL_X = 26;
    public static final int VIAL_Y = 22;
    public static final int COOLANT_X = 134;
    public static final int COOLANT_Y = 31;
    public static final int INV_X = 8;
    public static final int INV_Y = 84;
    public static final int HOTBAR_Y = 142;

    private final ItemStack bag;
    private final int bagInvSlot;
    private final BagContainer container;
    private final ContainerData data;

    /** Client constructor (from the menu type). */
    public BioBagMenu(int containerId, Inventory playerInv) {
        this(containerId, playerInv, ItemStack.EMPTY, -1);
    }

    /** Server constructor, bound to the bag stack at player-inventory index {@code bagInvSlot}. */
    public BioBagMenu(int containerId, Inventory playerInv, ItemStack bag, int bagInvSlot) {
        super(ChimeraRegistries.BIO_BAG_MENU, containerId);
        this.bag = bag;
        this.bagInvSlot = bagInvSlot;
        this.container = new BagContainer();
        if (!bag.isEmpty()) {
            List<ItemStack> stored = BioBagItem.readContents(bag);
            for (int i = 0; i < BioBagLogic.SIZE; i++) {
                this.container.setItemSilently(i, stored.get(i));
            }
            // Coolant synced in whole seconds: container data travels as shorts, 120,000 ticks wouldn't fit.
            this.data = new ContainerData() {
                @Override
                public int get(int index) {
                    return BioBagItem.coolant(BioBagMenu.this.bag) / 20;
                }

                @Override
                public void set(int index, int value) {
                }

                @Override
                public int getCount() {
                    return 1;
                }
            };
        } else {
            this.data = new SimpleContainerData(1);
        }

        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 5; col++) {
                this.addSlot(new Slot(this.container, col + row * 5, VIAL_X + col * 18, VIAL_Y + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return BioBagLogic.isStorable(stack);
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }
                });
            }
        }
        this.addSlot(new Slot(this.container, BioBagLogic.COOLANT_SLOT, COOLANT_X, COOLANT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return BioBagLogic.coolantValue(stack) > 0;
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int index = col + row * 9 + 9;
                this.addSlot(lockable(playerInv, index, INV_X + col * 18, INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(lockable(playerInv, col, INV_X + col * 18, HOTBAR_Y));
        }

        this.addDataSlots(this.data);
    }

    private Slot lockable(Inventory inv, int index, int x, int y) {
        return new Slot(inv, index, x, y) {
            @Override
            public boolean mayPickup(Player player) {
                return index != BioBagMenu.this.bagInvSlot && super.mayPickup(player);
            }

            @Override
            public boolean mayPlace(ItemStack stack) {
                return index != BioBagMenu.this.bagInvSlot && super.mayPlace(stack);
            }
        };
    }

    /** Server: is this menu showing {@code stack} (same instance)? */
    public boolean isFor(ItemStack stack) {
        return !this.bag.isEmpty() && this.bag == stack;
    }

    /** Remaining coolant in seconds (synced). */
    public int coolantSeconds() {
        return this.data.get(0);
    }

    /** Server: one decay-slowing step over the live container contents (called from the bag's inventory tick). */
    public void serverStep(long now) {
        List<ItemStack> live = new ArrayList<>(BioBagLogic.SIZE);
        for (int i = 0; i < BioBagLogic.SIZE; i++) {
            live.add(this.container.getItem(i));
        }
        BioBagLogic.StepResult result = BioBagLogic.step(live, BioBagItem.coolant(this.bag), now);
        if (result.changed()) {
            BioBagItem.setCoolant(this.bag, result.coolant());
            this.container.setChanged();
            this.broadcastChanges();
        }
    }

    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        // Block number-key / F swaps that would move the open bag out of its slot
        if (input == ContainerInput.SWAP && this.bagInvSlot >= 0
                && (button == this.bagInvSlot || (button == Inventory.SLOT_OFFHAND && this.bagInvSlot == Inventory.SLOT_OFFHAND))) {
            return;
        }
        super.clicked(slotIndex, button, input, player);
    }

    @Override
    public boolean stillValid(Player player) {
        if (this.bag.isEmpty()) {
            return true; // client copy
        }
        return player.isAlive() && player.getInventory().getItem(this.bagInvSlot) == this.bag;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.container.save();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack result = stack.copy();
        int bagEnd = BioBagLogic.SIZE;
        if (index < bagEnd) {
            if (!this.moveItemStackTo(stack, bagEnd, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (BioBagLogic.coolantValue(stack) > 0) {
            if (!this.moveItemStackTo(stack, BioBagLogic.COOLANT_SLOT, BioBagLogic.COOLANT_SLOT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (BioBagLogic.isStorable(stack)) {
            if (!this.moveItemStackTo(stack, 0, BioBagLogic.VIAL_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == result.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return result;
    }

    /** Bag-backed container: any change is persisted to the bag stack (server side only). */
    private final class BagContainer extends SimpleContainer {
        private boolean loading;

        BagContainer() {
            super(BioBagLogic.SIZE);
        }

        void setItemSilently(int slot, ItemStack stack) {
            this.loading = true;
            try {
                this.setItem(slot, stack);
            } finally {
                this.loading = false;
            }
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (!this.loading) {
                save();
            }
        }

        void save() {
            if (BioBagMenu.this.bag.isEmpty()) {
                return;
            }
            List<ItemStack> items = new ArrayList<>(BioBagLogic.SIZE);
            for (int i = 0; i < BioBagLogic.SIZE; i++) {
                items.add(this.getItem(i).copy());
            }
            BioBagItem.writeContents(BioBagMenu.this.bag, items);
        }
    }
}
