package dev.biosplice.chimera.mixin;

import dev.biosplice.chimera.graft.MobTraits;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Wall climbing and cold immunity (see {@link MobTraits}); runs on both sides like the vanilla checks it extends. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMobTraitsMixin {
    @Inject(method = "onClimbable", at = @At("RETURN"), cancellable = true)
    private void biospliceChimera$climbWalls(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && (Object) this instanceof Player player && MobTraits.canClimbWalls(player)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "canFreeze", at = @At("RETURN"), cancellable = true)
    private void biospliceChimera$coldImmunity(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && (Object) this instanceof Player player && MobTraits.isColdImmune(player)) {
            cir.setReturnValue(false);
        }
    }
}
