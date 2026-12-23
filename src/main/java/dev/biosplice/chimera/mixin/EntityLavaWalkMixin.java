package dev.biosplice.chimera.mixin;

import dev.biosplice.chimera.graft.MobTraits;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lava doesn't burn those who stand on it with two Strider Legs. */
@Mixin(Entity.class)
public abstract class EntityLavaWalkMixin {
    @Inject(method = {"lavaIgnite", "lavaHurt"}, at = @At("HEAD"), cancellable = true)
    private void biospliceChimera$walkOnLava(CallbackInfo ci) {
        if ((Object) this instanceof Player player && MobTraits.standsOnLava(player)) {
            ci.cancel();
        }
    }
}
