package dev.biosplice.chimera.graft;

import net.minecraft.network.chat.MutableComponent;

/** One thing a graft does to its host: an attribute change ({@link ChimeraEffects.Mod}) or a behaviour ({@link Trait}). */
public sealed interface GraftEffect permits ChimeraEffects.Mod, Trait {
    /** Short player-facing phrase, e.g. "+1 heart". */
    MutableComponent text();
}
