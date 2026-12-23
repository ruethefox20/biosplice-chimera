package dev.biosplice.chimera.mixin;

import dev.biosplice.chimera.graft.MobTraits;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets a Breeze Head send some projectiles back, the way the Breeze itself does with all of them. */
@Mixin(Entity.class)
public abstract class EntityDeflectionMixin {
    @Inject(method = "deflection", at = @At("RETURN"), cancellable = true)
    private void biospliceChimera$deflect(Projectile projectile, CallbackInfoReturnable<ProjectileDeflection> cir) {
        if (cir.getReturnValue() == ProjectileDeflection.NONE && (Object) this instanceof ServerPlayer player
                && MobTraits.deflects(player, projectile)) {
            cir.setReturnValue(ProjectileDeflection.REVERSE);
        }
    }
}
