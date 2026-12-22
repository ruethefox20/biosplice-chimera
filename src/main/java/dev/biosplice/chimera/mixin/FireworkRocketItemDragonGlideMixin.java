package dev.biosplice.chimera.mixin;

import dev.biosplice.chimera.graft.DragonWings;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Firework rockets don't boost a dragon-wings-only glide (keeps it a glide, not free flight). */
@Mixin(FireworkRocketItem.class)
public abstract class FireworkRocketItemDragonGlideMixin {
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void biospliceChimera$noRocketBoostOnDragonWings(
            Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (DragonWings.isWingGliding(player)) {
            cir.setReturnValue(InteractionResult.PASS);
        }
    }
}
