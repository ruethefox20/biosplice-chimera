package dev.biosplice.chimera.mixin;

import dev.biosplice.chimera.graft.MobTraits;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Piglins leave the gold of players they won't barter with, see {@link MobTraits#isRefusedBarter}. */
@Mixin(Piglin.class)
public abstract class PiglinBarterMixin {
    @Inject(method = "pickUpItem", at = @At("HEAD"), cancellable = true)
    private void biospliceChimera$leaveGold(ServerLevel level, ItemEntity item, CallbackInfo ci) {
        if (item.getItem().is(PiglinAi.BARTERING_ITEM) && item.getOwner() instanceof Player player && MobTraits.isRefusedBarter(player)) {
            ci.cancel();
        }
    }
}
