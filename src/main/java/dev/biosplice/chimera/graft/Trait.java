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
    SADDLEABLE("Saddle slot"),
    COLD_IMMUNITY("cold immunity"),
    FED_REGENERATION("slow regeneration when fed"),
    /** Head only: active ability on the Head ability key. */
    RAM_CHARGE("Goat Charge"),
    POISON_HIT("poison on hit"),
    WALL_CLIMB("wall climb with both legs"),
    INK_BURST("ink burst when hurt"),
    /** Drawback. */
    CONSPICUOUS("hostile mobs notice you from farther"),
    UNDEAD_TRUCE("undead ignore you"),
    ZOMBIFIED_PIGLIN_TRUCE("Zombified Piglins never gang up on you"),
    HUNGER_HIT("hunger on hit"),
    FIRE_RESISTANCE("Fire Resistance"),
    /** Drawback. Head only, because a helmet protects against it. */
    SUN_BURN("burns in sunlight without a helmet"),
    /** Drawback, although it cuts both ways like for any undead. */
    UNDEAD_HEALING("Instant Health harms you, Harming heals"),
    /** Drawback. */
    WORSE_TRADES("Villagers charge a quarter more");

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
