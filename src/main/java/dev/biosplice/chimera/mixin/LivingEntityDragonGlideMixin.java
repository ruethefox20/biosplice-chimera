package dev.biosplice.chimera.mixin;

import dev.biosplice.chimera.graft.DragonWings;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets an Ender Dragon Torso graft glide like an elytra without an elytra item (see {@link DragonWings}).
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDragonGlideMixin extends Entity {
    @Shadow
    protected int fallFlyTicks;

    @Shadow
    protected abstract boolean canGlide();

    private LivingEntityDragonGlideMixin(EntityType<?> type, Level level) {
        super(type, level);
    }

    /** Vanilla requires an equipped glider item; dragon wings count as one (same air/passenger/levitation rules). */
    @Inject(method = "canGlide", at = @At("RETURN"), cancellable = true)
    private void biospliceChimera$dragonWingsCanGlide(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            return;
        }
        LivingEntity self = (LivingEntity) (Object) this;
        if (!self.onGround() && !self.isPassenger() && !self.hasEffect(MobEffects.LEVITATION)
                && DragonWings.hasDragonWings(self)) {
            cir.setReturnValue(true);
        }
    }

    /**
     * Vanilla's updateFallFlying damages a randomly chosen equipped glider every 20 ticks via
     * {@code Util.getRandom(list)}, which throws on the empty list a wings-only glider has. For wings-only gliders,
     * run the same logic minus the durability step.
     */
    @Inject(method = "updateFallFlying", at = @At("HEAD"), cancellable = true)
    private void biospliceChimera$wingsOnlyUpdateFallFlying(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (DragonWings.hasRealGlider(self) || !DragonWings.hasDragonWings(self)) {
            return;
        }
        ci.cancel();
        self.checkFallDistanceAccumulation();
        if (self.level().isClientSide()) {
            return;
        }
        if (!this.canGlide()) {
            this.setSharedFlag(7, false);
            return;
        }
        int ticks = this.fallFlyTicks + 1;
        if (ticks % 10 == 0) {
            self.gameEvent(GameEvent.ELYTRA_GLIDE);
        }
    }

    @Inject(method = "travelFallFlying", at = @At("TAIL"))
    private void biospliceChimera$dragonWingGlideCaps(Vec3 input, CallbackInfo ci) {
        DragonWings.applyGlideCaps((LivingEntity) (Object) this);
    }
}
