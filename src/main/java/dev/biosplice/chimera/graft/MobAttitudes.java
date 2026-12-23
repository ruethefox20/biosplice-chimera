package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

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
            new Truce(Trait.RAIDER_TRUCE, mob -> mob.is(EntityTypeTags.RAIDERS)),
            // Not the Brutes, which don't care about gold armor either
            new Truce(Trait.PIGLIN_TRUCE, mob -> mob instanceof Piglin),
            new Truce(Trait.CREEPER_TRUCE, mob -> mob instanceof Creeper),
            new Truce(Trait.LLAMA_TRUCE, mob -> mob instanceof Llama),
    };

    /** Mobs without a target go for the player from {@code range} blocks away. */
    private record Hunt(Trait trait, Predicate<Mob> mobs, ToDoubleFunction<Mob> range) {
    }

    private static final Hunt[] HUNTS = {
            // Spiders are peaceful in daylight
            new Hunt(Trait.CONSPICUOUS, mob -> isAlwaysHostile(mob)
                    && !(mob instanceof Spider && mob.getLightLevelDependentMagicValue() >= 0.5f), MobAttitudes::enlargedRange),
            new Hunt(Trait.VILLAGE_ENEMIES_HUNT, mob -> isAlwaysHostile(mob)
                    && (mob.is(EntityTypeTags.ILLAGER) || mob.is(EntityTypeTags.ZOMBIES)), MobAttitudes::enlargedRange),
            new Hunt(Trait.UNDEAD_HUNT, mob -> isAlwaysHostile(mob) && mob.is(EntityTypeTags.UNDEAD), MobAttitudes::enlargedRange),
            new Hunt(Trait.GOLEM_HOSTILITY, mob -> mob instanceof IronGolem, mob -> HUNT_RANGE),
            new Hunt(Trait.NEUTRAL_HOSTILITY, mob -> mob instanceof NeutralMob && !(mob instanceof TamableAnimal pet && pet.isTame()),
                    mob -> HUNT_RANGE),
    };

    /** Times the mob's own follow range. */
    public static final double NOTICE_RANGE_FACTOR = 1.5;
    /** Covers the longest follow range of the mobs concerned (Zombie, 35) times the factor. */
    private static final double SCAN_RADIUS = 56.0;

    /** Mobs that only target a player because of a {@link Hunt}; nothing in vanilla would make them stop. */
    private static final Map<Mob, UUID> HUNTERS = new WeakHashMap<>();
    /** Mob -> players it can't make out at the moment, with the game time until which. Even an attack doesn't help. */
    private static final Map<Mob, Map<UUID, Long>> CONFUSED = new WeakHashMap<>();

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
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            PROVOKED.clear();
            HUNTERS.clear();
            CONFUSED.clear();
        });
    }

    /**
     * True if the mob leaves this player alone because of a graft. A mob the player hurt fights back, but its friends
     * don't join in.
     */
    public static boolean hasTruce(Mob mob, ServerPlayer player) {
        if (isListed(CONFUSED, mob, player)) {
            return true;
        }
        Set<Trait> traits = null;
        for (Truce truce : TRUCES) {
            if (!truce.mobs.test(mob)) {
                continue;
            }
            if (traits == null) {
                traits = ChimeraEffects.traits(ChimeraRegistries.getState(player));
            }
            if (traits.contains(truce.trait)) {
                return !ChimeraGuard.isSuppressed(player) && !isListed(PROVOKED, mob, player);
            }
        }
        return false;
    }

    private static boolean isListed(Map<Mob, Map<UUID, Long>> list, Mob mob, ServerPlayer player) {
        return player.level().getGameTime() < list.getOrDefault(mob, Map.of()).getOrDefault(player.getUUID(), 0L);
    }

    /** The mob loses sight of the player for a while. Bosses don't. */
    static void confuse(Mob mob, ServerPlayer player, int ticks) {
        if (!(mob instanceof WitherBoss) && !(mob instanceof Warden)) {
            CONFUSED.computeIfAbsent(mob, m -> new HashMap<>()).put(player.getUUID(), player.level().getGameTime() + ticks);
            mob.setTarget(null);
        }
    }

    static void tick(ServerPlayer player, Set<Trait> traits, long tick) {
        if (tick % HUNT_INTERVAL_TICKS != 0) {
            return;
        }
        if (traits.contains(Trait.PIGLIN_HOSTILITY)) {
            angerPiglins(player);
        }
        for (Hunt hunt : HUNTS) {
            if (traits.contains(hunt.trait)) {
                hunt(player, hunt);
            }
        }
    }

    /** Hostile whatever happens, not only when provoked. */
    private static boolean isAlwaysHostile(Mob mob) {
        return mob instanceof Enemy && !(mob instanceof NeutralMob);
    }

    private static double enlargedRange(Mob mob) {
        return mob.getAttributeValue(Attributes.FOLLOW_RANGE) * NOTICE_RANGE_FACTOR;
    }

    private static void hunt(ServerPlayer player, Hunt hunt) {
        ServerLevel level = player.level();
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(SCAN_RADIUS),
                m -> m.isAlive() && !m.isNoAi() && m.getTarget() == null && hunt.mobs.test(m))) {
            // The usual rules still apply: line of sight, sneaking, invisibility, Creative, Peaceful
            if (TargetingConditions.forCombat().range(hunt.range.applyAsDouble(mob)).test(level, mob, player)) {
                mob.setTarget(player);
                HUNTERS.put(mob, player.getUUID());
            }
        }
    }

    /** Lets hunters give up once the player is out of range or has lost the graft. */
    static void tickHunters(long tick) {
        if (tick % HUNT_INTERVAL_TICKS != 0 || HUNTERS.isEmpty()) {
            return;
        }
        for (Iterator<Map.Entry<Mob, UUID>> it = HUNTERS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Mob, UUID> e = it.next();
            Mob mob = e.getKey();
            if (!mob.isAlive() || !(mob.getTarget() instanceof ServerPlayer player) || !player.getUUID().equals(e.getValue())) {
                it.remove();
                continue;
            }
            double distance = mob.distanceTo(player);
            if (isAlwaysHostile(mob) && distance <= mob.getAttributeValue(Attributes.FOLLOW_RANGE)) {
                it.remove(); // close enough to be an ordinary target now
            } else if (!isHunted(player, mob, distance)) {
                mob.setTarget(null);
                if (mob instanceof NeutralMob neutral) {
                    neutral.stopBeingAngry(); // golems remember whom they went after
                }
                it.remove();
            }
        }
    }

    private static boolean isHunted(ServerPlayer player, Mob mob, double distance) {
        if (ChimeraGuard.isSuppressed(player)) {
            return false;
        }
        Set<Trait> traits = ChimeraEffects.traits(ChimeraRegistries.getState(player));
        for (Hunt hunt : HUNTS) {
            if (traits.contains(hunt.trait) && hunt.mobs.test(mob) && distance <= hunt.range.applyAsDouble(mob)) {
                return true;
            }
        }
        return false;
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
