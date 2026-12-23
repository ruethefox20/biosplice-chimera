package dev.biosplice.chimera.item;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.state.GraftEntry;
import dev.biosplice.item.DnaVialItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * Ender Dragon DNA vial:
 * <ul>
 *   <li>{@code dragon_egg_vial} ({@code decaying = true}): swabbed from a Dragon Egg block; potency decays
 *       by 5% per Minecraft day (24,000 ticks) down to a 25% floor.</li>
 *   <li>{@code dragon_breath_vial} ({@code decaying = false}): crafted from Dragon's Breath + Empty Bio-Vial;
 *       permanently stabilized at 100% potency with no decay.</li>
 * </ul>
 */
public final class DragonVialItem extends Item {
    public static final long TICKS_PER_DAY = 24_000L;
    public static final int DECAY_PER_DAY = 5;

    private final boolean decaying;

    public DragonVialItem(Properties properties, boolean decaying) {
        super(properties);
        this.decaying = decaying;
    }

    public boolean isDecaying() {
        return this.decaying;
    }

    public static ItemStack createEggVial(long extractedTick) {
        ItemStack stack = new ItemStack(ChimeraRegistries.DRAGON_EGG_VIAL);
        stack.set(ChimeraRegistries.EXTRACTED_TICK, extractedTick);
        return stack;
    }

    public static int computePotency(ItemStack stack, long currentGameTick) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof DragonVialItem item)) {
            return GraftEntry.MAX_POTENCY;
        }
        if (!item.isDecaying()) {
            return GraftEntry.MAX_POTENCY;
        }
        return potencyFromExtractedTick(stack.get(ChimeraRegistries.EXTRACTED_TICK), currentGameTick);
    }

    /**
     * Dragon Egg potency for a given extraction tick: -5% per full Minecraft day, 25% floor.
     * Shared by the vial itself and by Graft Needles filled from it, so both decay identically.
     */
    public static int potencyFromExtractedTick(Long extracted, long currentGameTick) {
        if (extracted == null || extracted <= 0L || currentGameTick <= extracted) {
            return GraftEntry.MAX_POTENCY;
        }
        long elapsedDays = (currentGameTick - extracted) / TICKS_PER_DAY;
        int loss = (int) Math.min(100L, elapsedDays * DECAY_PER_DAY);
        return Math.max(GraftEntry.MIN_POTENCY, GraftEntry.MAX_POTENCY - loss);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {
        long now = DnaVialItem.clientGameTimeSupplier != null ? DnaVialItem.clientGameTimeSupplier.getAsLong() : 0L;
        int potency = computePotency(stack, now);
        tooltip.accept(Component.literal("Genome: Ender Dragon").withStyle(ChatFormatting.LIGHT_PURPLE));
        if (this.decaying) {
            ChatFormatting col = potency >= 75 ? ChatFormatting.GREEN : (potency >= 50 ? ChatFormatting.YELLOW : ChatFormatting.RED);
            tooltip.accept(Component.literal("Potency: " + potency + "% (Decaying: -5%/day, 25% min)").withStyle(col));
        } else {
            tooltip.accept(Component.literal("Potency: 100% (Stabilized — No Decay)").withStyle(ChatFormatting.AQUA));
        }
        tooltip.accept(Component.literal("Graft at a Chimera Grafting Station (leaves Dirty Vial)").withStyle(ChatFormatting.GRAY));
    }
}
