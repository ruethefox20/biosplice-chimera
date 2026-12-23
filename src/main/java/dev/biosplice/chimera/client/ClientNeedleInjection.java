package dev.biosplice.chimera.client;

import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;

import java.util.HashMap;
import java.util.Map;

/**
 * Transient, client-only Graft Needle injection pulse (same idea as {@link ClientOozeTransition}: staged, timed,
 * never persisted, never touches {@code ChimeraState}). Three stages over the pulse:
 * <ol>
 *   <li>puncture (0-25%): a genome-coloured glow snaps up on the injected limb;</li>
 *   <li>spread (25-70%): the glow holds and ripples into the torso as the graft takes;</li>
 *   <li>settle (70-100%): both fade out, leaving the new graft visible.</li>
 * </ol>
 */
public final class ClientNeedleInjection {
    public record Sample(BodySlot slot, int rgb, float slotGlow, float torsoGlow) {
    }

    private record Active(BodySlot slot, Genome genome, long startMs, long durationMs) {
    }

    private static final Map<Integer, Active> ACTIVE = new HashMap<>();

    private ClientNeedleInjection() {
    }

    public static void start(int entityId, BodySlot slot, Genome genome, int durationTicks) {
        ACTIVE.put(entityId, new Active(slot, genome, System.currentTimeMillis(), Math.max(100L, durationTicks * 50L)));
    }

    /** Current pulse for the entity, or {@code null} when none is playing. */
    public static Sample sample(int entityId) {
        Active a = ACTIVE.get(entityId);
        if (a == null) {
            return null;
        }
        long elapsed = System.currentTimeMillis() - a.startMs();
        if (elapsed >= a.durationMs()) {
            ACTIVE.remove(entityId);
            return null;
        }
        double p = elapsed / (double) a.durationMs();
        double slotGlow;
        double torsoGlow;
        if (p < 0.25) {
            slotGlow = smoothstep(p / 0.25);
            torsoGlow = 0.0;
        } else if (p < 0.70) {
            double s = (p - 0.25) / 0.45;
            slotGlow = 0.85 + 0.15 * Math.cos(s * Math.PI * 4.0); // heartbeat flicker while it takes
            torsoGlow = 0.55 * Math.sin(s * Math.PI);
        } else {
            double s = smoothstep((p - 0.70) / 0.30);
            slotGlow = 0.85 * (1.0 - s);
            torsoGlow = 0.0;
        }
        return new Sample(a.slot(), a.genome().color() & 0xFFFFFF, (float) slotGlow, (float) torsoGlow);
    }

    public static void clear() {
        ACTIVE.clear();
    }

    private static double smoothstep(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return c * c * (3.0 - 2.0 * c);
    }
}
