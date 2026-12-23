package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.network.AbilityCooldownPayload;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.GraftEntry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative Ender Dragon active abilities:
 * <ul>
 *   <li><b>Wing takeoff</b> (Torso graft): sprint + jump launches the player upward/forward; the client then deploys
 *       the glide through vanilla's START_FALL_FLYING command (see {@link DragonWings}).</li>
 *   <li><b>Dragon Breath</b> (Head graft + empty main hand): a short channelled cone that sets everything it touches
 *       on fire (vanilla burn damage-over-time, no direct hit, no block ignition), then a 5 s cooldown.
 *       Range and duration scale linearly with the Head graft's potency (25-100%), like the stat bonuses.</li>
 * </ul>
 */
public final class DragonAbilities {
    // --- Takeoff ---
    public static final double TAKEOFF_UP_SPEED = 0.6;       // peaks ~3.4 blocks above a plain jump, wings included
    public static final double TAKEOFF_FORWARD_SPEED = 0.35;
    public static final int TAKEOFF_COOLDOWN_TICKS = 30;     // 1.5 s
    public static final float TAKEOFF_EXHAUSTION = 1.0f;
    public static final int TAKEOFF_MIN_FOOD = 7;            // "food above 6", same threshold as sprinting

    // --- Breath (values at 100% potency) ---
    public static final double BREATH_RANGE = 6.0;
    public static final int BREATH_DURATION_TICKS = 30;      // 1.5 s
    public static final int BREATH_COOLDOWN_TICKS = 100;     // 5 s, starts when the breath ends
    public static final float BREATH_HALF_ANGLE_DEG = 25.0f;
    public static final float BREATH_BURN_SECONDS = 4.0f;
    public static final int BREATH_HIT_INTERVAL_TICKS = 2;

    private static final double COS_HALF_ANGLE = Math.cos(Math.toRadians(BREATH_HALF_ANGLE_DEG));
    private static final double TAN_HALF_ANGLE = Math.tan(Math.toRadians(BREATH_HALF_ANGLE_DEG));
    /** Dragon-breath puffs are large and linger ~2 s, so they're used sparingly and at low power. */
    private static final PowerParticleOption BREATH_PARTICLE = PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 0.4f);

    private record Breath(int totalTicks, double range) {
    }

    private static final Map<UUID, Long> TAKEOFF_READY_AT = new HashMap<>();
    private static final Map<UUID, Long> BREATH_READY_AT = new HashMap<>();
    /** Active breaths: player -> (breath, ticks elapsed). */
    private static final Map<UUID, Breath> ACTIVE_BREATH = new HashMap<>();
    private static final Map<UUID, Integer> BREATH_ELAPSED = new HashMap<>();

    private DragonAbilities() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(DragonAbilities::onServerTick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.getPlayer().getUUID()));
    }

    private static void forget(UUID id) {
        TAKEOFF_READY_AT.remove(id);
        BREATH_READY_AT.remove(id);
        ACTIVE_BREATH.remove(id);
        BREATH_ELAPSED.remove(id);
    }

    // -------------------------------------------------------------------------
    // Takeoff
    // -------------------------------------------------------------------------

    public static void handleTakeoff(ServerPlayer player) {
        if (!DragonWings.hasDragonWings(player) || player.isSpectator() || player.isFallFlying()
                || player.isPassenger() || player.isInWater() || player.getAbilities().flying
                || !player.isSprinting() || player.fallDistance > 1.0) {
            return;
        }
        if (!player.isCreative() && player.getFoodData().getFoodLevel() < TAKEOFF_MIN_FOOD) {
            return;
        }
        long now = player.level().getGameTime();
        if (now < TAKEOFF_READY_AT.getOrDefault(player.getUUID(), 0L)) {
            return;
        }
        TAKEOFF_READY_AT.put(player.getUUID(), now + TAKEOFF_COOLDOWN_TICKS);

        float yawRad = player.getYRot() * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yawRad);
        double fz = Mth.cos(yawRad);
        // The server's own velocity for a player leaves out their running speed; the movement they reported has it
        Vec3 v = player.getKnownMovement();
        player.setDeltaMovement(
                v.x + fx * TAKEOFF_FORWARD_SPEED,
                Math.max(v.y, TAKEOFF_UP_SPEED),
                v.z + fz * TAKEOFF_FORWARD_SPEED);
        player.syncVelocity = true; // players move on their own client, so send it the launch velocity
        player.causeFoodExhaustion(TAKEOFF_EXHAUSTION);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.6f, 1.25f);
    }

    // -------------------------------------------------------------------------
    // Breath
    // -------------------------------------------------------------------------

    /** Head-slot Dragon graft, or {@code null}. */
    public static GraftEntry dragonHead(Player player) {
        GraftEntry head = ChimeraRegistries.getState(player).get(BodySlot.HEAD);
        return head != null && ChimeraEffects.has(BodySlot.HEAD, head.genome(), Trait.DRAGON_BREATH) ? head : null;
    }

    private static boolean canBreathe(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && dragonHead(player) != null
                && player.getMainHandItem().isEmpty() && !ChimeraGuard.isSuppressed(player);
    }

    public static void handleBreath(ServerPlayer player) {
        UUID id = player.getUUID();
        long now = player.level().getGameTime();
        if (!canBreathe(player) || ACTIVE_BREATH.containsKey(id) || now < BREATH_READY_AT.getOrDefault(id, 0L)) {
            return;
        }
        double potency = dragonHead(player).potencyMultiplier();
        int duration = Math.max(1, (int) Math.round(BREATH_DURATION_TICKS * potency));
        double range = BREATH_RANGE * potency;

        ACTIVE_BREATH.put(id, new Breath(duration, range));
        BREATH_ELAPSED.put(id, 0);
        int total = duration + BREATH_COOLDOWN_TICKS;
        BREATH_READY_AT.put(id, now + total);
        ServerPlayNetworking.send(player, new AbilityCooldownPayload(Trait.DRAGON_BREATH, now + total, total));

        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(),
                SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.PLAYERS, 1.0f, 1.15f);
    }

    private static void onServerTick(MinecraftServer server) {
        if (ACTIVE_BREATH.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Breath>> it = ACTIVE_BREATH.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Breath> e = it.next();
            UUID id = e.getKey();
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            int elapsed = BREATH_ELAPSED.getOrDefault(id, 0);
            // Stops early if the graft, empty hand or player goes away; the cooldown already set still applies.
            if (player == null || !canBreathe(player) || elapsed >= e.getValue().totalTicks()) {
                it.remove();
                BREATH_ELAPSED.remove(id);
                continue;
            }
            tickBreath(player, e.getValue().range(), elapsed);
            BREATH_ELAPSED.put(id, elapsed + 1);
        }
    }

    private static void tickBreath(ServerPlayer player, double range, int elapsed) {
        ServerLevel level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();

        // Visual cone, seen by everyone nearby: short-lived flames fill the cone along the look direction, with a
        // sparse sprinkle of magenta dragon-breath puffs (those linger, so roughly one per step every 4th tick).
        int step = 0;
        for (double d = 0.8; d <= range; d += 0.75, step++) {
            Vec3 p = eye.add(look.scale(d));
            double spread = TAN_HALF_ANGLE * d * 0.45;
            level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 2, spread * 0.7, spread * 0.7, spread * 0.7, 0.015);
            if ((step + elapsed) % 4 == 0) {
                level.sendParticles(BREATH_PARTICLE, p.x, p.y, p.z, 1, spread * 0.5, spread * 0.5, spread * 0.5, 0.0);
            }
        }

        if (elapsed % BREATH_HIT_INTERVAL_TICKS != 0) {
            return;
        }
        double radius = range * TAN_HALF_ANGLE + 1.0;
        AABB area = new AABB(eye, eye.add(look.scale(range))).inflate(radius);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area,
                t -> t != player && t.isAlive() && !t.isSpectator())) {
            if (target instanceof Player victim && !player.canHarmPlayer(victim)) {
                continue; // respects server PvP setting and teams
            }
            Vec3 center = target.getBoundingBox().getCenter();
            Vec3 to = center.subtract(eye);
            double dist = to.length();
            if (dist > range + target.getBbWidth() * 0.5 || dist < 1.0e-4) {
                continue;
            }
            if (to.scale(1.0 / dist).dot(look) < COS_HALF_ANGLE) {
                continue;
            }
            if (level.clip(new ClipContext(eye, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
                    .getType() != HitResult.Type.MISS) {
                continue; // no breathing through walls
            }
            // Damage-over-time only: vanilla burning (1 dmg/s) refreshed while the target stays in the cone.
            target.igniteForSeconds(BREATH_BURN_SECONDS);
        }
    }
}
