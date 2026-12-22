package dev.biosplice.chimera.client;

import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.OozeVariant;

import java.util.HashMap;
import java.util.Map;

/**
 * Transient, client-only 3-stage animation state for Dark Ooze &amp; White Ooze morph transitions.
 * Never persisted and never mutates {@code ChimeraState} corruption values.
 */
public final class ClientOozeTransition {
    public record Sample(
            int visualCorruption,
            int bonusAlpha,
            float anatomyScale,
            float poseIntensity,
            Genome targetGenome,
            OozeVariant variant,
            boolean active
    ) {
    }

    private record Active(boolean receding, long startMs, long durationMs, Genome targetGenome, OozeVariant variant) {
    }

    private static final Map<Integer, Active> ACTIVE = new HashMap<>();

    private ClientOozeTransition() {
    }

    public static void start(int entityId, boolean receding, int durationTicks, Genome targetGenome, OozeVariant variant) {
        long durationMs = Math.max(100L, durationTicks * 50L);
        OozeVariant resolved = (variant != null) ? variant : OozeVariant.DARK;
        ACTIVE.put(entityId, new Active(receding, System.currentTimeMillis(), durationMs, targetGenome, resolved));
    }

    public static boolean isActive(int entityId) {
        Active a = ACTIVE.get(entityId);
        if (a == null) {
            return false;
        }
        if (System.currentTimeMillis() - a.startMs() >= a.durationMs()) {
            ACTIVE.remove(entityId);
            return false;
        }
        return true;
    }

    public static Sample sample(int entityId, int realCorruption) {
        return sample(entityId, realCorruption, OozeVariant.DARK);
    }

    public static Sample sample(int entityId, int realCorruption, OozeVariant defaultVariant) {
        OozeVariant fallback = (defaultVariant != null) ? defaultVariant : OozeVariant.DARK;
        Active a = ACTIVE.get(entityId);
        if (a == null) {
            return new Sample(realCorruption, 0, 0f, 0f, null, fallback, false);
        }
        long elapsed = System.currentTimeMillis() - a.startMs();
        if (elapsed >= a.durationMs()) {
            ACTIVE.remove(entityId);
            return new Sample(realCorruption, 0, 0f, 0f, null, fallback, false);
        }

        double p = Math.max(0.0, Math.min(1.0, elapsed / (double) a.durationMs()));

        if (a.receding()) {
            // Unmorph-out (1.5s): smoothly recede from 100% full shell back to realCorruption
            double eased = smoothstep(p);
            int visual = clamp100((int) Math.round(100.0 + (realCorruption - 100.0) * eased));
            int bonusAlpha = (int) Math.round(35.0 * (1.0 - eased));
            float pose = (float) (0.55 * (1.0 - eased));
            return new Sample(visual, bonusAlpha, 0f, pose, null, a.variant(), true);
        }

        // Morph-in (2.5s): 3 distinct visual stages matching BioSplice's staged pacing feel
        double visualD;
        double anatomyScale;
        double pose;
        if (p < 0.30) {
            double s = smoothstep(p / 0.30);
            double start = Math.min(realCorruption, 55);
            visualD = start + (Math.max(55.0, realCorruption) - start) * s;
            anatomyScale = 0.0;
            pose = 0.35 * s;
        } else if (p < 0.75) {
            double s = smoothstep((p - 0.30) / 0.45);
            double base = Math.max(55.0, realCorruption);
            visualD = base + (Math.max(95.0, realCorruption) - base) * s;
            anatomyScale = 0.85 * s;
            pose = 0.35 + 0.65 * s;
        } else {
            double s = smoothstep((p - 0.75) / 0.25);
            visualD = Math.max(95.0, realCorruption) + (100.0 - Math.max(95.0, realCorruption)) * s;
            anatomyScale = 0.85 + 0.15 * s;
            pose = 1.0;
        }

        return new Sample(
                clamp100((int) Math.round(visualD)),
                (int) Math.round(35.0 * p),
                (float) anatomyScale,
                (float) pose,
                a.targetGenome(),
                a.variant(),
                true
        );
    }

    public static void clear() {
        ACTIVE.clear();
    }

    private static double smoothstep(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return c * c * (3.0 - 2.0 * c);
    }

    private static int clamp100(int v) {
        return Math.max(0, Math.min(100, v));
    }
}
