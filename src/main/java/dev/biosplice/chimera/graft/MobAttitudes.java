package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/** Which mobs leave a grafted player alone and which ones hunt them. Server only. */
public final class MobAttitudes {
    /** A mob you hurt fights back for this long after your last hit, whatever truce there is. */
    public static final int PROVOKED_TICKS = 600;
    public static final int HUNT_INTERVAL_TICKS = 40;
    public static final double HUNT_RANGE = 16.0;
    /** As long as a Piglin stays angry in vanilla. */
    private static final int PIGLIN_ANGER_TICKS = 600;

    private record Truce(Trait trait, Predicate<Mob> mobs) {
    }

    /** The Wither, a boss, ignores the undead truce. */
    private static final Truce[] TRUCES = {
            new Truce(Trait.UNDEAD_TRUCE, mob -> mob.is(EntityTypeTags.UNDEAD) && !(mob instanceof WitherBoss)),
            new Truce(Trait.ZOMBIFIED_PIGLIN_TRUCE, mob -> mob instanceof ZombifiedPiglin),
    };

    /** Mob -> players it may attack despite a truce, with the game time until which. */
    private static final Map<Mob, Map<UUID, Long>> PROVOKED = new WeakHashMap<>();

    private MobAttitudes() {
    }

    static void init() {
        // Before the damage, because some mobs pick their attacker as target while they are being hurt
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
            if (amount > 0.0f && victim instanceof Mob mob && source.getEntity() instanceof ServerPlayer player) {
                PROVOKED.computeIfAbsent(mob, m -> new HashMap<>())
                        .put(player.getUUID(), player.level().getGameTime() + PROVOKED_TICKS);
            }
            return true;
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> PROVOKED.clear());
    }

    /**
     * True if the mob leaves this player alone because of a graft. A mob the player hurt fights back, but its friends
     * don't join in.
     */
    public static boolean hasTruce(Mob mob, ServerPlayer player) {
        Set<Trait> traits = null;
        for (Truce truce : TRUCES) {
            if (!truce.mobs.test(mob)) {
                continue;
            }
            if (traits == null) {
                traits = ChimeraEffects.traits(ChimeraRegistries.getState(player));
            }
            if (traits.contains(truce.trait)) {
                return !ChimeraGuard.isSuppressed(player) && !isProvoked(mob, player);
            }
        }
        return false;
    }

    private static boolean isProvoked(Mob mob, ServerPlayer player) {
        return player.level().getGameTime() < PROVOKED.getOrDefault(mob, Map.of()).getOrDefault(player.getUUID(), 0L);
    }

    static void tick(ServerPlayer player, Set<Trait> traits, long tick) {
        if (tick % HUNT_INTERVAL_TICKS == 0 && traits.contains(Trait.PIGLIN_HOSTILITY)) {
            angerPiglins(player);
        }
    }

    /** Gold armor doesn't help: the Piglins are angry, as if you had just opened one of their chests. */
    private static void angerPiglins(ServerPlayer player) {
        ServerLevel level = player.level();
        for (Piglin piglin : level.getEntitiesOfClass(Piglin.class, player.getBoundingBox().inflate(HUNT_RANGE), Piglin::isAdult)) {
            if (Sensor.isEntityAttackable(level, piglin, player) && piglin.hasLineOfSight(player)) {
                piglin.getBrain().eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
                piglin.getBrain().setMemoryWithExpiry(MemoryModuleType.ANGRY_AT, player.getUUID(), PIGLIN_ANGER_TICKS);
            }
        }
    }
}
