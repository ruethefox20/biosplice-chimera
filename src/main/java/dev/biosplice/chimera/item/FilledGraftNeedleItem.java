package dev.biosplice.chimera.item;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.GraftEntry;
import dev.biosplice.item.DnaVialItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Consumer;

/**
 * A Graft Needle loaded with one genome. Right-click opens a slot picker on yourself; confirming grafts exactly as
 * the Chimera Grafting Station would (via {@code GraftService}) and hands back an empty {@link GraftNeedleItem}.
 *
 * <p>Ender Dragon needles filled from a {@code dragon_egg_vial} carry its {@code extracted_tick}, so their potency
 * keeps decaying at the vial's rate; needles filled from a {@code dragon_breath_vial} have no tick and stay at 100%.
 */
public final class FilledGraftNeedleItem extends Item {
    /** Client hook: opens the slot-picker screen for the given hand (set by the client initializer). */
    public static java.util.function.Consumer<InteractionHand> clientOpener;

    public FilledGraftNeedleItem(Properties properties) {
        super(properties);
    }

    public static ItemStack create(Genome genome, Long dragonExtractedTick) {
        ItemStack stack = new ItemStack(ChimeraRegistries.FILLED_GRAFT_NEEDLE);
        stack.set(ChimeraRegistries.NEEDLE_GENOME, genome);
        if (genome == Genome.ENDER_DRAGON && dragonExtractedTick != null && dragonExtractedTick > 0L) {
            stack.set(ChimeraRegistries.EXTRACTED_TICK, dragonExtractedTick);
        }
        // Tints the needle's fluid layer with the genome's colour (items/filled_graft_needle.json, tint index 1)
        stack.set(DataComponents.CUSTOM_MODEL_DATA,
                new CustomModelData(List.of(), List.of(), List.of(), List.of(genome.color() | 0xFF000000)));
        return stack;
    }

    public static Genome genomeOf(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof FilledGraftNeedleItem)) {
            return null;
        }
        return stack.get(ChimeraRegistries.NEEDLE_GENOME);
    }

    /** Graft potency the needle would inject right now (100 for everything except decaying Dragon Egg loads). */
    public static int potencyOf(ItemStack stack, long gameTime) {
        if (genomeOf(stack) != Genome.ENDER_DRAGON) {
            return GraftEntry.MAX_POTENCY;
        }
        return DragonVialItem.potencyFromExtractedTick(stack.get(ChimeraRegistries.EXTRACTED_TICK), gameTime);
    }

    public static boolean isDecaying(ItemStack stack) {
        return genomeOf(stack) == Genome.ENDER_DRAGON && stack.has(ChimeraRegistries.EXTRACTED_TICK);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (genomeOf(player.getItemInHand(hand)) == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide() && clientOpener != null) {
            clientOpener.accept(hand);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public Component getName(ItemStack stack) {
        Genome genome = genomeOf(stack);
        return genome != null
                ? Component.translatable("item.biosplice_chimera.filled_graft_needle.genome", genome.displayName())
                : super.getName(stack);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {
        Genome genome = genomeOf(stack);
        if (genome == null) {
            tooltip.accept(Component.literal("Empty load (invalid)").withStyle(ChatFormatting.RED));
            return;
        }
        tooltip.accept(Component.literal("Genome: " + genome.displayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        if (genome == Genome.ENDER_DRAGON) {
            if (isDecaying(stack)) {
                long now = DnaVialItem.clientGameTimeSupplier != null ? DnaVialItem.clientGameTimeSupplier.getAsLong() : 0L;
                int potency = potencyOf(stack, now);
                ChatFormatting col = potency >= 75 ? ChatFormatting.GREEN : (potency >= 50 ? ChatFormatting.YELLOW : ChatFormatting.RED);
                tooltip.accept(Component.literal("Potency: " + potency + "% (Decaying: -5%/day, 25% min)").withStyle(col));
            } else {
                tooltip.accept(Component.literal("Potency: 100% (Stabilized — No Decay)").withStyle(ChatFormatting.AQUA));
            }
        }
        tooltip.accept(Component.literal("Right-click to choose a body slot and inject yourself").withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.literal("Same graft as the Chimera Station; the needle is returned").withStyle(ChatFormatting.GRAY));
    }
}
