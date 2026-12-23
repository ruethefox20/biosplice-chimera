package dev.biosplice.chimera.graft;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;

/**
 * Behaviours a graft can grant beyond plain attributes. A genome lists them per body row in {@link GenomeDefinitions};
 * the code that runs them asks for the trait, never for a specific genome.
 */
public enum Trait implements GraftEffect {
    WATER_BREATHING("Water Breathing"),
    NIGHT_VISION("Night Vision"),
    ECHOLOCATION("Echolocation"),
    SNEAK_SLOW_FALL("sneak slow-fall"),
    OOZE_BLINDNESS("periodic blindness"),
    DRAGON_WINGS("Dragon glide"),
    DRAGON_BREATH("Dragon Breath"),
    /** Torso only: accepts a Saddle in the Equipment slot. */
    SADDLEABLE("Saddle slot");

    private final String english;

    Trait(String english) {
        this.english = english;
    }

    public String translationKey() {
        return "trait.biosplice_chimera." + name().toLowerCase(Locale.ROOT);
    }

    @Override
    public MutableComponent text() {
        return Component.translatableWithFallback(translationKey(), this.english);
    }
}
