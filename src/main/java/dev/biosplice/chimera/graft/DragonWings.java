package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.GraftEntry;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Ender Dragon Torso wings as an elytra-free glider (common code: runs on the client for local-player movement
 * prediction and on the server for validation).
 *
 * <p>Vanilla glide physics ({@code LivingEntity.travelFallFlying}) are reused unchanged; dragon wings are then
 * deliberately weaker than an elytra: extra horizontal drag, a horizontal speed cap, a guaranteed minimum sink rate
 * (no sustained altitude), and no firework boosting. Wearing a real elytra restores full vanilla behaviour.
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

    private DragonWings() {
    }

    /** {@code true} for a non-morphed player with an Ender Dragon Torso graft (which carries the wings). */
    public static boolean hasDragonWings(LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        GraftEntry torso = ChimeraRegistries.getState(player).get(BodySlot.TORSO);
        return torso != null && torso.genome() == Genome.ENDER_DRAGON && !ChimeraGuard.isSuppressed(player);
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

    /** Gliding on dragon wings alone (no elytra), i.e. the capped glide applies. */
    public static boolean isWingGliding(LivingEntity entity) {
        return entity.isFallFlying() && !hasRealGlider(entity) && hasDragonWings(entity);
    }

    /** Applied right after vanilla's glide movement each tick. */
    public static void applyGlideCaps(LivingEntity entity) {
        if (!isWingGliding(entity)) {
            return;
        }
        Vec3 v = entity.getDeltaMovement();
        double hx = v.x * EXTRA_HORIZONTAL_DRAG;
        double hz = v.z * EXTRA_HORIZONTAL_DRAG;
        double horizontal = Math.sqrt(hx * hx + hz * hz);
        if (horizontal > MAX_HORIZONTAL_SPEED) {
            double k = MAX_HORIZONTAL_SPEED / horizontal;
            hx *= k;
            hz *= k;
        }
        double vy = v.y;
        if (entity.getFallFlyingTicks() > CLIMB_GRACE_TICKS && vy > -MIN_SINK_SPEED) {
            vy = -MIN_SINK_SPEED;
        }
        entity.setDeltaMovement(hx, vy, hz);
    }
}
