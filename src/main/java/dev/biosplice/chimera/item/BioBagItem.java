package dev.biosplice.chimera.item;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.menu.BioBagMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Portable Bio Bag: 10 vial slots + 1 coolant slot, stored in the stack's {@code minecraft:container} component
 * (coolant level in {@code biosplice_chimera:bio_bag_coolant}). Slows decay by 75% while chilled and carried in a
 * player's inventory (items only tick there; a bag in a chest is plain storage). See {@link BioBagLogic}.
 */
public final class BioBagItem extends Item {
    public BioBagItem(Properties properties) {
        super(properties);
    }

    public static NonNullList<ItemStack> readContents(ItemStack bag) {
        NonNullList<ItemStack> items = NonNullList.withSize(BioBagLogic.SIZE, ItemStack.EMPTY);
        bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
        return items;
    }

    public static void writeContents(ItemStack bag, java.util.List<ItemStack> items) {
        bag.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
    }

    public static int coolant(ItemStack bag) {
        return bag.getOrDefault(ChimeraRegistries.BIO_BAG_COOLANT, 0);
    }

    public static void setCoolant(ItemStack bag, int coolant) {
        if (coolant <= 0) {
            bag.remove(ChimeraRegistries.BIO_BAG_COOLANT);
        } else {
            bag.set(ChimeraRegistries.BIO_BAG_COOLANT, coolant);
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            ItemStack bag = player.getItemInHand(hand);
            int invSlot = hand == InteractionHand.MAIN_HAND
                    ? player.getInventory().getSelectedSlot()
                    : Inventory.SLOT_OFFHAND;
            player.openMenu(new SimpleMenuProvider(
                    (id, inv, p) -> new BioBagMenu(id, inv, bag, invSlot),
                    Component.translatable("container.biosplice_chimera.bio_bag")
            ));
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 0.7f, 0.8f);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        long now = level.getGameTime();
        if (now % BioBagLogic.STEP_TICKS != 0L) {
            return;
        }
        // While this bag's own screen is open, the menu holds the live contents: step those instead.
        if (entity instanceof Player player && player.containerMenu instanceof BioBagMenu menu && menu.isFor(stack)) {
            menu.serverStep(now);
            return;
        }
        NonNullList<ItemStack> items = readContents(stack);
        BioBagLogic.StepResult result = BioBagLogic.step(items, coolant(stack), now);
        if (result.changed()) {
            writeContents(stack, items);
            setCoolant(stack, result.coolant());
        }
    }

    /** Contents/coolant are rewritten every second while chilled: don't replay the re-equip bob each time. */
    @Override
    public boolean allowComponentsUpdateAnimation(Player player, InteractionHand hand, ItemStack oldStack, ItemStack newStack) {
        return false;
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {
        int vials = 0;
        for (ItemStack s : readContents(stack).subList(0, BioBagLogic.VIAL_SLOTS)) {
            if (!s.isEmpty()) {
                vials++;
            }
        }
        tooltip.accept(Component.literal("Vials: " + vials + "/" + BioBagLogic.VIAL_SLOTS).withStyle(ChatFormatting.AQUA));
        int coolant = coolant(stack);
        if (coolant > 0) {
            tooltip.accept(Component.literal("Coolant: " + formatTicks(coolant) + " (decay "
                    + BioBagLogic.SLOWDOWN_PERCENT + "% slower)").withStyle(ChatFormatting.BLUE));
        } else {
            tooltip.accept(Component.literal("No coolant: add Snowballs / Ice / Packed Ice / Blue Ice").withStyle(ChatFormatting.GRAY));
        }
        tooltip.accept(Component.literal("Right-click to open. Works while carried.").withStyle(ChatFormatting.DARK_GRAY));
    }

    public static String formatTicks(int ticks) {
        int totalSec = ticks / 20;
        int min = totalSec / 60;
        int sec = totalSec % 60;
        return min > 0 ? (min + "m " + sec + "s") : (sec + "s");
    }
}
