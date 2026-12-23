package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** What a hurt player lets out at whoever hurt them, or does for themselves (Torso grafts). Server only. */
public final class HurtBursts {
    public static final double RADIUS = 6.0;
    public static final int COOLDOWN_TICKS = 200;
    public static final int INK_TICKS = 60;
    public static final int SPORE_TICKS = 80;
    /** Blindness means nothing to mobs, so they lose track of the player for that long instead. */
    public static final int BLIND_TICKS = 80;
    public static final int REGENERATION_TICKS = 100;

    private record Burst(Trait trait, ParticleOptions particle, SoundEvent sound, Supplier<List<MobEffectInstance>> effects) {
    }

    private static final List<Burst> BURSTS = List.of(
            new Burst(Trait.INK_BURST, ParticleTypes.GLOW_SQUID_INK, SoundEvents.GLOW_SQUID_SQUIRT, () -> List.of(
                    new MobEffectInstance(MobEffects.BLINDNESS, INK_TICKS),
                    new MobEffectInstance(MobEffects.SLOWNESS, INK_TICKS, 1))),
            new Burst(Trait.SPORE_BURST, ParticleTypes.SPORE_BLOSSOM_AIR, SoundEvents.BOGGED_SHEAR, () -> List.of(
                    new MobEffectInstance(MobEffects.POISON, SPORE_TICKS))),
            new Burst(Trait.BLINDING_BURST, ParticleTypes.SMOKE, SoundEvents.ILLUSIONER_CAST_SPELL, () -> List.of(
                    new MobEffectInstance(MobEffects.BLINDNESS, BLIND_TICKS))));

    private static final Map<UUID, Long> READY_AT = new HashMap<>();

    private HurtBursts() {
    }

    static void init() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> READY_AT.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> READY_AT.clear());
    }

    static void trigger(ServerPlayer player, DamageSource source) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        if (isReady(player, Trait.HURT_REGENERATION, now)) {
            READY_AT.put(player.getUUID(), now + COOLDOWN_TICKS);
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REGENERATION_TICKS));
        }
        if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == player
                || attacker.distanceToSqr(player) > RADIUS * RADIUS
                || attacker instanceof Player other && !player.canHarmPlayer(other)) {
            return;
        }
        for (Burst burst : BURSTS) {
            if (!isReady(player, burst.trait, now)) {
                continue;
            }
            READY_AT.put(player.getUUID(), now + COOLDOWN_TICKS);
            burst.effects.get().forEach(effect -> attacker.addEffect(effect, player));
            if (burst.trait == Trait.BLINDING_BURST && attacker instanceof Mob mob) {
                MobAttitudes.confuse(mob, player, BLIND_TICKS);
            }
            level.sendParticles(burst.particle, player.getX(), player.getY(0.6), player.getZ(), 40, 0.5, 0.5, 0.5, 0.12);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), burst.sound, SoundSource.PLAYERS, 1.0f, 1.0f);
        }
    }

    private static boolean isReady(ServerPlayer player, Trait trait, long now) {
        return ChimeraEffects.count(ChimeraRegistries.getState(player), trait) > 0 && !ChimeraGuard.isSuppressed(player)
                && now >= READY_AT.getOrDefault(player.getUUID(), 0L);
    }
}
