package dev.biosplice.chimera.item;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.ChimeraEffectHandler;
import dev.biosplice.chimera.state.ChimeraState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
 * Creative-menu-exclusive utility vial that completely purges Dark Ooze Corruption (0%)
 * and clears any Dark Ooze slot overwrites. Uncraftable in survival.
 */
public final class DarkOozeCleanserItem extends Item {
    public DarkOozeCleanserItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            ChimeraState state = ChimeraRegistries.getState(serverPlayer);
            boolean hasOozeSlot = state.grafts().values().stream()
                    .anyMatch(e -> !e.genome().isCraftableGenome());
            if (state.corruption() <= 0 && !hasOozeSlot) {
                serverPlayer.sendOverlayMessage(
                        Component.literal("No Dark Ooze Corruption to purge.").withStyle(ChatFormatting.GRAY)
                );
                return InteractionResult.SUCCESS;
            }
            ChimeraEffectHandler.purgeDarkOozeCorruption(serverPlayer);
            if (!serverPlayer.isCreative()) {
                serverPlayer.getItemInHand(hand).shrink(1);
            }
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
        tooltip.accept(Component.literal("Creative Exclusive — Uncraftable").withStyle(ChatFormatting.GOLD));
        tooltip.accept(Component.literal("Right-click to purge all Dark Ooze Corruption").withStyle(ChatFormatting.AQUA));
    }
}
