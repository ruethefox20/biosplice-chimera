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
    CONSPICUOUS("hostile mobs notice you from farther", true),
    UNDEAD_TRUCE("undead ignore you"),
    ZOMBIFIED_PIGLIN_TRUCE("Zombified Piglins never gang up on you"),
    HUNGER_HIT("hunger on hit"),
    FIRE_RESISTANCE("Fire Resistance"),
    /** Head only, because a helmet protects against it. */
    SUN_BURN("burns in sunlight without a helmet", true),
    /** Cuts both ways, like for any undead. */
    UNDEAD_HEALING("Instant Health harms you, Harming heals", true),
    WORSE_TRADES("Villagers charge a quarter more", true),
    SLOWNESS_HIT("slowness on hit"),
    WEAKNESS_HIT("weakness on hit"),
    WITHER_HIT("wither on hit"),
    POISON_IMMUNITY("poison immunity"),
    WITHER_IMMUNITY("wither immunity"),
    SPORE_BURST("poison spores when hurt"),
    PIGLIN_HOSTILITY("Piglins attack you", true),
    WATER_HURTS("water and rain hurt you", true),
    /** This and the other names in capitals are active: they are used with the ability key, see {@link ActiveAbilities}. */
    POTION_THROW("Potion Throw"),
    FANG_ATTACK("Fang Attack"),
    VANISH("Vanish"),
    BETTER_TRADES("Villagers charge a fifth less"),
    VILLAGE_ENEMIES_HUNT("Illagers and zombies notice you from farther", true),
    NIGHT_CLOAK("invisible while sneaking at night"),
    LLAMA_TRUCE("llamas ignore you"),
    HURT_REGENERATION("short regeneration when hurt"),
    RAIDER_TRUCE("raiders ignore you"),
    GOLEM_HOSTILITY("Iron Golems attack you", true),
    NO_TRADES("Villagers refuse to trade with you", true),
    BLINDING_BURST("blinds attackers when hurt"),
    UNDERWATER_DASH("Underwater Dash"),
    DRIES_OUT("dries out on land (Slowness)", true),
    CORAL_GRACE("Dolphin's Grace near coral"),
    PIGLIN_TRUCE("Piglins ignore you"),
    SOUL_FIRE_FEAR("soul fire scares you (Slowness)", true),
    NO_BARTER("Piglins won't barter with you", true),
    LAUNCH_HIT("hits throw the target up"),
    WARPED_FEAR("warped fungus scares you (Slowness)", true),
    NEUTRAL_HOSTILITY("neutral mobs attack you", true),
    COLD_SLOWS("cold slows you", true),
    LAVA_WALK("walk on lava with both legs"),
    ROAR("Roar"),
    SNIFF("Sniff Out Seeds"),
    POLLINATE("helps nearby crops grow"),
    STING_COST("each sting costs you half a heart", true),
    WEAK_GLIDE("weak glide"),
    DEFLECTION("deflects some projectiles"),
    WIND_BURST("Wind Burst"),
    FIREBALL("Fireball"),
    SNEAK_FLOAT("Slow Falling while sneaking"),
    HEAT_HURTS("heat hurts you", true),
    SNOW_TRAIL("leaves a trail of snow"),
    SNOWBALLS("Throw Snowballs"),
    LIGHTNING_MAGNET("lightning seeks you", true),
    IGNITE_HIT("sets targets on fire"),
    CREEPER_TRUCE("Creepers ignore you"),
    CAT_FEAR("cats scare you (Slowness)", true),
    BLAST("Blast"),
    BLAST_COST("the Blast costs you 4 hearts", true),
    LEVITATION_BOLT("Levitation Bolt"),
    SONIC_BOOM("Sonic Boom"),
    DARKNESS("darkness now and then", true),
    WITHER_SKULL("Wither Skull"),
    UNDEAD_HUNT("undead notice you from farther", true),
    HALF_HEALING("natural healing halved", true);

    private final String english;
    private final boolean drawback;

    Trait(String english) {
        this(english, false);
    }

    Trait(String english, boolean drawback) {
        this.english = english;
        this.drawback = drawback;
    }

    public boolean isDrawback() {
        return this.drawback;
    }

    public String translationKey() {
        return "trait.biosplice_chimera." + name().toLowerCase(Locale.ROOT);
    }

    @Override
    public MutableComponent text() {
        return Component.translatableWithFallback(translationKey(), this.english);
    }
}
