package dev.biosplice.chimera.graft;

import java.util.EnumMap;
import java.util.Map;

import static dev.biosplice.chimera.graft.GenomeDefinition.Row.ARM;
import static dev.biosplice.chimera.graft.GenomeDefinition.Row.HEAD;
import static dev.biosplice.chimera.graft.GenomeDefinition.Row.LEG;
import static dev.biosplice.chimera.graft.GenomeDefinition.Row.TAIL;
import static dev.biosplice.chimera.graft.GenomeDefinition.Row.TORSO;
import static dev.biosplice.chimera.graft.Stat.ARMOR;
import static dev.biosplice.chimera.graft.Stat.ATTACK_DAMAGE;
import static dev.biosplice.chimera.graft.Stat.ATTACK_DAMAGE_PERCENT;
import static dev.biosplice.chimera.graft.Stat.ATTACK_KB;
import static dev.biosplice.chimera.graft.Stat.ATTACK_SPEED;
import static dev.biosplice.chimera.graft.Stat.BLOCK_REACH;
import static dev.biosplice.chimera.graft.Stat.BURN_TIME;
import static dev.biosplice.chimera.graft.Stat.FALL_DAMAGE;
import static dev.biosplice.chimera.graft.Stat.GRAVITY;
import static dev.biosplice.chimera.graft.Stat.JUMP;
import static dev.biosplice.chimera.graft.Stat.KB_RESIST;
import static dev.biosplice.chimera.graft.Stat.LAND_SPEED;
import static dev.biosplice.chimera.graft.Stat.MAX_HEALTH;
import static dev.biosplice.chimera.graft.Stat.MINE_SPEED;
import static dev.biosplice.chimera.graft.Stat.MOVE_SPEED;
import static dev.biosplice.chimera.graft.Stat.OXYGEN;
import static dev.biosplice.chimera.graft.Stat.REACH;
import static dev.biosplice.chimera.graft.Stat.SAFE_FALL;
import static dev.biosplice.chimera.graft.Stat.SNEAK_SPEED;
import static dev.biosplice.chimera.graft.Stat.STEP_HEIGHT;
import static dev.biosplice.chimera.graft.Stat.SUBMERGED_MINING;
import static dev.biosplice.chimera.graft.Stat.SWIM;
import static dev.biosplice.chimera.graft.Stat.TERRAIN_SPEED;
import static dev.biosplice.chimera.graft.Stat.TOUGHNESS;
import static dev.biosplice.chimera.graft.Stat.SNOW_SPEED;
import static dev.biosplice.chimera.graft.Stat.SAND_SPEED;
import static dev.biosplice.chimera.graft.Stat.PROJECTILE_DAMAGE;
import static dev.biosplice.chimera.graft.Stat.ARROW_DAMAGE;
import static dev.biosplice.chimera.graft.Stat.MAGIC_DAMAGE;
import static dev.biosplice.chimera.graft.Stat.BODY_SIZE;
import static dev.biosplice.chimera.graft.Stat.OVERWORLD_DAMAGE;
import static dev.biosplice.chimera.graft.Stat.OXIDIZED_SPEED;
import static dev.biosplice.chimera.graft.Stat.BLAST_KB_RESIST;
import static dev.biosplice.chimera.graft.Stat.BOUNCE;
import static dev.biosplice.chimera.graft.Stat.GRIP;
import static dev.biosplice.chimera.graft.Stat.EXPLOSION_DAMAGE;
import static dev.biosplice.chimera.graft.Stat.NIGHT_ATTACK_SPEED;
import static dev.biosplice.chimera.graft.Stat.DAYLIGHT_SPEED;
import static dev.biosplice.chimera.graft.Stat.SNEAK_ARMOR;
import static dev.biosplice.chimera.graft.Stat.STILL_DAMAGE;
import static dev.biosplice.chimera.graft.Trait.COLD_IMMUNITY;
import static dev.biosplice.chimera.graft.Trait.CONSPICUOUS;
import static dev.biosplice.chimera.graft.Trait.DRAGON_BREATH;
import static dev.biosplice.chimera.graft.Trait.DRAGON_WINGS;
import static dev.biosplice.chimera.graft.Trait.ECHOLOCATION;
import static dev.biosplice.chimera.graft.Trait.FED_REGENERATION;
import static dev.biosplice.chimera.graft.Trait.FIRE_RESISTANCE;
import static dev.biosplice.chimera.graft.Trait.HUNGER_HIT;
import static dev.biosplice.chimera.graft.Trait.INK_BURST;
import static dev.biosplice.chimera.graft.Trait.NIGHT_VISION;
import static dev.biosplice.chimera.graft.Trait.OOZE_BLINDNESS;
import static dev.biosplice.chimera.graft.Trait.POISON_HIT;
import static dev.biosplice.chimera.graft.Trait.RAM_CHARGE;
import static dev.biosplice.chimera.graft.Trait.SADDLEABLE;
import static dev.biosplice.chimera.graft.Trait.SNEAK_SLOW_FALL;
import static dev.biosplice.chimera.graft.Trait.SUN_BURN;
import static dev.biosplice.chimera.graft.Trait.UNDEAD_HEALING;
import static dev.biosplice.chimera.graft.Trait.UNDEAD_TRUCE;
import static dev.biosplice.chimera.graft.Trait.WALL_CLIMB;
import static dev.biosplice.chimera.graft.Trait.WATER_BREATHING;
import static dev.biosplice.chimera.graft.Trait.WORSE_TRADES;
import static dev.biosplice.chimera.graft.Trait.ZOMBIFIED_PIGLIN_TRUCE;
import static dev.biosplice.chimera.graft.Trait.SLOWNESS_HIT;
import static dev.biosplice.chimera.graft.Trait.WEAKNESS_HIT;
import static dev.biosplice.chimera.graft.Trait.WITHER_HIT;
import static dev.biosplice.chimera.graft.Trait.POISON_IMMUNITY;
import static dev.biosplice.chimera.graft.Trait.WITHER_IMMUNITY;
import static dev.biosplice.chimera.graft.Trait.SPORE_BURST;
import static dev.biosplice.chimera.graft.Trait.PIGLIN_HOSTILITY;
import static dev.biosplice.chimera.graft.Trait.WATER_HURTS;
import static dev.biosplice.chimera.graft.Trait.POTION_THROW;
import static dev.biosplice.chimera.graft.Trait.FANG_ATTACK;
import static dev.biosplice.chimera.graft.Trait.VANISH;
import static dev.biosplice.chimera.graft.Trait.BETTER_TRADES;
import static dev.biosplice.chimera.graft.Trait.VILLAGE_ENEMIES_HUNT;
import static dev.biosplice.chimera.graft.Trait.NIGHT_CLOAK;
import static dev.biosplice.chimera.graft.Trait.LLAMA_TRUCE;
import static dev.biosplice.chimera.graft.Trait.HURT_REGENERATION;
import static dev.biosplice.chimera.graft.Trait.RAIDER_TRUCE;
import static dev.biosplice.chimera.graft.Trait.GOLEM_HOSTILITY;
import static dev.biosplice.chimera.graft.Trait.NO_TRADES;
import static dev.biosplice.chimera.graft.Trait.BLINDING_BURST;
import static dev.biosplice.chimera.graft.Trait.UNDERWATER_DASH;
import static dev.biosplice.chimera.graft.Trait.DRIES_OUT;
import static dev.biosplice.chimera.graft.Trait.CORAL_GRACE;
import static dev.biosplice.chimera.graft.Trait.PIGLIN_TRUCE;
import static dev.biosplice.chimera.graft.Trait.SOUL_FIRE_FEAR;
import static dev.biosplice.chimera.graft.Trait.NO_BARTER;
import static dev.biosplice.chimera.graft.Trait.LAUNCH_HIT;
import static dev.biosplice.chimera.graft.Trait.WARPED_FEAR;
import static dev.biosplice.chimera.graft.Trait.NEUTRAL_HOSTILITY;
import static dev.biosplice.chimera.graft.Trait.COLD_SLOWS;
import static dev.biosplice.chimera.graft.Trait.LAVA_WALK;
import static dev.biosplice.chimera.graft.Trait.ROAR;
import static dev.biosplice.chimera.graft.Trait.SNIFF;
import static dev.biosplice.chimera.graft.Trait.POLLINATE;
import static dev.biosplice.chimera.graft.Trait.STING_COST;
import static dev.biosplice.chimera.graft.Trait.WEAK_GLIDE;
import static dev.biosplice.chimera.graft.Trait.DEFLECTION;
import static dev.biosplice.chimera.graft.Trait.WIND_BURST;
import static dev.biosplice.chimera.graft.Trait.FIREBALL;
import static dev.biosplice.chimera.graft.Trait.SNEAK_FLOAT;
import static dev.biosplice.chimera.graft.Trait.HEAT_HURTS;
import static dev.biosplice.chimera.graft.Trait.SNOW_TRAIL;
import static dev.biosplice.chimera.graft.Trait.SNOWBALLS;
import static dev.biosplice.chimera.graft.Trait.LIGHTNING_MAGNET;
import static dev.biosplice.chimera.graft.Trait.IGNITE_HIT;
import static dev.biosplice.chimera.graft.Trait.CREEPER_TRUCE;
import static dev.biosplice.chimera.graft.Trait.CAT_FEAR;
import static dev.biosplice.chimera.graft.Trait.BLAST;
import static dev.biosplice.chimera.graft.Trait.BLAST_COST;
import static dev.biosplice.chimera.graft.Trait.LEVITATION_BOLT;
import static dev.biosplice.chimera.graft.Trait.SONIC_BOOM;
import static dev.biosplice.chimera.graft.Trait.DARKNESS;
import static dev.biosplice.chimera.graft.Trait.WITHER_SKULL;
import static dev.biosplice.chimera.graft.Trait.UNDEAD_HUNT;
import static dev.biosplice.chimera.graft.Trait.HALF_HEALING;

/**
 * The effect table: what every genome does, one entry each. Arm and leg values are per limb.
 *
 * <p>Adding a genome: append a constant to {@link Genome} (never reorder or rename, saves store the name), add its entry
 * here, and bake its model in {@code VanillaMobPartCache}. Leave out rows the mob has no body part for. The original
 * genomes keep their hand-written text; for new ones use {@code row(...)} without text so wording always matches the numbers.
 */
public final class GenomeDefinitions {
    private static final Map<Genome, GenomeDefinition> BY_GENOME = new EnumMap<>(Genome.class);

    private GenomeDefinitions() {
    }

    public static GenomeDefinition get(Genome genome) {
        return BY_GENOME.get(genome);
    }

    private static void define(Genome genome, GenomeDefinition.Builder builder) {
        if (BY_GENOME.put(genome, builder.build()) != null) {
            throw new IllegalStateException("Genome defined twice: " + genome);
        }
    }

    static {
        define(Genome.AXOLOTL, GenomeDefinition.builder(0xFFD81B60)
                .head("Water Breathing + Night Vision", OXYGEN.of(1.0), WATER_BREATHING, NIGHT_VISION)
                .torso("+1.5 oxygen, +15% swim efficiency", OXYGEN.of(1.5), SWIM.of(0.15))
                .arm("+35% underwater mining, +6% break speed", SUBMERGED_MINING.of(0.35), MINE_SPEED.of(0.06))
                .leg("Swim boost (50% per leg, stacks)", SWIM.of(0.165))
                .tail("Swim speed boost (stacks)", SWIM.of(0.33)));
        define(Genome.BAT, GenomeDefinition.builder(0xFF3B2854)
                .head("Echolocation: nearby mobs glow briefly", ECHOLOCATION)
                .torso("-25% fall dmg, -10% gravity", FALL_DAMAGE.of(-0.25), GRAVITY.of(-0.1))
                .arm("+0.35 reach, +5% atk speed (per arm)", REACH.of(0.35), ATTACK_SPEED.of(0.05))
                .leg("-25% fall dmg/leg, sneak slow-fall", FALL_DAMAGE.of(-0.25), SAFE_FALL.of(1.5), SNEAK_SLOW_FALL)
                .tail("Slow-fall assist (stacks)", GRAVITY.of(-0.2), FALL_DAMAGE.of(-0.25)));
        define(Genome.FROG, GenomeDefinition.builder(0xFF3D7522)
                .head("Small jump-height boost", JUMP.of(0.05))
                .torso("+1.5 oxygen, +15% swim efficiency", OXYGEN.of(1.5), SWIM.of(0.15))
                .arm("+35% underwater mining, +6% break speed", SUBMERGED_MINING.of(0.35), MINE_SPEED.of(0.06))
                .leg("Jump boost (50% per leg, stacks)", JUMP.of(0.06))
                .tail("Swim speed boost (stacks)", SWIM.of(0.25)));
        define(Genome.PARROT, GenomeDefinition.builder(0xFFFFCA28)
                .head("Fall-damage immunity", FALL_DAMAGE.of(-1.0))
                .torso("-25% fall dmg, -10% gravity", FALL_DAMAGE.of(-0.25), GRAVITY.of(-0.1))
                .arm("+0.35 reach, +5% atk speed (per arm)", REACH.of(0.35), ATTACK_SPEED.of(0.05))
                .leg("+5% speed, +2 safe fall (per leg)", MOVE_SPEED.of(0.05), SAFE_FALL.of(2.0))
                .tail("-25% gravity, +3 safe fall (stacks)", GRAVITY.of(-0.25), SAFE_FALL.of(3.0)));
        define(Genome.CAT, GenomeDefinition.builder(0xFFFFE4B5)
                .head("Night Vision + longer attack reach", REACH.of(0.5), NIGHT_VISION)
                .torso("+1 max heart, +6% move speed", MAX_HEALTH.of(2.0), MOVE_SPEED.of(0.06))
                .arm("+6% atk speed, +knockback (per arm)", ATTACK_SPEED.of(0.06), ATTACK_KB.of(0.25))
                .leg("+6% speed, faster sneak (per leg)", MOVE_SPEED.of(0.06), SNEAK_SPEED.of(0.125))
                .tail("+6 safe fall, -50% fall dmg", SAFE_FALL.of(6.0), FALL_DAMAGE.of(-0.5)));
        define(Genome.WOLF, GenomeDefinition.builder(0xFFD0D8E2)
                .head("+2 melee attack damage", ATTACK_DAMAGE.of(2.0))
                .torso("+1 max heart, +6% move speed", MAX_HEALTH.of(2.0), MOVE_SPEED.of(0.06))
                .arm("+1 melee dmg, +6% atk speed (per arm)", ATTACK_DAMAGE.of(1.0), ATTACK_SPEED.of(0.06))
                .leg("+7.5% speed, +0.2 step (per leg)", MOVE_SPEED.of(0.075), STEP_HEIGHT.of(0.2))
                .tail("+10% atk speed, +30% KB resist", ATTACK_SPEED.of(0.1), KB_RESIST.of(0.3)));
        define(Genome.GUARDIAN, GenomeDefinition.builder(0xFFE87A38)
                .head("Faster underwater mining + oxygen", SUBMERGED_MINING.of(0.6), OXYGEN.of(1.0))
                .torso("+3 armor, +1 toughness", ARMOR.of(3.0), TOUGHNESS.of(1.0))
                .arm("+1 armor, +0.75 melee dmg (per arm)", ARMOR.of(1.0), ATTACK_DAMAGE.of(0.75))
                .leg("+1.5 armor, +12% KB resist (per leg)", ARMOR.of(1.5), KB_RESIST.of(0.125))
                .tail("Swim speed + 2 armor (stacks)", SWIM.of(0.33), ARMOR.of(2.0)));
        define(Genome.ALLAY, GenomeDefinition.builder(0xFFCCF7FF)
                .head("-75% fall dmg, +0.5 reach", FALL_DAMAGE.of(-0.75), REACH.of(0.5))
                .torso("-25% fall dmg, -10% gravity", FALL_DAMAGE.of(-0.25), GRAVITY.of(-0.1))
                .arm("+0.35 reach, +5% atk speed (per arm)", REACH.of(0.35), ATTACK_SPEED.of(0.05))
                .leg("+5% speed, +2 safe fall (per leg)", MOVE_SPEED.of(0.05), SAFE_FALL.of(2.0))
                .tail("-25% gravity, +3 safe fall", GRAVITY.of(-0.25), SAFE_FALL.of(3.0)));
        define(Genome.DOLPHIN, GenomeDefinition.builder(0xFFC8DCEB)
                .head("+2 oxygen, faster underwater mining", OXYGEN.of(2.0), SUBMERGED_MINING.of(0.4))
                .torso("+1.5 oxygen, +15% swim efficiency", OXYGEN.of(1.5), SWIM.of(0.15))
                .arm("+35% underwater mining, +6% break speed", SUBMERGED_MINING.of(0.35), MINE_SPEED.of(0.06))
                .leg("Fast swim boost (50% per leg)", SWIM.of(0.225))
                .tail("Fast swim speed boost (stacks)", SWIM.of(0.45)));
        define(Genome.DONKEY, GenomeDefinition.builder(0xFF4A433D)
                .head("+0.4 step height", STEP_HEIGHT.of(0.4))
                .torso("+1 max heart, +6% move speed", MAX_HEALTH.of(2.0), MOVE_SPEED.of(0.06), SADDLEABLE)
                .arm("+6% atk speed, +knockback (per arm)", ATTACK_SPEED.of(0.06), ATTACK_KB.of(0.25))
                .leg("+6% speed, jump boost (per leg)", MOVE_SPEED.of(0.06), JUMP.of(0.03))
                .tail("+6% move speed, +3 safe fall (stacks)", SAFE_FALL.of(3.0), MOVE_SPEED.of(0.06)));
        define(Genome.CAMEL, GenomeDefinition.builder(0xFF8C6239)
                .head("+0.6 step height", STEP_HEIGHT.of(0.6))
                .torso("+1 max heart, +6% move speed", MAX_HEALTH.of(2.0), MOVE_SPEED.of(0.06), SADDLEABLE)
                .arm("+6% atk speed, +knockback (per arm)", ATTACK_SPEED.of(0.06), ATTACK_KB.of(0.25))
                .leg("+6% speed, jump boost (per leg)", MOVE_SPEED.of(0.06), JUMP.of(0.03))
                .tail("+6% move speed, +3 safe fall (stacks)", SAFE_FALL.of(3.0), MOVE_SPEED.of(0.06)));
        define(Genome.LLAMA, GenomeDefinition.builder(0xFF7D5A44)
                .head("+0.4 step height", STEP_HEIGHT.of(0.4))
                .torso("+1 max heart, +6% move speed", MAX_HEALTH.of(2.0), MOVE_SPEED.of(0.06))
                .arm("+6% atk speed, +knockback (per arm)", ATTACK_SPEED.of(0.06), ATTACK_KB.of(0.25))
                .leg("+6% speed, jump boost (per leg)", MOVE_SPEED.of(0.06), JUMP.of(0.03))
                .tail("+6% move speed, +3 safe fall (stacks)", SAFE_FALL.of(3.0), MOVE_SPEED.of(0.06)));
        define(Genome.ELDER_GUARDIAN, GenomeDefinition.builder(0xFF467378)
                .head("+3 toughness, underwater mining + O2", TOUGHNESS.of(3.0), OXYGEN.of(1.5), SUBMERGED_MINING.of(0.6))
                .torso("+4 armor, +2 toughness", ARMOR.of(4.0), TOUGHNESS.of(2.0))
                .arm("+1.5 armor, underwater mining (per arm)", ARMOR.of(1.5), SUBMERGED_MINING.of(0.3))
                .leg("+2 armor, +12% KB resist (per leg)", ARMOR.of(2.0), KB_RESIST.of(0.125))
                .tail("+3 armor, swim speed", ARMOR.of(3.0), SWIM.of(0.33)));
        define(Genome.VEX, GenomeDefinition.builder(0xFFA8D8F0)
                .head("+12% attack speed, +0.5 reach", ATTACK_SPEED.of(0.12), REACH.of(0.5))
                .torso("+0.5 heart, +6% speed, faster sneak", MAX_HEALTH.of(1.0), MOVE_SPEED.of(0.06), SNEAK_SPEED.of(0.15))
                .arm("+1 melee dmg, +6% atk speed (per arm)", ATTACK_DAMAGE.of(1.0), ATTACK_SPEED.of(0.06))
                .leg("+5% speed, faster sneak (per leg)", SNEAK_SPEED.of(0.125), MOVE_SPEED.of(0.05))
                .tail("+1.5 dmg, -35% fall, -15% gravity", ATTACK_DAMAGE.of(1.5), FALL_DAMAGE.of(-0.35), GRAVITY.of(-0.15)));
        define(Genome.ENDERMITE, GenomeDefinition.builder(0xFFA84AC9)
                .head("+12% attack speed, +0.5 reach", ATTACK_SPEED.of(0.12), REACH.of(0.5))
                .torso("+0.5 heart, +6% speed, faster sneak", MAX_HEALTH.of(1.0), MOVE_SPEED.of(0.06), SNEAK_SPEED.of(0.15))
                .arm("+1 melee dmg, +6% atk speed (per arm)", ATTACK_DAMAGE.of(1.0), ATTACK_SPEED.of(0.06))
                .leg("+5% speed, faster sneak (per leg)", SNEAK_SPEED.of(0.125), MOVE_SPEED.of(0.05))
                .tail("+1.5 dmg, -35% fall dmg", ATTACK_DAMAGE.of(1.5), FALL_DAMAGE.of(-0.35)));
        define(Genome.POLAR_BEAR, GenomeDefinition.builder(0xFFB8C7D6)
                .head("+1 max heart", MAX_HEALTH.of(2.0))
                .torso("+2 max hearts, +20% KB resist", MAX_HEALTH.of(4.0), KB_RESIST.of(0.2))
                .arm("+1.5 melee dmg, +knockback (per arm)", ATTACK_DAMAGE.of(1.5), ATTACK_KB.of(0.3))
                .leg("+12% KB resist, terrain speed (per leg)", KB_RESIST.of(0.125), TERRAIN_SPEED.of(0.1))
                .tail("+2.5 melee dmg, +1 max heart", ATTACK_DAMAGE.of(2.5), MAX_HEALTH.of(2.0)));
        define(Genome.PANDA, GenomeDefinition.builder(0xFF242629)
                .head("+1 max heart", MAX_HEALTH.of(2.0))
                .torso("+2 max hearts, +20% KB resist", MAX_HEALTH.of(4.0), KB_RESIST.of(0.2))
                .arm("+1 melee dmg, +knockback (per arm)", ATTACK_DAMAGE.of(1.0), ATTACK_KB.of(0.3))
                .leg("+12% KB resist, terrain speed (per leg)", KB_RESIST.of(0.125), TERRAIN_SPEED.of(0.1))
                .tail("+1.5 melee dmg, +1 max heart", ATTACK_DAMAGE.of(1.5), MAX_HEALTH.of(2.0)));
        define(Genome.CHICKEN, GenomeDefinition.builder(0xFFD93838)
                .head("-75% fall dmg, +0.5 reach", FALL_DAMAGE.of(-0.75), REACH.of(0.5))
                .torso("-25% fall dmg, -10% gravity", FALL_DAMAGE.of(-0.25), GRAVITY.of(-0.1))
                .arm("+0.35 reach, +5% atk speed (per arm)", REACH.of(0.35), ATTACK_SPEED.of(0.05))
                .leg("+5% speed, +2 safe fall (per leg)", MOVE_SPEED.of(0.05), SAFE_FALL.of(2.0))
                .tail("-25% gravity, +3 safe fall", GRAVITY.of(-0.25), SAFE_FALL.of(3.0)));
        define(Genome.BLAZE, GenomeDefinition.builder(0xFFE84A1C)
                .head("-75% fall dmg, shorter burn", FALL_DAMAGE.of(-0.75), BURN_TIME.of(-0.6))
                .torso("-25% fall dmg, -40% burn time", FALL_DAMAGE.of(-0.25), BURN_TIME.of(-0.4))
                .arm("+1 melee dmg, +5% atk speed (per arm)", ATTACK_DAMAGE.of(1.0), ATTACK_SPEED.of(0.05))
                .leg("+5% speed, +2 safe fall (per leg)", MOVE_SPEED.of(0.05), SAFE_FALL.of(2.0))
                .tail("-25% gravity, +3 safe fall, +1.5 dmg", GRAVITY.of(-0.25), SAFE_FALL.of(3.0), ATTACK_DAMAGE.of(1.5)));
        define(Genome.SQUID, GenomeDefinition.builder(0xFF6B8BA8)
                .head("+2 oxygen, faster underwater mining", OXYGEN.of(2.0), SUBMERGED_MINING.of(0.4))
                .torso("+1.5 oxygen, +15% swim efficiency", OXYGEN.of(1.5), SWIM.of(0.15))
                .arm("+35% underwater mining, +6% break speed", SUBMERGED_MINING.of(0.35), MINE_SPEED.of(0.06))
                .leg("Swim boost (50% per leg)", SWIM.of(0.175))
                .tail("Swim speed boost (stacks)", SWIM.of(0.35)));
        define(Genome.SALMON, GenomeDefinition.builder(0xFF8FA39E)
                .head("+2 oxygen, faster underwater mining", OXYGEN.of(2.0), SUBMERGED_MINING.of(0.4))
                .torso("+1.5 oxygen, +15% swim efficiency", OXYGEN.of(1.5), SWIM.of(0.15))
                .arm("+35% underwater mining, +6% break speed", SUBMERGED_MINING.of(0.35), MINE_SPEED.of(0.06))
                .leg("Swim boost (50% per leg)", SWIM.of(0.175))
                .tail("Swim speed boost (stacks)", SWIM.of(0.35)));
        define(Genome.PUFFERFISH, GenomeDefinition.builder(0xFFFFF3C4)
                .head("+2 oxygen, faster underwater mining", OXYGEN.of(2.0), SUBMERGED_MINING.of(0.4))
                .torso("+1.5 oxygen, +15% swim efficiency", OXYGEN.of(1.5), SWIM.of(0.15))
                .arm("+35% underwater mining, +6% break speed", SUBMERGED_MINING.of(0.35), MINE_SPEED.of(0.06))
                .leg("Swim boost + spiny armor (per leg)", SWIM.of(0.175), ARMOR.of(0.75))
                .tail("Swim speed boost (stacks)", SWIM.of(0.35)));
        define(Genome.HORSE, GenomeDefinition.builder(0xFF3B2314)
                .head("+0.4 step height", STEP_HEIGHT.of(0.4))
                .torso("+1 max heart, +6% move speed", MAX_HEALTH.of(2.0), MOVE_SPEED.of(0.06), SADDLEABLE)
                .arm("+6% atk speed, +knockback (per arm)", ATTACK_SPEED.of(0.06), ATTACK_KB.of(0.25))
                .leg("+8% speed, strong jump (per leg)", MOVE_SPEED.of(0.08), JUMP.of(0.045))
                .tail("+6% move speed, +3 safe fall (stacks)", SAFE_FALL.of(3.0), MOVE_SPEED.of(0.06)));
        define(Genome.RABBIT, GenomeDefinition.builder(0xFFF5F2EB)
                .head("+0.4 step, jump boost", STEP_HEIGHT.of(0.4), JUMP.of(0.05))
                .torso("+1 max heart, +6% move speed", MAX_HEALTH.of(2.0), MOVE_SPEED.of(0.06))
                .arm("+6% atk speed, +knockback (per arm)", ATTACK_SPEED.of(0.06), ATTACK_KB.of(0.25))
                .leg("+6% speed, high jump (per leg)", MOVE_SPEED.of(0.06), JUMP.of(0.05))
                .tail("+6% move speed, +3 safe fall (stacks)", SAFE_FALL.of(3.0), MOVE_SPEED.of(0.06)));
        define(Genome.ARMADILLO, GenomeDefinition.builder(0xFFD9A78B)
                .head("+2 armor toughness", TOUGHNESS.of(2.0))
                .torso("+3 armor, +1 toughness", ARMOR.of(3.0), TOUGHNESS.of(1.0))
                .arm("+1 armor, +0.75 melee dmg (per arm)", ARMOR.of(1.0), ATTACK_DAMAGE.of(0.75))
                .leg("+1.5 armor, +12% KB resist (per leg)", ARMOR.of(1.5), KB_RESIST.of(0.125))
                .tail("+2 armor, +25% KB resist", ARMOR.of(2.0), KB_RESIST.of(0.25)));
        define(Genome.SPIDER, GenomeDefinition.builder(0xFFB81D24)
                .head("+12% attack speed, +0.5 reach", ATTACK_SPEED.of(0.12), REACH.of(0.5))
                .torso("+0.5 heart, +6% speed, faster sneak", MAX_HEALTH.of(1.0), MOVE_SPEED.of(0.06), SNEAK_SPEED.of(0.15))
                .arm("+1 melee dmg, +6% atk speed (per arm)", ATTACK_DAMAGE.of(1.0), ATTACK_SPEED.of(0.06))
                .leg("+5% speed, sneak, +0.25 step (per leg)", SNEAK_SPEED.of(0.125), MOVE_SPEED.of(0.05), STEP_HEIGHT.of(0.25))
                .tail("+1.5 dmg, -35% fall dmg", ATTACK_DAMAGE.of(1.5), FALL_DAMAGE.of(-0.35)));
        define(Genome.COW, GenomeDefinition.builder(0xFFE6DEC8)
                .head("+1 max heart", MAX_HEALTH.of(2.0))
                .torso("+2 max hearts, +20% KB resist", MAX_HEALTH.of(4.0), KB_RESIST.of(0.2))
                .arm("+1 melee dmg, +knockback (per arm)", ATTACK_DAMAGE.of(1.0), ATTACK_KB.of(0.3))
                .leg("+12% KB resist, terrain speed (per leg)", KB_RESIST.of(0.125), TERRAIN_SPEED.of(0.1))
                .tail("+1.5 melee dmg, +1 max heart", ATTACK_DAMAGE.of(1.5), MAX_HEALTH.of(2.0)));
        define(Genome.SLIME, GenomeDefinition.builder(0xFFA8F08A)
                .head("+1 max heart, -60% fall dmg", MAX_HEALTH.of(2.0), FALL_DAMAGE.of(-0.6))
                .torso("+1 heart, -40% fall damage", MAX_HEALTH.of(2.0), FALL_DAMAGE.of(-0.4))
                .arm("+1 melee dmg, +knockback (per arm)", ATTACK_DAMAGE.of(1.0), ATTACK_KB.of(0.3))
                .leg("+12% KB resist, jump, +2 safe fall (per leg)", KB_RESIST.of(0.125), JUMP.of(0.05), SAFE_FALL.of(2.0))
                .tail("+1.5 melee dmg, +1 max heart", ATTACK_DAMAGE.of(1.5), MAX_HEALTH.of(2.0)));
        define(Genome.ENDERMAN, GenomeDefinition.builder(0xFF1B1624)
                .head("+1.5 block & attack reach", REACH.of(1.5), BLOCK_REACH.of(1.5))
                .torso("+1 max heart, +0.5 attack reach", MAX_HEALTH.of(2.0), REACH.of(0.5))
                .arm("+0.75 block & attack reach (per arm)", BLOCK_REACH.of(0.75), REACH.of(0.75))
                .leg("+6% speed, +0.25 step (per leg)", MOVE_SPEED.of(0.06), STEP_HEIGHT.of(0.25))
                .tail("+2 melee dmg, +1 reach (stacks)", ATTACK_DAMAGE.of(2.0), REACH.of(1.0)));
        define(Genome.FOX, GenomeDefinition.builder(0xFFF5F2EB)
                .head("+0.4 step height", STEP_HEIGHT.of(0.4))
                .torso("+1 max heart, +6% move speed", MAX_HEALTH.of(2.0), MOVE_SPEED.of(0.06))
                .arm("+6% atk speed, +knockback (per arm)", ATTACK_SPEED.of(0.06), ATTACK_KB.of(0.25))
                .leg("+6% speed, jump boost (per leg)", MOVE_SPEED.of(0.06), JUMP.of(0.03))
                .tail("+6% move speed, +3 safe fall (stacks)", SAFE_FALL.of(3.0), MOVE_SPEED.of(0.06)));
        define(Genome.PIG, GenomeDefinition.builder(0xFFD9788A)
                .head("+1 max heart", MAX_HEALTH.of(2.0))
                .torso("+2 max hearts, +20% KB resist", MAX_HEALTH.of(4.0), KB_RESIST.of(0.2), SADDLEABLE)
                .arm("+1 melee dmg, +knockback (per arm)", ATTACK_DAMAGE.of(1.0), ATTACK_KB.of(0.3))
                .leg("+12% KB resist, terrain speed (per leg)", KB_RESIST.of(0.125), TERRAIN_SPEED.of(0.1))
                .tail("+1.5 melee dmg, +1 max heart", ATTACK_DAMAGE.of(1.5), MAX_HEALTH.of(2.0)));
        define(Genome.ENDER_DRAGON, GenomeDefinition.builder(0xFFD946EF)
                .head("+1.5 reach, +2 toughness, Night Vision", REACH.of(1.5), TOUGHNESS.of(2.0), NIGHT_VISION, DRAGON_BREATH)
                .torso("+4 armor, +2 hearts, -35% fall, -15% gravity", ARMOR.of(4.0), MAX_HEALTH.of(4.0), FALL_DAMAGE.of(-0.35), GRAVITY.of(-0.15), DRAGON_WINGS)
                .arm("+2 dmg, +0.5 KB, +8% atk speed (per arm)", ATTACK_DAMAGE.of(2.0), ATTACK_KB.of(0.5), ATTACK_SPEED.of(0.08))
                .leg("+8% speed, +jump, +3 safe fall (per leg)", MOVE_SPEED.of(0.08), JUMP.of(0.06), SAFE_FALL.of(3.0))
                .tail("+2.5 dmg, +35% KB resist, +1 reach", ATTACK_DAMAGE.of(2.5), KB_RESIST.of(0.35), REACH.of(1.0)));
        define(Genome.DARK_OOZE, GenomeDefinition.builder(0xFF7B2CBF)
                .head("Corrupted: -1 max heart, periodic blindness", MAX_HEALTH.of(-2.0), OOZE_BLINDNESS)
                .torso("Corrupted: -1 heart, -10% knockback resist", MAX_HEALTH.of(-2.0), KB_RESIST.of(-0.1))
                .arm("Corrupted: -6% dmg & attack speed (per arm)", ATTACK_DAMAGE_PERCENT.of(-0.06), ATTACK_SPEED.of(-0.06))
                .leg("Corrupted: -5% move speed (per leg)", MOVE_SPEED.of(-0.05))
                .tail("Corrupted: -10% melee dmg & attack speed", ATTACK_DAMAGE_PERCENT.of(-0.1), ATTACK_SPEED.of(-0.1)));
        define(Genome.WHITE_OOZE, GenomeDefinition.builder(0xFFB8C4D8)
                .head("Corrupted: -1 max heart, periodic blindness", MAX_HEALTH.of(-2.0), OOZE_BLINDNESS)
                .torso("Corrupted: -1 heart, -10% knockback resist", MAX_HEALTH.of(-2.0), KB_RESIST.of(-0.1))
                .arm("Corrupted: -6% dmg & attack speed (per arm)", ATTACK_DAMAGE_PERCENT.of(-0.06), ATTACK_SPEED.of(-0.06))
                .leg("Corrupted: -5% move speed (per leg)", MOVE_SPEED.of(-0.05))
                .tail("Corrupted: -10% melee dmg & attack speed", ATTACK_DAMAGE_PERCENT.of(-0.1), ATTACK_SPEED.of(-0.1)));

        // --- All-mob expansion, batch 1. From here on every row has a benefit first and a drawback last. ---
        define(Genome.MULE, GenomeDefinition.builder(0xFF3B2A20)
                .row(HEAD, STEP_HEIGHT.of(0.4), ATTACK_SPEED.of(-0.05))
                .row(TORSO, MAX_HEALTH.of(4.0), SADDLEABLE, MOVE_SPEED.of(-0.04))
                .row(ARM, ATTACK_KB.of(0.4), ATTACK_SPEED.of(-0.04))
                .row(LEG, MOVE_SPEED.of(0.05), JUMP.of(-0.02))
                .row(TAIL, SAFE_FALL.of(3.0), MOVE_SPEED.of(-0.03)));
        define(Genome.TRADER_LLAMA, GenomeDefinition.builder(0xFFE0B04A)
                .row(HEAD, STEP_HEIGHT.of(0.4), REACH.of(-0.25))
                .row(TORSO, MAX_HEALTH.of(2.0), MOVE_SPEED.of(-0.04))
                .row(ARM, ATTACK_KB.of(0.3), ATTACK_SPEED.of(-0.04))
                .row(LEG, MOVE_SPEED.of(0.06), SAFE_FALL.of(-0.5))
                .row(TAIL, SAFE_FALL.of(3.0), ATTACK_SPEED.of(-0.03)));
        define(Genome.OCELOT, GenomeDefinition.builder(0xFF6B4A1E)
                .row(HEAD, NIGHT_VISION, MAX_HEALTH.of(-2.0))
                .row(TORSO, MOVE_SPEED.of(0.08), MAX_HEALTH.of(-2.0))
                .row(ARM, ATTACK_SPEED.of(0.08), ATTACK_DAMAGE.of(-0.25))
                .row(LEG, MOVE_SPEED.of(0.07), KB_RESIST.of(-0.05))
                .row(TAIL, FALL_DAMAGE.of(-0.5), ATTACK_DAMAGE_PERCENT.of(-0.05)));
        define(Genome.SHEEP, GenomeDefinition.builder(0xFFD8B8A6)
                .row(HEAD, COLD_IMMUNITY, REACH.of(-0.25))
                .row(TORSO, MAX_HEALTH.of(4.0), COLD_IMMUNITY, BURN_TIME.of(0.5))
                .row(ARM, ATTACK_KB.of(0.3), ATTACK_DAMAGE.of(-0.25))
                .row(LEG, TERRAIN_SPEED.of(0.1), MOVE_SPEED.of(-0.02))
                .row(TAIL, SAFE_FALL.of(2.0), BURN_TIME.of(0.15)));
        define(Genome.MOOSHROOM, GenomeDefinition.builder(0xFFF2EDE6)
                .row(HEAD, MAX_HEALTH.of(2.0), ATTACK_SPEED.of(-0.05))
                .row(TORSO, FED_REGENERATION, MOVE_SPEED.of(-0.06))
                .row(ARM, ATTACK_DAMAGE.of(0.75), ATTACK_SPEED.of(-0.04))
                .row(LEG, KB_RESIST.of(0.1), MOVE_SPEED.of(-0.03))
                .row(TAIL, MAX_HEALTH.of(2.0), MOVE_SPEED.of(-0.03)));
        define(Genome.GOAT, GenomeDefinition.builder(0xFF8A7B68)
                .row(HEAD, RAM_CHARGE, MAX_HEALTH.of(-2.0))
                .row(TORSO, KB_RESIST.of(0.15), MAX_HEALTH.of(-1.0))
                .row(ARM, ATTACK_KB.of(0.5), ATTACK_SPEED.of(-0.04))
                .row(LEG, JUMP.of(0.06), SAFE_FALL.of(2.0), MOVE_SPEED.of(-0.02))
                .row(TAIL, FALL_DAMAGE.of(-0.2), MOVE_SPEED.of(-0.03)));
        define(Genome.CAVE_SPIDER, GenomeDefinition.builder(0xFFB81D24)
                .row(HEAD, NIGHT_VISION, MAX_HEALTH.of(-2.0))
                .row(TORSO, SNEAK_SPEED.of(0.15), MAX_HEALTH.of(-2.0))
                .row(ARM, POISON_HIT, ATTACK_DAMAGE.of(-0.25))
                .row(LEG, WALL_CLIMB, MAX_HEALTH.of(-1.0))
                .row(TAIL, ATTACK_DAMAGE.of(1.0), MAX_HEALTH.of(-1.0)));
        define(Genome.GLOW_SQUID, GenomeDefinition.builder(0xFFA8FFE8)
                .row(HEAD, WATER_BREATHING, CONSPICUOUS)
                .row(TORSO, INK_BURST, LAND_SPEED.of(-0.04))
                .row(ARM, SUBMERGED_MINING.of(0.35), ATTACK_DAMAGE.of(-0.25))
                .row(LEG, SWIM.of(0.17), LAND_SPEED.of(-0.02))
                .row(TAIL, SWIM.of(0.35), LAND_SPEED.of(-0.03)));

        // --- Batch 2: zombies. No Tail row: Station and Graft Needle don't offer that slot for them. ---
        define(Genome.ZOMBIE, GenomeDefinition.builder(0xFF2F8F8F)
                .row(HEAD, UNDEAD_TRUCE, SUN_BURN)
                .row(TORSO, MAX_HEALTH.of(6.0), UNDEAD_HEALING)
                .row(ARM, ATTACK_DAMAGE.of(1.0), ATTACK_SPEED.of(-0.05))
                .row(LEG, KB_RESIST.of(0.12), MOVE_SPEED.of(-0.03)));
        define(Genome.HUSK, GenomeDefinition.builder(0xFF7A6242)
                .row(HEAD, UNDEAD_TRUCE, MOVE_SPEED.of(-0.05))
                .row(TORSO, MAX_HEALTH.of(4.0), BURN_TIME.of(-0.3), UNDEAD_HEALING)
                .row(ARM, ATTACK_DAMAGE.of(0.5), HUNGER_HIT, ATTACK_SPEED.of(-0.05))
                .row(LEG, TERRAIN_SPEED.of(0.1), MOVE_SPEED.of(-0.03)));
        define(Genome.DROWNED, GenomeDefinition.builder(0xFF8FF1D7)
                .row(HEAD, WATER_BREATHING, SUN_BURN)
                .row(TORSO, SWIM.of(0.15), LAND_SPEED.of(-0.04))
                .row(ARM, SUBMERGED_MINING.of(0.35), ATTACK_SPEED.of(-0.04))
                .row(LEG, SWIM.of(0.17), LAND_SPEED.of(-0.03)));
        define(Genome.ZOMBIE_VILLAGER, GenomeDefinition.builder(0xFF6B4A3A)
                .row(HEAD, UNDEAD_TRUCE, WORSE_TRADES)
                .row(TORSO, MAX_HEALTH.of(4.0), UNDEAD_HEALING)
                .row(ARM, ATTACK_DAMAGE.of(0.75), ATTACK_SPEED.of(-0.04))
                .row(LEG, KB_RESIST.of(0.08), MOVE_SPEED.of(-0.02)));
        define(Genome.ZOMBIFIED_PIGLIN, GenomeDefinition.builder(0xFF6E8F4E)
                .row(HEAD, ZOMBIFIED_PIGLIN_TRUCE, MOVE_SPEED.of(-0.05))
                .row(TORSO, FIRE_RESISTANCE, MAX_HEALTH.of(-2.0))
                .row(ARM, ATTACK_DAMAGE.of(1.0), ATTACK_SPEED.of(-0.04))
                .row(LEG, MOVE_SPEED.of(0.04), BURN_TIME.of(-0.1), KB_RESIST.of(-0.05)));
        define(Genome.GIANT, GenomeDefinition.builder(0xFF2F6F8F)
                .row(HEAD, REACH.of(1.0), ATTACK_SPEED.of(-0.1))
                .row(TORSO, MAX_HEALTH.of(10.0), MOVE_SPEED.of(-0.1))
                .row(ARM, ATTACK_DAMAGE.of(1.5), REACH.of(0.5), ATTACK_SPEED.of(-0.08))
                .row(LEG, STEP_HEIGHT.of(0.4), MOVE_SPEED.of(-0.05)));

        // --- Batch 3: skeletons and undead mounts ---
        define(Genome.SKELETON, GenomeDefinition.builder(0xFF8E8E8E)
                .row(HEAD, UNDEAD_TRUCE, SUN_BURN)
                .row(TORSO, PROJECTILE_DAMAGE.of(-0.2), MAX_HEALTH.of(-4.0))
                .row(ARM, ARROW_DAMAGE.of(0.15), ATTACK_DAMAGE.of(-0.4))
                .row(LEG, MOVE_SPEED.of(0.04), MAX_HEALTH.of(-1.0)));
        define(Genome.STRAY, GenomeDefinition.builder(0xFF4E6670)
                .row(HEAD, COLD_IMMUNITY, SUN_BURN)
                .row(TORSO, PROJECTILE_DAMAGE.of(-0.2), BURN_TIME.of(0.4))
                .row(ARM, SLOWNESS_HIT, ATTACK_DAMAGE.of(-0.25))
                .row(LEG, MOVE_SPEED.of(0.04), SNOW_SPEED.of(0.04), MAX_HEALTH.of(-1.0)));
        define(Genome.BOGGED, GenomeDefinition.builder(0xFF7A4A3A)
                .row(HEAD, POISON_IMMUNITY, SUN_BURN)
                .row(TORSO, SPORE_BURST, MAX_HEALTH.of(-4.0))
                .row(ARM, POISON_HIT, ATTACK_DAMAGE.of(-0.25))
                .row(LEG, TERRAIN_SPEED.of(0.1), MAX_HEALTH.of(-1.0)));
        define(Genome.PARCHED, GenomeDefinition.builder(0xFF8C6E42)
                .row(HEAD, BURN_TIME.of(-0.3), MAX_HEALTH.of(-2.0))
                .row(TORSO, PROJECTILE_DAMAGE.of(-0.2), WATER_HURTS)
                .row(ARM, WEAKNESS_HIT, ATTACK_DAMAGE.of(-0.25))
                .row(LEG, SAND_SPEED.of(0.04), MAX_HEALTH.of(-1.0)));
        define(Genome.WITHER_SKELETON, GenomeDefinition.builder(0xFF2B2B30)
                .row(HEAD, WITHER_IMMUNITY, PIGLIN_HOSTILITY)
                .row(TORSO, FIRE_RESISTANCE, MAX_HEALTH.of(-4.0))
                .row(ARM, WITHER_HIT, ATTACK_SPEED.of(-0.05))
                .row(LEG, MOVE_SPEED.of(0.04), STEP_HEIGHT.of(0.2), MAX_HEALTH.of(-1.0)));
        define(Genome.SKELETON_HORSE, GenomeDefinition.builder(0xFF8B8B7E)
                .row(HEAD, UNDEAD_TRUCE, MAX_HEALTH.of(-2.0))
                .row(TORSO, WATER_BREATHING, SADDLEABLE, MAX_HEALTH.of(-3.0))
                .row(ARM, ATTACK_KB.of(0.3), ATTACK_DAMAGE.of(-0.25))
                .row(LEG, MOVE_SPEED.of(0.08), MAX_HEALTH.of(-1.0))
                .row(TAIL, SAFE_FALL.of(3.0), KB_RESIST.of(-0.05)));
        define(Genome.ZOMBIE_HORSE, GenomeDefinition.builder(0xFF3B5E3E)
                .row(HEAD, UNDEAD_TRUCE, SUN_BURN)
                .row(TORSO, MAX_HEALTH.of(5.0), SADDLEABLE, UNDEAD_HEALING)
                .row(ARM, ATTACK_KB.of(0.3), ATTACK_SPEED.of(-0.04))
                .row(LEG, JUMP.of(0.05), MOVE_SPEED.of(-0.02))
                .row(TAIL, KB_RESIST.of(0.15), MOVE_SPEED.of(-0.03)));
        define(Genome.CAMEL_HUSK, GenomeDefinition.builder(0xFF75603A)
                .row(HEAD, STEP_HEIGHT.of(0.6), MOVE_SPEED.of(-0.05))
                .row(TORSO, MAX_HEALTH.of(4.0), SADDLEABLE, UNDEAD_HEALING)
                .row(ARM, ATTACK_KB.of(0.3), ATTACK_SPEED.of(-0.04))
                .row(LEG, STEP_HEIGHT.of(0.3), MOVE_SPEED.of(-0.02))
                .row(TAIL, SAFE_FALL.of(3.0), MOVE_SPEED.of(-0.03)));

        // --- Batch 4: villagers and illagers ---
        define(Genome.VILLAGER, GenomeDefinition.builder(0xFF6B4A38)
                .row(HEAD, BETTER_TRADES, VILLAGE_ENEMIES_HUNT)
                .row(TORSO, MAX_HEALTH.of(2.0), ATTACK_DAMAGE_PERCENT.of(-0.04))
                .row(ARM, MINE_SPEED.of(0.08), ATTACK_DAMAGE.of(-0.4))
                .row(LEG, MOVE_SPEED.of(0.03), KB_RESIST.of(-0.05)));
        define(Genome.WANDERING_TRADER, GenomeDefinition.builder(0xFF2C447A)
                .row(HEAD, NIGHT_CLOAK, MAX_HEALTH.of(-2.0))
                .row(TORSO, LLAMA_TRUCE, MAX_HEALTH.of(-2.0))
                .row(ARM, REACH.of(0.35), ATTACK_DAMAGE.of(-0.4))
                .row(LEG, MOVE_SPEED.of(0.05), KB_RESIST.of(-0.05)));
        define(Genome.WITCH, GenomeDefinition.builder(0xFF3E2A55)
                .row(HEAD, MAGIC_DAMAGE.of(-0.5), ATTACK_SPEED.of(-0.05))
                .row(TORSO, HURT_REGENERATION, MAX_HEALTH.of(-3.0))
                .row(ARM, POTION_THROW, ATTACK_DAMAGE.of(-0.4))
                .row(LEG, MOVE_SPEED.of(0.03), SAFE_FALL.of(-0.5)));
        define(Genome.PILLAGER, GenomeDefinition.builder(0xFF4A3B34)
                .row(HEAD, RAIDER_TRUCE, GOLEM_HOSTILITY)
                .row(TORSO, MAX_HEALTH.of(3.0), NO_TRADES)
                .row(ARM, ARROW_DAMAGE.of(0.15), ATTACK_SPEED.of(-0.04))
                .row(LEG, MOVE_SPEED.of(0.04), SAFE_FALL.of(-0.5)));
        define(Genome.VINDICATOR, GenomeDefinition.builder(0xFF3D4F52)
                .row(HEAD, ATTACK_DAMAGE.of(1.5), GOLEM_HOSTILITY)
                .row(TORSO, MAX_HEALTH.of(3.0), NO_TRADES)
                .row(ARM, ATTACK_DAMAGE.of(1.5), MINE_SPEED.of(-0.06))
                .row(LEG, MOVE_SPEED.of(0.05), KB_RESIST.of(-0.05)));
        define(Genome.EVOKER, GenomeDefinition.builder(0xFF3A3A40)
                .row(HEAD, FANG_ATTACK, MAX_HEALTH.of(-3.0))
                .row(TORSO, MAGIC_DAMAGE.of(-0.3), NO_TRADES)
                .row(ARM, REACH.of(0.5), ATTACK_DAMAGE.of(-0.45))
                .row(LEG, MOVE_SPEED.of(0.03), KB_RESIST.of(-0.05)));
        define(Genome.ILLUSIONER, GenomeDefinition.builder(0xFF26396E)
                .row(HEAD, VANISH, MAX_HEALTH.of(-3.0))
                .row(TORSO, BLINDING_BURST, MAX_HEALTH.of(-2.0))
                .row(ARM, ARROW_DAMAGE.of(0.15), ATTACK_DAMAGE.of(-0.4))
                .row(LEG, MOVE_SPEED.of(0.05), MAX_HEALTH.of(-1.0)));

        // --- Batch 5: aquatic ---
        define(Genome.COD, GenomeDefinition.builder(0xFF7A6246)
                .row(HEAD, WATER_BREATHING, DRIES_OUT)
                .row(TORSO, SWIM.of(0.15), MAX_HEALTH.of(-2.0))
                .row(ARM, SUBMERGED_MINING.of(0.35), ATTACK_DAMAGE.of(-0.25))
                .row(LEG, SWIM.of(0.15), LAND_SPEED.of(-0.02))
                .row(TAIL, SWIM.of(0.3), LAND_SPEED.of(-0.03)));
        define(Genome.TROPICAL_FISH, GenomeDefinition.builder(0xFFF9FFFE)
                .row(HEAD, WATER_BREATHING, DRIES_OUT)
                .row(TORSO, CORAL_GRACE, MAX_HEALTH.of(-3.0))
                .row(ARM, MINE_SPEED.of(0.06), ATTACK_DAMAGE.of(-0.25))
                .row(LEG, SWIM.of(0.17), LAND_SPEED.of(-0.02))
                .row(TAIL, SWIM.of(0.35), LAND_SPEED.of(-0.03)));
        define(Genome.TADPOLE, GenomeDefinition.builder(0xFF4D392C)
                .row(HEAD, WATER_BREATHING, DRIES_OUT)
                .row(TORSO, BODY_SIZE.of(-0.2), MAX_HEALTH.of(-4.0))
                .row(TAIL, SWIM.of(0.3), LAND_SPEED.of(-0.03)));
        define(Genome.TURTLE, GenomeDefinition.builder(0xFFD9CE8B)
                .row(HEAD, OXYGEN.of(2.0), ATTACK_SPEED.of(-0.05))
                .row(TORSO, ARMOR.of(4.0), TOUGHNESS.of(1.0), MOVE_SPEED.of(-0.08))
                .row(ARM, SUBMERGED_MINING.of(0.25), ATTACK_SPEED.of(-0.05))
                .row(LEG, SWIM.of(0.2), LAND_SPEED.of(-0.04)));
        define(Genome.NAUTILUS, GenomeDefinition.builder(0xFFE8D9C0)
                .row(HEAD, OXYGEN.of(2.0), REACH.of(-0.25))
                .row(TORSO, ARMOR.of(3.0), UNDERWATER_DASH, LAND_SPEED.of(-0.06)));
        define(Genome.ZOMBIE_NAUTILUS, GenomeDefinition.builder(0xFF8C8166)
                .row(HEAD, UNDEAD_TRUCE, SUN_BURN)
                .row(TORSO, ARMOR.of(2.0), MAX_HEALTH.of(2.0), UNDEAD_HEALING));

        // --- Batch 6: Nether and heavy beasts ---
        define(Genome.PIGLIN, GenomeDefinition.builder(0xFF6B4A2E)
                .row(HEAD, PIGLIN_TRUCE, SOUL_FIRE_FEAR)
                .row(TORSO, MAX_HEALTH.of(2.0), OVERWORLD_DAMAGE.of(-0.1))
                .row(ARM, ATTACK_DAMAGE.of(1.0), ATTACK_SPEED.of(-0.04))
                .row(LEG, MOVE_SPEED.of(0.04), KB_RESIST.of(-0.05)));
        define(Genome.PIGLIN_BRUTE, GenomeDefinition.builder(0xFFD9B23C)
                .row(HEAD, ATTACK_DAMAGE.of(1.5), NO_BARTER)
                .row(TORSO, MAX_HEALTH.of(6.0), MOVE_SPEED.of(-0.06))
                .row(ARM, ATTACK_DAMAGE.of(1.5), ATTACK_SPEED.of(-0.06))
                .row(LEG, KB_RESIST.of(0.1), MOVE_SPEED.of(-0.03)));
        define(Genome.HOGLIN, GenomeDefinition.builder(0xFF7A4B3A)
                .row(HEAD, LAUNCH_HIT, WARPED_FEAR)
                .row(TORSO, MAX_HEALTH.of(5.0), MOVE_SPEED.of(-0.06))
                .row(ARM, ATTACK_KB.of(0.5), ATTACK_SPEED.of(-0.05))
                .row(LEG, KB_RESIST.of(0.12), MOVE_SPEED.of(-0.03)));
        define(Genome.ZOGLIN, GenomeDefinition.builder(0xFF6F8A55)
                .row(HEAD, ATTACK_DAMAGE.of(2.0), NEUTRAL_HOSTILITY)
                .row(TORSO, FIRE_RESISTANCE, UNDEAD_HEALING)
                .row(ARM, ATTACK_DAMAGE.of(1.0), ATTACK_SPEED.of(-0.05))
                .row(LEG, KB_RESIST.of(0.1), MOVE_SPEED.of(-0.03)));
        define(Genome.STRIDER, GenomeDefinition.builder(0xFF5B4A4C)
                .row(HEAD, BURN_TIME.of(-0.6), COLD_SLOWS)
                .row(TORSO, FIRE_RESISTANCE, WATER_HURTS)
                .row(LEG, LAVA_WALK, MOVE_SPEED.of(-0.04)));
        define(Genome.RAVAGER, GenomeDefinition.builder(0xFF4B4F52)
                .row(HEAD, ROAR, ATTACK_SPEED.of(-0.1))
                .row(TORSO, MAX_HEALTH.of(8.0), MOVE_SPEED.of(-0.1))
                .row(ARM, ATTACK_DAMAGE.of(1.5), ATTACK_SPEED.of(-0.08))
                .row(LEG, KB_RESIST.of(0.15), MOVE_SPEED.of(-0.05)));
        define(Genome.SNIFFER, GenomeDefinition.builder(0xFF3E7A52)
                .row(HEAD, SNIFF, MOVE_SPEED.of(-0.08))
                .row(TORSO, MAX_HEALTH.of(6.0), MOVE_SPEED.of(-0.08))
                .row(ARM, MINE_SPEED.of(0.08), ATTACK_SPEED.of(-0.05))
                .row(LEG, STEP_HEIGHT.of(0.3), MOVE_SPEED.of(-0.04)));

        // --- Batch 7: flyers ---
        define(Genome.BEE, GenomeDefinition.builder(0xFF43301C)
                .row(HEAD, POLLINATE, MAX_HEALTH.of(-2.0))
                .row(TORSO, GRAVITY.of(-0.15), MAX_HEALTH.of(-2.0))
                .row(LEG, SAFE_FALL.of(2.0), MOVE_SPEED.of(-0.02))
                .row(TAIL, POISON_HIT, STING_COST));
        define(Genome.PHANTOM, GenomeDefinition.builder(0xFF88FF00)
                .row(HEAD, NIGHT_VISION, SUN_BURN)
                .row(TORSO, WEAK_GLIDE, MAX_HEALTH.of(-4.0))
                .row(TAIL, GRAVITY.of(-0.2), KB_RESIST.of(-0.1)));
        define(Genome.BREEZE, GenomeDefinition.builder(0xFF5A5FA8)
                .row(HEAD, DEFLECTION, MAX_HEALTH.of(-2.0))
                .row(TORSO, WIND_BURST, MAX_HEALTH.of(-3.0))
                .row(LEG, JUMP.of(0.08), SAFE_FALL.of(2.0), KB_RESIST.of(-0.08)));
        define(Genome.GHAST, GenomeDefinition.builder(0xFFB53A3A)
                .row(HEAD, FIREBALL, MAX_HEALTH.of(-4.0))
                .row(TORSO, FIRE_RESISTANCE, PROJECTILE_DAMAGE.of(0.3))
                .row(ARM, REACH.of(0.5), ATTACK_DAMAGE.of(-0.45))
                .row(LEG, GRAVITY.of(-0.12), MOVE_SPEED.of(-0.03))
                .row(TAIL, GRAVITY.of(-0.2), KB_RESIST.of(-0.05)));
        define(Genome.HAPPY_GHAST, GenomeDefinition.builder(0xFF9AB4C0)
                .row(HEAD, REACH.of(1.0), ATTACK_SPEED.of(-0.05))
                .row(TORSO, SNEAK_FLOAT, MOVE_SPEED.of(-0.06))
                .row(ARM, REACH.of(0.5), ATTACK_DAMAGE.of(-0.45))
                .row(LEG, GRAVITY.of(-0.12), MOVE_SPEED.of(-0.03))
                .row(TAIL, GRAVITY.of(-0.2), MOVE_SPEED.of(-0.04)));

        // --- Batch 8: constructs and cubes ---
        define(Genome.IRON_GOLEM, GenomeDefinition.builder(0xFF7A8F4A)
                .row(HEAD, TOUGHNESS.of(2.0), ATTACK_SPEED.of(-0.08))
                .row(TORSO, ARMOR.of(5.0), MOVE_SPEED.of(-0.1))
                .row(ARM, ATTACK_DAMAGE.of(2.0), LAUNCH_HIT, ATTACK_SPEED.of(-0.08))
                .row(LEG, KB_RESIST.of(0.2), MOVE_SPEED.of(-0.05)));
        define(Genome.SNOW_GOLEM, GenomeDefinition.builder(0xFFE3901D)
                .row(HEAD, COLD_IMMUNITY, HEAT_HURTS)
                .row(TORSO, SNOW_TRAIL, HEAT_HURTS, WATER_HURTS)
                .row(ARM, SNOWBALLS, ATTACK_DAMAGE.of(-0.4)));
        define(Genome.COPPER_GOLEM, GenomeDefinition.builder(0xFF52A284)
                .row(HEAD, REACH.of(0.5), LIGHTNING_MAGNET)
                .row(TORSO, ARMOR.of(2.0), OXIDIZED_SPEED.of(-0.09))
                .row(ARM, MINE_SPEED.of(0.08), ATTACK_DAMAGE.of(-0.4))
                .row(LEG, STEP_HEIGHT.of(0.2), MOVE_SPEED.of(-0.02)));
        define(Genome.SILVERFISH, GenomeDefinition.builder(0xFF4F5A5C)
                .row(HEAD, MINE_SPEED.of(0.1), MAX_HEALTH.of(-2.0))
                .row(TORSO, SNEAK_SPEED.of(0.15), MAX_HEALTH.of(-3.0))
                .row(TAIL, ATTACK_DAMAGE.of(1.0), MAX_HEALTH.of(-1.0)));
        define(Genome.MAGMA_CUBE, GenomeDefinition.builder(0xFF3B1410)
                .row(HEAD, FIRE_RESISTANCE, ATTACK_SPEED.of(-0.05))
                .row(TORSO, ARMOR.of(2.0), WATER_HURTS)
                .row(ARM, IGNITE_HIT, ATTACK_SPEED.of(-0.05))
                .row(LEG, JUMP.of(0.06), SAFE_FALL.of(2.0), MOVE_SPEED.of(-0.02))
                .row(TAIL, FALL_DAMAGE.of(-0.4), MOVE_SPEED.of(-0.04)));
        define(Genome.SULFUR_CUBE, GenomeDefinition.builder(0xFF9C8F2E)
                .row(HEAD, BLAST_KB_RESIST.of(0.5), ATTACK_SPEED.of(-0.05))
                .row(TORSO, BOUNCE.of(0.6), EXPLOSION_DAMAGE.of(0.3))
                .row(ARM, ATTACK_KB.of(0.4), ATTACK_DAMAGE.of(-0.4))
                .row(LEG, JUMP.of(0.05), GRIP.of(-0.25))
                .row(TAIL, FALL_DAMAGE.of(-0.4), MOVE_SPEED.of(-0.04)));

        // --- Batch 9: bosses and oddities ---
        define(Genome.CREEPER, GenomeDefinition.builder(0xFF2F6B2A)
                .row(HEAD, CREEPER_TRUCE, CAT_FEAR)
                .row(TORSO, BLAST, BLAST_COST)
                .row(ARM, ATTACK_KB.of(0.5), ATTACK_DAMAGE.of(-0.4))
                .row(LEG, SNEAK_SPEED.of(0.15), MOVE_SPEED.of(-0.02)));
        define(Genome.CREAKING, GenomeDefinition.builder(0xFFE07B2E)
                .row(HEAD, NIGHT_ATTACK_SPEED.of(0.1), DAYLIGHT_SPEED.of(-0.08))
                .row(TORSO, STILL_DAMAGE.of(-0.2), BURN_TIME.of(0.6))
                .row(ARM, ATTACK_DAMAGE.of(1.0), REACH.of(0.5), ATTACK_SPEED.of(-0.05))
                .row(LEG, STEP_HEIGHT.of(0.3), MOVE_SPEED.of(-0.03)));
        define(Genome.SHULKER, GenomeDefinition.builder(0xFFE6E0B0)
                .row(HEAD, LEVITATION_BOLT, MOVE_SPEED.of(-0.05))
                .row(TORSO, SNEAK_ARMOR.of(6.0), MOVE_SPEED.of(-0.1)));
        define(Genome.WARDEN, GenomeDefinition.builder(0xFF0D2B33)
                .row(HEAD, SONIC_BOOM, DARKNESS)
                .row(TORSO, MAX_HEALTH.of(10.0), MOVE_SPEED.of(-0.1))
                .row(ARM, ATTACK_DAMAGE.of(2.5), ATTACK_SPEED.of(-0.1))
                .row(LEG, KB_RESIST.of(0.2), MOVE_SPEED.of(-0.05)));
        define(Genome.WITHER, GenomeDefinition.builder(0xFF1C1C1C)
                .row(HEAD, WITHER_SKULL, UNDEAD_HUNT)
                .row(TORSO, ARMOR.of(3.0), WITHER_IMMUNITY, HALF_HEALING)
                .row(ARM, WITHER_HIT, ATTACK_SPEED.of(-0.05))
                .row(TAIL, GRAVITY.of(-0.25), MAX_HEALTH.of(-2.0)));

        for (Genome genome : Genome.values()) {
            if (!BY_GENOME.containsKey(genome)) {
                throw new IllegalStateException("Genome without a definition: " + genome);
            }
        }
    }
}
