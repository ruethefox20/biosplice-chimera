package dev.biosplice.chimera.mixin;

import dev.biosplice.chimera.graft.DragonWings;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Records when a firework rocket is actively boosting a gliding entity, so dragon-wing glide caps can switch to the
 * rocket ceiling (see {@link DragonWings#applyGlideCaps}). Vanilla boosting itself is untouched.
 */
@Mixin(FireworkRocketEntity.class)
public abstract class FireworkRocketEntityDragonBoostMixin {
    @Shadow
    private LivingEntity attachedToEntity;

    @Inject(method = "tick", at = @At("HEAD"))
    private void biospliceChimera$markRocketBoost(CallbackInfo ci) {
        if (this.attachedToEntity != null && this.attachedToEntity.isFallFlying()) {
            DragonWings.markRocketBoost(this.attachedToEntity);
        }
    }
}
