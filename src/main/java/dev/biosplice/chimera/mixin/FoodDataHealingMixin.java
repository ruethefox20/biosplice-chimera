package dev.biosplice.chimera.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.biosplice.chimera.graft.MobTraits;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Halves natural healing for a Wither Torso, see {@link MobTraits#naturalHealing}. */
@Mixin(FoodData.class)
public abstract class FoodDataHealingMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;heal(F)V"))
    private void biospliceChimera$naturalHealing(ServerPlayer player, float amount, Operation<Void> heal) {
        heal.call(player, MobTraits.naturalHealing(player, amount));
    }
}
