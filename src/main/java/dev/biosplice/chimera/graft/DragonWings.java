package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.GraftEntry;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Ender Dragon Torso wings as an elytra-free glider (common code: runs on the client for local-player movement
 * prediction and on the server for validation).
 *
 * <p>Vanilla glide physics ({@code LivingEntity.travelFallFlying}) are reused unchanged. Unpowered, dragon wings are
 * deliberately weaker than an elytra: extra horizontal drag, a 1.0 b/t horizontal cap and a guaranteed minimum sink
 * rate (no sustained altitude). Firework rockets work as they do with an elytra: while a rocket is boosting (plus a
 * short carry window) the cap rises to vanilla's own rocket cruising speed and climbing is allowed. Afterwards any
 * excess speed bleeds off over ~9 ticks instead of snapping. Wearing a real elytra restores full vanilla behaviour.
 */
public final class DragonWings {
    /** Horizontal speed cap in blocks/tick (~20 m/s; a diving elytra exceeds 3 b/t). */
    public static final double MAX_HORIZONTAL_SPEED = 1.0;
    /** Glide always loses at least this much height per tick once past the launch window. */
    public static final double MIN_SINK_SPEED = 0.03;
    /** Extra multiplicative horizontal drag per tick on top of vanilla's 0.99. */
    public static final double EXTRA_HORIZONTAL_DRAG = 0.985;
    /** Ticks after deploying during which climbing is allowed (lets the sprint-jump takeoff carry upward). */
    public static final int CLIMB_GRACE_TICKS = 12;
    /**
     * Horizontal cap while rocket-boosted: vanilla's rocket pushes toward 1.5 b/t along the look vector plus a 0.1
     * nudge, settling at ~1.7 b/t, so rockets feel exactly like elytra flight. Only dive+rocket extremes are trimmed.
     */
    public static final double ROCKET_MAX_HORIZONTAL_SPEED = 1.7;
    /** Ticks after the last rocket boost that still count as boosted (no snap the moment a rocket burns out). */
    public static final int ROCKET_CARRY_TICKS = 10;
    /** Per-tick multiplier bleeding speed above the unpowered cap (1.7 -> 1.0 in ~9 ticks). */
    public static final double OVERSPEED_BLEED = 0.94;

    /** Last game tick a rocket boosted each entity (separate entity objects on client and server, so no clash). */
    private static final Map<LivingEntity, Long> LAST_ROCKET_BOOST = Collections.synchronizedMap(new WeakHashMap<>());

    /** How well a pair of wings carries. {@code rocketSpeed} is the horizontal cap while rocket-boosted. */
    private record Glide(double speed, double sink, int climbTicks, double rocketSpeed) {
    }

    private static final Glide DRAGON =
            new Glide(MAX_HORIZONTAL_SPEED, MIN_SINK_SPEED, CLIMB_GRACE_TICKS, ROCKET_MAX_HORIZONTAL_SPEED);
    /** Phantom Torso: slower, sinks faster, never climbs without a rocket and has no takeoff of its own. */
    private static final Glide PHANTOM = new Glide(0.6, 0.09, 0, 1.0);

    private DragonWings() {
    }

    private static Glide glideOf(LivingEntity entity) {
        return hasTorsoTrait(entity, Trait.DRAGON_WINGS) ? DRAGON : hasTorsoTrait(entity, Trait.WEAK_GLIDE) ? PHANTOM : null;
    }

    /** {@code true} if a graft lets the player glide without an elytra. */
    public static boolean canGlide(LivingEntity entity) {
        return glideOf(entity) != null;
    }

    /** {@code true} for a non-morphed player with an Ender Dragon Torso graft (which carries the wings). */
    public static boolean hasDragonWings(LivingEntity entity) {
        return hasTorsoTrait(entity, Trait.DRAGON_WINGS);
    }

    private static boolean hasTorsoTrait(LivingEntity entity, Trait trait) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        GraftEntry torso = ChimeraRegistries.getState(player).get(BodySlot.TORSO);
        return torso != null && ChimeraEffects.has(BodySlot.TORSO, torso.genome(), trait) && !ChimeraGuard.isSuppressed(player);
    }

    /** {@code true} if any equipped item is a working vanilla glider (e.g. an elytra). */
    public static boolean hasRealGlider(LivingEntity entity) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (LivingEntity.canGlideUsing(entity.getItemBySlot(slot), slot)) {
                return true;
            }
        }
        return false;
    }

    /** Gliding on grafted wings alone (no elytra), i.e. the capped glide applies. */
    public static boolean isWingGliding(LivingEntity entity) {
        return entity.isFallFlying() && !hasRealGlider(entity) && canGlide(entity);
    }

    public static void markRocketBoost(LivingEntity entity) {
        LAST_ROCKET_BOOST.put(entity, entity.level().getGameTime());
    }

    public static boolean isRocketBoosted(LivingEntity entity) {
        Long last = LAST_ROCKET_BOOST.get(entity);
        return last != null && entity.level().getGameTime() - last <= ROCKET_CARRY_TICKS;
    }

    /** Applied right after vanilla's glide movement each tick. */
    public static void applyGlideCaps(LivingEntity entity) {
        if (!isWingGliding(entity)) {
            return;
        }
        Glide glide = glideOf(entity);
        boolean boosted = isRocketBoosted(entity);
        Vec3 v = entity.getDeltaMovement();
        // Extra drag only on the unpowered glide; a rocket behaves exactly as with an elytra
        double drag = boosted ? 1.0 : EXTRA_HORIZONTAL_DRAG;
        double hx = v.x * drag;
        double hz = v.z * drag;
        double horizontal = Math.sqrt(hx * hx + hz * hz);
        double target = horizontal;
        if (boosted && horizontal > glide.rocketSpeed) {
            target = glide.rocketSpeed;
        } else if (!boosted && horizontal > glide.speed) {
            target = Math.max(glide.speed, horizontal * OVERSPEED_BLEED);
        }
        if (target < horizontal) {
            double k = target / horizontal;
            hx *= k;
            hz *= k;
        }
        double vy = v.y;
        if (!boosted && entity.getFallFlyingTicks() > glide.climbTicks && vy > -glide.sink) {
            vy = -glide.sink;
        }
        entity.setDeltaMovement(hx, vy, hz);
    }
}
