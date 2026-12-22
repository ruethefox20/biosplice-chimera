package dev.biosplice.chimera.block;

import dev.biosplice.chimera.menu.ChimeraStationMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Static, no-BlockEntity, no-animation Chimera Grafting Station.
 * Right-click opens a stateless {@link ChimeraStationMenu} (like a Crafting Table).
 */
public final class ChimeraStationBlock extends Block {
    private static final Component TITLE = Component.translatable("container.biosplice_chimera.chimera_station");

    public ChimeraStationBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult
    ) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        MenuProvider provider = new SimpleMenuProvider(
                (containerId, playerInv, p) -> new ChimeraStationMenu(
                        containerId,
                        playerInv,
                        ContainerLevelAccess.create(level, pos)
                ),
                TITLE
        );
        player.openMenu(provider);
        return InteractionResult.CONSUME;
    }
}
