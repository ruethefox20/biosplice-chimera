package dev.biosplice.chimera.menu;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.graft.ChimeraEffectHandler;
import dev.biosplice.chimera.graft.ChimeraEffects;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.item.DarkOozeVialItem;
import dev.biosplice.chimera.item.DragonVialItem;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import dev.biosplice.chimera.state.OozeVariant;
import dev.biosplice.dna.DnaVialComponent;
import dev.biosplice.registry.BioSpliceRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Stateless container menu for the 7-slot Chimera Grafting Station.
 * Slot 0 accepts either a BioSplice {@code dna_vial} (max 1, turns into {@code dirty_vial} on use)
 * or a stack of {@code dark_ooze_vial}s (max 16).
 */
public final class ChimeraStationMenu extends AbstractContainerMenu {
    public static final int SLOT_VIAL = 0;
    private static final int MACHINE_SLOTS = 1;

    public static final int CORRUPTION_PER_OOZE_VIAL = 20;
    public static final int CORRUPTION_MULTI_VIAL_SURGE = 5;

    public static final int VIAL_SLOT_X = 14;
    public static final int INPUT_SLOT_Y = 124;
    public static final int INV_START_X = 35;
    public static final int INV_START_Y = 160;
    public static final int HOTBAR_Y = 218;

    private final ContainerLevelAccess access;
    private final SimpleContainer inputContainer = new SimpleContainer(MACHINE_SLOTS);

    public ChimeraStationMenu(int containerId, Inventory playerInv) {
        this(containerId, playerInv, ContainerLevelAccess.NULL);
    }

    public ChimeraStationMenu(int containerId, Inventory playerInv, ContainerLevelAccess access) {
        super(ChimeraRegistries.CHIMERA_STATION_MENU, containerId);
        this.access = access;

        // Slot 0: BioSplice DNA Vial (max 1), Dragon Vial (max 1), OR Dark Ooze Vial (stackable up to 16)
        this.addSlot(new Slot(this.inputContainer, SLOT_VIAL, VIAL_SLOT_X, INPUT_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return isDnaVial(stack) || isDragonVial(stack) || isDarkOozeVial(stack);
            }

            @Override
            public int getMaxStackSize(ItemStack stack) {
                return isDarkOozeVial(stack) ? 16 : 1;
            }
        });

        // Standard 3x9 player inventory
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, INV_START_X + col * 18, INV_START_Y + row * 18));
            }
        }
        // Standard 1x9 hotbar
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, INV_START_X + col * 18, HOTBAR_Y));
        }
    }

    public static boolean isDnaVial(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.is(BioSpliceRegistries.DNA_VIAL);
    }

    public static boolean isDragonVial(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof DragonVialItem;
    }

    public static boolean isDarkOozeVial(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof DarkOozeVialItem;
    }

    public static OozeVariant getOozeVialVariant(ItemStack stack) {
        if (stack != null && !stack.isEmpty() && stack.getItem() instanceof DarkOozeVialItem item) {
            return item.variant();
        }
        return null;
    }

    public static int computeOozeCorruptionGain(int vialCount) {
        if (vialCount <= 0) {
            return 0;
        }
        return vialCount * CORRUPTION_PER_OOZE_VIAL + (vialCount >= 2 ? CORRUPTION_MULTI_VIAL_SURGE : 0);
    }

    public ItemStack getVialStack() {
        return this.inputContainer.getItem(SLOT_VIAL);
    }

    public Container getInputContainer() {
        return this.inputContainer;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, ChimeraRegistries.CHIMERA_STATION_BLOCK);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.access.execute((level, pos) -> this.clearContainer(player, this.inputContainer));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index < MACHINE_SLOTS) {
                if (!this.moveItemStackTo(stack, MACHINE_SLOTS, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (isDnaVial(stack) || isDragonVial(stack) || isDarkOozeVial(stack)) {
                if (!this.moveItemStackTo(stack, SLOT_VIAL, SLOT_VIAL + 1, false)) {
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
        }
        return result;
    }

    /**
     * Server-side validated DNA grafting or Dark Ooze infusion triggered by {@code ChimeraGraftPayload}.
     */
    public void handleGraftRequest(ServerPlayer player, BodySlot slot) {
        if (!stillValid(player)) {
            return;
        }
        if (ChimeraGuard.isSuppressed(player)) {
            player.sendOverlayMessage(
                    Component.literal("Cannot inject while morphed! Return to human form first.")
                            .withStyle(ChatFormatting.RED)
            );
            return;
        }

        ItemStack vialStack = this.inputContainer.getItem(SLOT_VIAL);

        // Ooze Vial (Dark or White): consumes the entire stack in Slot 0 and permanently increases that variant's Corruption
        OozeVariant oozeVariant = getOozeVialVariant(vialStack);
        if (oozeVariant != null) {
            int count = vialStack.getCount();
            int delta = computeOozeCorruptionGain(count);
            this.inputContainer.setItem(SLOT_VIAL, ItemStack.EMPTY);
            this.broadcastChanges();

            ChimeraState current = ChimeraRegistries.getState(player);
            ChimeraState updated = current.withAddedCorruption(oozeVariant, delta);
            player.setAttached(ChimeraRegistries.CHIMERA_STATE, updated);
            ChimeraEffectHandler.reconcilePlayerState(player, false);

            player.sendOverlayMessage(
                    Component.literal("Infused " + count + "x " + oozeVariant.displayName()
                                    + " — Corruption is now " + updated.corruption(oozeVariant)
                                    + "%! (Press [J] to assume absorbed forms)")
                            .withStyle(oozeVariant.chatPrimary())
            );
            return;
        }

        if (slot == null) {
            return;
        }

        // Ender Dragon Vial (dragon_egg_vial with decaying potency OR stabilized dragon_breath_vial)
        if (isDragonVial(vialStack)) {
            long gameTime = player.level().getGameTime();
            int potency = DragonVialItem.computePotency(vialStack, gameTime);
            this.inputContainer.setItem(SLOT_VIAL, new ItemStack(BioSpliceRegistries.DIRTY_VIAL));
            this.broadcastChanges();

            ChimeraState current = ChimeraRegistries.getState(player);
            boolean replaced = current.has(slot);
            ChimeraState updated = current.withGraft(slot, new GraftEntry(Genome.ENDER_DRAGON, gameTime, potency));
            player.setAttached(ChimeraRegistries.CHIMERA_STATE, updated);
            ChimeraEffectHandler.validateEquipmentForTorso(player, updated);
            ChimeraEffectHandler.reconcilePlayerState(player, false);

            player.sendOverlayMessage(
                    Component.literal((replaced ? "Re-grafted " : "Grafted ") + "Ender Dragon ("
                                    + potency + "% potency) into " + slot.displayName() + "!")
                            .withStyle(ChatFormatting.LIGHT_PURPLE)
            );
            return;
        }

        if (!isDnaVial(vialStack)) {
            player.sendOverlayMessage(
                    Component.literal("Insert a BioSplice DNA Vial or Dark Ooze Vial first.")
                            .withStyle(ChatFormatting.RED)
            );
            return;
        }

        DnaVialComponent vial = vialStack.get(BioSpliceRegistries.DNA_VIAL_COMPONENT);
        if (vial == null || !vial.isValid()) {
            player.sendOverlayMessage(
                    Component.literal("DNA Vial is empty or invalid.").withStyle(ChatFormatting.RED)
            );
            return;
        }
        if (vial.isHuman()) {
            player.sendOverlayMessage(
                    Component.literal("Human blood vials cannot be grafted into Chimera slots.")
                            .withStyle(ChatFormatting.RED)
            );
            return;
        }

        Genome genome = Genome.fromDnaVial(vial);
        if (genome == null) {
            player.sendOverlayMessage(
                    Component.literal("Unsupported Chimera genome: " + vial.displayLabel())
                            .withStyle(ChatFormatting.RED)
            );
            return;
        }

        // Turn the used BioSplice DNA Vial into a BioSplice Dirty Bio-Vial (consistent with BioSplice machines)
        this.inputContainer.setItem(SLOT_VIAL, new ItemStack(BioSpliceRegistries.DIRTY_VIAL));
        this.broadcastChanges();

        ChimeraState current = ChimeraRegistries.getState(player);
        boolean replaced = current.has(slot);
        ChimeraState updated = current.withGraft(slot, new GraftEntry(genome, player.level().getGameTime()));
        player.setAttached(ChimeraRegistries.CHIMERA_STATE, updated);
        ChimeraEffectHandler.validateEquipmentForTorso(player, updated);
        ChimeraEffectHandler.reconcilePlayerState(player, false);

        player.sendOverlayMessage(
                Component.literal((replaced ? "Re-grafted " : "Grafted ") + genome.displayName() + " into "
                                + slot.displayName() + ": " + ChimeraEffects.describe(slot, genome))
                        .withStyle(ChatFormatting.AQUA)
        );
    }

    /**
     * Server-side validated Purge execution triggered by {@code ChimeraPurgePayload}.
     * Purges a body slot graft, but never reduces Dark Ooze Corruption.
     */
    public void handlePurgeRequest(ServerPlayer player, BodySlot slot) {
        if (!stillValid(player) || slot == null) {
            return;
        }
        ChimeraState current = ChimeraRegistries.getState(player);
        if (!current.has(slot)) {
            player.sendOverlayMessage(
                    Component.literal("No active graft in " + slot.displayName() + " slot.")
                            .withStyle(ChatFormatting.GRAY)
            );
            return;
        }

        ChimeraState updated = current.withoutSlot(slot);
        player.setAttached(ChimeraRegistries.CHIMERA_STATE, updated);
        ChimeraEffectHandler.validateEquipmentForTorso(player, updated);
        ChimeraEffectHandler.reconcilePlayerState(player, ChimeraGuard.isSuppressed(player));

        player.sendOverlayMessage(
                Component.literal("Purged " + slot.displayName() + " graft.")
                        .withStyle(ChatFormatting.GREEN)
        );
    }
}
