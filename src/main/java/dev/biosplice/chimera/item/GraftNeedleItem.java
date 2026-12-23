package dev.biosplice.chimera.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * Empty, reusable Graft Needle. Shapeless-craft it with a graftable DNA vial to get a {@link FilledGraftNeedleItem};
 * injecting hands the empty needle back.
 */
public final class GraftNeedleItem extends Item {
    public GraftNeedleItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {
        tooltip.accept(Component.literal("Craft with a DNA Vial or Dragon Vial to load it").withStyle(ChatFormatting.AQUA));
        tooltip.accept(Component.literal("(leaves a Dirty Vial; the needle is reusable)").withStyle(ChatFormatting.GRAY));
    }
}
