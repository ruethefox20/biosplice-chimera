package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.List;

/** What a grafted player's melee hits do besides damage. Runs on the server, after a hit that dealt damage. */
public final class HitEffects {
    /** @param ticks per grafted limb: both arms make it last twice as long */
    public record Hit(Trait trait, Holder<MobEffect> effect, int ticks) {
    }

    public static final Hit POISON = new Hit(Trait.POISON_HIT, MobEffects.POISON, 60);
    /** Only players have a food bar, so on mobs this does nothing. */
    public static final Hit HUNGER = new Hit(Trait.HUNGER_HIT, MobEffects.HUNGER, 100);
    public static final Hit SLOWNESS = new Hit(Trait.SLOWNESS_HIT, MobEffects.SLOWNESS, 60);
    public static final Hit WEAKNESS = new Hit(Trait.WEAKNESS_HIT, MobEffects.WEAKNESS, 60);
    public static final Hit WITHER = new Hit(Trait.WITHER_HIT, MobEffects.WITHER, 60);

    private static final List<Hit> HITS = List.of(POISON, HUNGER, SLOWNESS, WEAKNESS, WITHER);

    private static final double LAUNCH_SPEED = 0.45;

    /** A bee dies of its sting; this never kills. */
    public static final float STING_COST = 1.0f;

    /** Per limb. */
    public static final int IGNITE_TICKS = 60;

    private HitEffects() {
    }

    static void apply(LivingEntity victim, DamageSource source) {
        // Only the player's own melee hits: not thorns, projectiles or the Goat charge
        if (!(source.getEntity() instanceof ServerPlayer attacker) || attacker == victim || !source.isDirect()
                || !source.is(DamageTypeTags.IS_PLAYER_ATTACK) || ChimeraGuard.isSuppressed(attacker)) {
            return;
        }
        if (ChimeraEffects.count(ChimeraRegistries.getState(attacker), Trait.LAUNCH_HIT) > 0) {
            launch(victim);
        }
        if (ChimeraEffects.count(ChimeraRegistries.getState(attacker), Trait.STING_COST) > 0 && attacker.getHealth() > STING_COST) {
            attacker.hurtServer(attacker.level(), attacker.damageSources().generic(), STING_COST);
        }
        int burning = ChimeraEffects.count(ChimeraRegistries.getState(attacker), Trait.IGNITE_HIT);
        if (burning > 0) {
            victim.igniteForTicks(IGNITE_TICKS * burning);
        }
        for (Hit hit : HITS) {
            int limbs = ChimeraEffects.count(ChimeraRegistries.getState(attacker), hit.trait());
            if (limbs > 0) {
                victim.addEffect(new MobEffectInstance(hit.effect(), hit.ticks() * limbs), attacker);
            }
        }
    }

    /** Up, on top of the usual knockback. Resistance to knockback counts. */
    private static void launch(LivingEntity victim) {
        double speed = LAUNCH_SPEED * (1.0 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        if (speed > 0.0) {
            victim.push(0.0, speed, 0.0);
            victim.syncVelocity = true;
        }
    }
}
