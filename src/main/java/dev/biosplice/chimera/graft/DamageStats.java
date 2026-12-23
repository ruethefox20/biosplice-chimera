package dev.biosplice.chimera.graft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Applies the {@link Stat}s that scale one kind of damage. Vanilla has no attributes for these. */
public final class DamageStats {
    private DamageStats() {
    }

    /** Damage of a hit after the grafts of the player who takes it and the player who dealt it. */
    public static float adjust(LivingEntity victim, DamageSource source, float amount) {
        double factor = 1.0;
        if (victim instanceof ServerPlayer player) {
            if (source.is(DamageTypeTags.IS_PROJECTILE)) {
                factor += ChimeraEffects.total(player, Stat.PROJECTILE_DAMAGE);
            }
            if (MobTraits.standsStill(player)) {
                factor += ChimeraEffects.total(player, Stat.STILL_DAMAGE);
            }
            if (source.is(DamageTypeTags.IS_EXPLOSION)) {
                factor += ChimeraEffects.total(player, Stat.EXPLOSION_DAMAGE);
            }
            if (source.is(DamageTypeTags.WITCH_RESISTANT_TO)) {
                factor += ChimeraEffects.total(player, Stat.MAGIC_DAMAGE);
            }
        }
        if (source.getEntity() instanceof ServerPlayer shooter && shooter != victim
                && source.getDirectEntity() != null && source.getDirectEntity().is(EntityTypeTags.ARROWS)) {
            factor *= 1.0 + ChimeraEffects.total(shooter, Stat.ARROW_DAMAGE);
        }
        return factor == 1.0 ? amount : (float) (amount * Math.max(0.0, factor));
    }
}
