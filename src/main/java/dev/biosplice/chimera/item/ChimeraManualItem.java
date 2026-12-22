package dev.biosplice.chimera.item;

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

import java.util.function.Consumer;

/**
 * Right-click field manual listing all 29 Chimera genomes organized by category,
 * following BioSplice's {@code LabManualItem} clientOpener pattern (zero-mixin).
 */
public final class ChimeraManualItem extends Item {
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
        tooltip.accept(Component.literal("Right-click to browse all 31 Chimera genomes").withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.literal("Recipes, Head / Legs / Tail effects & categories").withStyle(ChatFormatting.GRAY));
    }
}
