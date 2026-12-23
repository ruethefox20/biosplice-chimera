package dev.biosplice.chimera.item;

import dev.biosplice.chimera.graft.Genome;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.Arrays;
import java.util.function.Consumer;

/**
 * Right-click field manual listing every Chimera genome organized by category,
 * following BioSplice's {@code LabManualItem} clientOpener pattern (zero-mixin).
 */
public final class ChimeraManualItem extends Item {
    private static final long GENOME_COUNT = Arrays.stream(Genome.values()).filter(Genome::isCraftableGenome).count();

    public static Runnable clientOpener;

    public ChimeraManualItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide() && clientOpener != null) {
            clientOpener.run();
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {
        tooltip.accept(Component.literal("Right-click to browse all " + GENOME_COUNT + " Chimera genomes").withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.literal("Recipes, Head / Legs / Tail effects & categories").withStyle(ChatFormatting.GRAY));
    }
}
