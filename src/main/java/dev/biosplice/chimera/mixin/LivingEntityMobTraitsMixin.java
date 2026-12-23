package dev.biosplice.chimera.mixin;

import dev.biosplice.chimera.graft.DamageStats;
import dev.biosplice.chimera.graft.MobAttitudes;
import dev.biosplice.chimera.graft.MobTraits;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hooks for {@link MobTraits}. Climbing and freezing run on both sides, like the vanilla checks they extend. */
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

    /** Asked for every new target and whenever a mob looks up its current one, so a truce also ends an ongoing chase. */
    @Inject(method = "canAttack", at = @At("RETURN"), cancellable = true)
    private void biospliceChimera$truce(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && target instanceof ServerPlayer player && (Object) this instanceof Mob mob
                && MobAttitudes.hasTruce(mob, player)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isInvertedHealAndHarm", at = @At("RETURN"), cancellable = true)
    private void biospliceChimera$undeadHealing(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && (Object) this instanceof Player player && MobTraits.hasUndeadHealing(player)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "canBeAffected", at = @At("RETURN"), cancellable = true)
    private void biospliceChimera$immunity(MobEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && (Object) this instanceof Player player && MobTraits.isImmuneTo(player, effect.getEffect())) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "canStandOnFluid", at = @At("RETURN"), cancellable = true)
    private void biospliceChimera$walkOnLava(FluidState fluid, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && fluid.is(FluidTags.LAVA) && (Object) this instanceof Player player && MobTraits.canWalkOnLava(player)) {
            cir.setReturnValue(true);
        }
    }

    /** Vanilla gives only Striders a surface to stand on. Which fluid it is for is up to {@code canStandOnFluid}. */
    @Inject(method = "getLiquidCollisionShape", at = @At("RETURN"), cancellable = true)
    private void biospliceChimera$lavaSurface(CallbackInfoReturnable<VoxelShape> cir) {
        if ((Object) this instanceof Player player && MobTraits.canWalkOnLava(player)) {
            cir.setReturnValue(MobTraits.LAVA_SURFACE);
        }
    }

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float biospliceChimera$damageStats(float amount, ServerLevel level, DamageSource source) {
        return DamageStats.adjust((LivingEntity) (Object) this, source, amount);
    }
}
