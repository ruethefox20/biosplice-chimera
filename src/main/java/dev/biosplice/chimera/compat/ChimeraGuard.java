package dev.biosplice.chimera.compat;

import dev.biosplice.chimera.BioSpliceChimeraMod;
import dev.biosplice.chimera.graft.ChimeraEffectHandler;
import dev.biosplice.morph.MorphManager;
import dev.tocraft.walkers.api.PlayerShape;
import dev.tocraft.walkers.api.events.ShapeEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Coordinates Chimera grafts with Walkers shapes and BioSplice full-body morphs.
 * Whenever a player is morphed or undergoing a BioSplice pod sequence, Chimera perks,
 * drawbacks, rejection pulses, and station grafting are cleanly suspended.
 */
public final class ChimeraGuard {
    /** Resolves BioSplice's activeMorph(UUID) (new) / activeMorphId(UUID) (old) once, whichever is present. */
    private static final MorphStateProbe MORPH_PROBE = MorphStateProbe.resolve(MorphManager.class);

    private ChimeraGuard() {
    }

    /** {@code true} while BioSplice reports a completed full-body morph, across old and new BioSplice APIs. */
    public static boolean isMorphActive(UUID uuid) {
        return MORPH_PROBE.isMorphed(uuid);
    }

    /**
     * Returns {@code true} when Chimera effects and grafting must be suspended for {@code player}.
     */
    public static boolean isSuppressed(Player player) {
        if (player == null) {
            return false;
        }
        if (PlayerShape.getCurrentShape(player) != null) {
            return true;
        }
        UUID uuid = player.getUUID();
        return isMorphActive(uuid) || MorphManager.isSubjectActive(uuid);
    }

    /**
     * Registers Walkers' {@link ShapeEvents#SWAP_SHAPE} listener so Chimera attribute modifiers
     * suspend/reapply immediately when morphing or unmorphing.
     */
    public static void init() {
        BioSpliceChimeraMod.LOGGER.info("BioSplice morph-state API: {}", MORPH_PROBE.api());
        registerWalkersSwapHook();

        // TODO(BioSplice integration): Plug directly into a future BioSplice MorphManager unmorph/morph
        // callback here once MorphManager exposes public lifecycle events. Until then, the throttled
        // 15-tick reconciliation check in ChimeraEffectHandler guarantees BioSplice pod transitions
        // are caught cleanly.
    }

    private static void registerWalkersSwapHook() {
        try {
            // ShapeEvents.SWAP_SHAPE has compile-time type dev.tocraft.craftedcore.event.Event<ShapeSwapCallback>.
            // Invoking register(Object) reflectively keeps this prototype compilable even before
            // craftedcore >= 8.3.1 is placed in libs/, while attaching directly at runtime.
            Object swapEvent = ShapeEvents.class.getField("SWAP_SHAPE").get(null);
            Method registerMethod = swapEvent.getClass().getMethod("register", Object.class);
            ShapeEvents.ShapeSwapCallback callback = (ServerPlayer player, LivingEntity toShape) -> {
                if (player != null) {
                    boolean willBeSuppressed = toShape != null
                            || isMorphActive(player.getUUID())
                            || MorphManager.isSubjectActive(player.getUUID());
                    ChimeraEffectHandler.onSuppressionChanged(player, willBeSuppressed);
                }
                return InteractionResult.PASS;
            };
            registerMethod.invoke(swapEvent, callback);
            BioSpliceChimeraMod.LOGGER.info("Hooked Walkers ShapeEvents.SWAP_SHAPE for Chimera morph suppression.");
        } catch (Throwable t) {
            BioSpliceChimeraMod.LOGGER.warn(
                    "Could not register Walkers ShapeEvents.SWAP_SHAPE hook (falling back to 15-tick guard): {}",
                    t.getMessage()
            );
        }
    }
}
