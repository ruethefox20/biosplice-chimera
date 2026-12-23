package dev.biosplice.chimera.graft;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** The skull a Wither Head shoots: hurts and withers what it hits, and leaves blocks alone. Clients see a vanilla one. */
final class GraftSkull extends WitherSkull {
    private static final float DAMAGE = 8.0f;
    private static final int WITHER_TICKS = 200;

    private final float power;

    GraftSkull(ServerPlayer owner, float power) {
        super(owner.level(), owner, owner.getLookAngle());
        this.power = power;
        setPos(owner.getEyePosition().add(owner.getLookAngle()).subtract(0.0, getBbHeight() / 2.0, 0.0));
    }

    @Override
    protected void onHit(HitResult hit) {
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (hit instanceof EntityHitResult entityHit) {
            onHitEntity(entityHit);
        }
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0.0, 0.0, 0.0, 0.0);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE,
                SoundSource.PLAYERS, 0.6f, 1.2f);
        discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        Entity target = hit.getEntity();
        if (getOwner() instanceof LivingEntity owner && level() instanceof ServerLevel level
                && target.hurtServer(level, damageSources().witherSkull(this, owner), DAMAGE * this.power)
                && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.WITHER, WITHER_TICKS), owner);
        }
    }

    /** Loaded from disk it would be a vanilla skull, which can break blocks. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
