package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.state.BodySlot;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.List;

/**
 * Static (genome x 7-slot) effect table for BioSplice {@code dna_vial} Chimera grafts.
 *
 * <p>Bilateral limbs ({@link BodySlot#LEFT_ARM}/{@link BodySlot#RIGHT_ARM} and
 * {@link BodySlot#LEFT_LEG}/{@link BodySlot#RIGHT_LEG}) grant half-strength stackable bonuses per limb,
 * so matching both sides equals 100% strength while mixing two genomes creates a hybrid.
 */
public final class ChimeraEffects {
    public record Mod(Holder<Attribute> attribute, String key, double amount, AttributeModifier.Operation operation) {
        static Mod add(Holder<Attribute> attribute, String key, double amount) {
            return new Mod(attribute, key, amount, AttributeModifier.Operation.ADD_VALUE);
        }

        static Mod mulBase(Holder<Attribute> attribute, String key, double amount) {
            return new Mod(attribute, key, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        }
    }

    public static final double SWIM_BOOST = 0.33;
    public static final double FROG_TAIL_SWIM_BOOST = 0.25;
    public static final double FROG_HEAD_JUMP = 0.05;
    public static final double FROG_LEGS_JUMP = 0.12;

    private ChimeraEffects() {
    }

    public static List<Mod> modifiers(BodySlot slot, Genome genome) {
        if (slot == BodySlot.TORSO) {
            return torsoModifiers(genome);
        }
        if (slot.isArm()) {
            return armModifiers(genome);
        }
        if (slot.isLeg()) {
            return halve(legModifiers(genome));
        }
        return headOrTailModifiers(slot, genome);
    }

    private static List<Mod> halve(List<Mod> fullPair) {
        return fullPair.stream()
                .map(m -> new Mod(m.attribute(), m.key(), m.amount() * 0.5, m.operation()))
                .toList();
    }

    /** Full combined 2-leg modifiers; split 50/50 across LEFT_LEG and RIGHT_LEG. */
    private static List<Mod> legModifiers(Genome genome) {
        return switch (genome) {
            case AXOLOTL -> List.of(Mod.add(Attributes.WATER_MOVEMENT_EFFICIENCY, "swim", SWIM_BOOST));
            case BAT -> List.of(
                    Mod.add(Attributes.FALL_DAMAGE_MULTIPLIER, "fall_damage", -0.5),
                    Mod.add(Attributes.SAFE_FALL_DISTANCE, "safe_fall", 3.0));
            case FROG -> List.of(Mod.add(Attributes.JUMP_STRENGTH, "jump", FROG_LEGS_JUMP));
            case PARROT -> List.of(
                    Mod.mulBase(Attributes.MOVEMENT_SPEED, "move_speed", 0.10),
                    Mod.add(Attributes.SAFE_FALL_DISTANCE, "safe_fall", 4.0));
            case CAT -> List.of(
                    Mod.mulBase(Attributes.MOVEMENT_SPEED, "move_speed", 0.12),
                    Mod.add(Attributes.SNEAKING_SPEED, "sneak_speed", 0.25));
            case WOLF -> List.of(
                    Mod.mulBase(Attributes.MOVEMENT_SPEED, "move_speed", 0.15),
                    Mod.add(Attributes.STEP_HEIGHT, "step_height", 0.4));
            case GUARDIAN -> List.of(
                    Mod.add(Attributes.ARMOR, "armor", 3.0),
                    Mod.add(Attributes.KNOCKBACK_RESISTANCE, "kb_resist", 0.25));
            case ENDERMAN -> List.of(
                    Mod.mulBase(Attributes.MOVEMENT_SPEED, "move_speed", 0.12),
                    Mod.add(Attributes.STEP_HEIGHT, "step_height", 0.5));
            case ENDER_DRAGON -> List.of(
                    Mod.mulBase(Attributes.MOVEMENT_SPEED, "move_speed", 0.16),
                    Mod.add(Attributes.JUMP_STRENGTH, "jump", 0.12),
                    Mod.add(Attributes.SAFE_FALL_DISTANCE, "safe_fall", 6.0));
            case DARK_OOZE, WHITE_OOZE -> List.of(Mod.mulBase(Attributes.MOVEMENT_SPEED, "move_speed", -0.10));
            default -> switch (genome.category()) {
                case FLIER -> List.of(
                        Mod.mulBase(Attributes.MOVEMENT_SPEED, "move_speed", 0.10),
                        Mod.add(Attributes.SAFE_FALL_DISTANCE, "safe_fall", 4.0));
                case SWIMMER -> {
                    double swim = (genome == Genome.DOLPHIN) ? 0.45 : 0.35;
                    yield (genome == Genome.PUFFERFISH)
                            ? List.of(
                                    Mod.add(Attributes.WATER_MOVEMENT_EFFICIENCY, "swim", swim),
                                    Mod.add(Attributes.ARMOR, "armor", 1.5))
                            : List.of(Mod.add(Attributes.WATER_MOVEMENT_EFFICIENCY, "swim", swim));
                }
                case AGILE_LAND -> {
                    double spd = (genome == Genome.HORSE) ? 0.16 : 0.12;
                    double jmp = (genome == Genome.RABBIT) ? 0.10 : (genome == Genome.HORSE ? 0.09 : 0.06);
                    yield List.of(
                            Mod.mulBase(Attributes.MOVEMENT_SPEED, "move_speed", spd),
                            Mod.add(Attributes.JUMP_STRENGTH, "jump", jmp));
                }
                case ARMORED -> List.of(
                        Mod.add(Attributes.ARMOR, "armor", genome == Genome.ELDER_GUARDIAN ? 4.0 : 3.0),
                        Mod.add(Attributes.KNOCKBACK_RESISTANCE, "kb_resist", 0.25));
                case AMBUSHER -> (genome == Genome.SPIDER)
                        ? List.of(
                                Mod.add(Attributes.SNEAKING_SPEED, "sneak_speed", 0.25),
                                Mod.mulBase(Attributes.MOVEMENT_SPEED, "move_speed", 0.10),
                                Mod.add(Attributes.STEP_HEIGHT, "step_height", 0.5))
                        : List.of(
                                Mod.add(Attributes.SNEAKING_SPEED, "sneak_speed", 0.25),
                                Mod.mulBase(Attributes.MOVEMENT_SPEED, "move_speed", 0.10));
                case DEFAULT_MISC -> (genome == Genome.SLIME)
                        ? List.of(
                                Mod.add(Attributes.KNOCKBACK_RESISTANCE, "kb_resist", 0.25),
                                Mod.add(Attributes.JUMP_STRENGTH, "jump", 0.10),
                                Mod.add(Attributes.SAFE_FALL_DISTANCE, "safe_fall", 4.0))
                        : List.of(
                                Mod.add(Attributes.KNOCKBACK_RESISTANCE, "kb_resist", 0.25),
                                Mod.add(Attributes.MOVEMENT_EFFICIENCY, "terrain_speed", 0.2));
                case SPECIAL -> List.of();
            };
        };
    }

    private static List<Mod> torsoModifiers(Genome genome) {
        if (genome.isOozeGenome()) {
            return List.of(
                    Mod.add(Attributes.MAX_HEALTH, "max_health", -2.0),
                    Mod.add(Attributes.KNOCKBACK_RESISTANCE, "kb_resist", -0.10));
        }
        if (genome == Genome.ENDERMAN) {
            return List.of(
                    Mod.add(Attributes.MAX_HEALTH, "max_health", 2.0),
                    Mod.add(Attributes.ENTITY_INTERACTION_RANGE, "reach", 0.5));
        }
        if (genome == Genome.ENDER_DRAGON) {
            return List.of(
                    Mod.add(Attributes.ARMOR, "armor", 4.0),
                    Mod.add(Attributes.MAX_HEALTH, "max_health", 4.0),
                    Mod.add(Attributes.FALL_DAMAGE_MULTIPLIER, "fall_damage", -0.35),
                    Mod.mulBase(Attributes.GRAVITY, "gravity", -0.15));
        }
        return switch (genome.category()) {
            case FLIER -> (genome == Genome.BLAZE)
                    ? List.of(
                            Mod.add(Attributes.FALL_DAMAGE_MULTIPLIER, "fall_damage", -0.25),
                            Mod.add(Attributes.BURNING_TIME, "burn_time", -0.4))
                    : List.of(
                            Mod.add(Attributes.FALL_DAMAGE_MULTIPLIER, "fall_damage", -0.25),
                            Mod.mulBase(Attributes.GRAVITY, "gravity", -0.10));
            case SWIMMER -> List.of(
                    Mod.add(Attributes.OXYGEN_BONUS, "oxygen", 1.5),
                    Mod.add(Attributes.WATER_MOVEMENT_EFFICIENCY, "swim", 0.15));
            case AGILE_LAND -> List.of(
                    Mod.add(Attributes.MAX_HEALTH, "max_health", 2.0),
                    Mod.mulBase(Attributes.MOVEMENT_SPEED, "move_speed", 0.06));
            case ARMORED -> (genome == Genome.ELDER_GUARDIAN)
                    ? List.of(
                            Mod.add(Attributes.ARMOR, "armor", 4.0),
                            Mod.add(Attributes.ARMOR_TOUGHNESS, "toughness", 2.0))
                    : List.of(
                            Mod.add(Attributes.ARMOR, "armor", 3.0),
                            Mod.add(Attributes.ARMOR_TOUGHNESS, "toughness", 1.0));
            case AMBUSHER -> List.of(
                    Mod.add(Attributes.MAX_HEALTH, "max_health", 1.0),
                    Mod.mulBase(Attributes.MOVEMENT_SPEED, "move_speed", 0.06),
                    Mod.add(Attributes.SNEAKING_SPEED, "sneak_speed", 0.15));
            case DEFAULT_MISC -> (genome == Genome.SLIME)
                    ? List.of(
                            Mod.add(Attributes.MAX_HEALTH, "max_health", 2.0),
                            Mod.add(Attributes.FALL_DAMAGE_MULTIPLIER, "fall_damage", -0.4))
                    : List.of(
                            Mod.add(Attributes.MAX_HEALTH, "max_health", 4.0),
                            Mod.add(Attributes.KNOCKBACK_RESISTANCE, "kb_resist", 0.20));
            case SPECIAL -> List.of();
        };
    }

    /** Per-arm modifiers (applied identically to LEFT_ARM and RIGHT_ARM so both arms stack). */
    private static List<Mod> armModifiers(Genome genome) {
        if (genome.isOozeGenome()) {
            return List.of(
                    Mod.mulBase(Attributes.ATTACK_DAMAGE, "attack_damage", -0.06),
                    Mod.mulBase(Attributes.ATTACK_SPEED, "attack_speed", -0.06));
        }
        if (genome == Genome.ENDERMAN) {
            return List.of(
                    Mod.add(Attributes.BLOCK_INTERACTION_RANGE, "block_reach", 0.75),
                    Mod.add(Attributes.ENTITY_INTERACTION_RANGE, "reach", 0.75));
        }
        if (genome == Genome.ENDER_DRAGON) {
            return List.of(
                    Mod.add(Attributes.ATTACK_DAMAGE, "attack_damage", 2.0),
                    Mod.add(Attributes.ATTACK_KNOCKBACK, "attack_kb", 0.5),
                    Mod.mulBase(Attributes.ATTACK_SPEED, "attack_speed", 0.08));
        }
        return switch (genome.category()) {
            case FLIER -> (genome == Genome.BLAZE)
                    ? List.of(
                            Mod.add(Attributes.ATTACK_DAMAGE, "attack_damage", 1.0),
                            Mod.mulBase(Attributes.ATTACK_SPEED, "attack_speed", 0.05))
                    : List.of(
                            Mod.add(Attributes.ENTITY_INTERACTION_RANGE, "reach", 0.35),
                            Mod.mulBase(Attributes.ATTACK_SPEED, "attack_speed", 0.05));
            case SWIMMER -> List.of(
                    Mod.add(Attributes.SUBMERGED_MINING_SPEED, "submerged_mining", 0.35),
                    Mod.mulBase(Attributes.BLOCK_BREAK_SPEED, "mine_speed", 0.06));
            case AGILE_LAND -> (genome == Genome.WOLF)
                    ? List.of(
                            Mod.add(Attributes.ATTACK_DAMAGE, "attack_damage", 1.0),
                            Mod.mulBase(Attributes.ATTACK_SPEED, "attack_speed", 0.06))
                    : List.of(
                            Mod.mulBase(Attributes.ATTACK_SPEED, "attack_speed", 0.06),
                            Mod.add(Attributes.ATTACK_KNOCKBACK, "attack_kb", 0.25));
            case ARMORED -> (genome == Genome.ELDER_GUARDIAN)
                    ? List.of(
                            Mod.add(Attributes.ARMOR, "armor", 1.5),
                            Mod.add(Attributes.SUBMERGED_MINING_SPEED, "submerged_mining", 0.3))
                    : List.of(
                            Mod.add(Attributes.ARMOR, "armor", 1.0),
                            Mod.add(Attributes.ATTACK_DAMAGE, "attack_damage", 0.75));
            case AMBUSHER -> List.of(
                    Mod.add(Attributes.ATTACK_DAMAGE, "attack_damage", 1.0),
                    Mod.mulBase(Attributes.ATTACK_SPEED, "attack_speed", 0.06));
            case DEFAULT_MISC -> List.of(
                    Mod.add(Attributes.ATTACK_DAMAGE, "attack_damage", genome == Genome.POLAR_BEAR ? 1.5 : 1.0),
                    Mod.add(Attributes.ATTACK_KNOCKBACK, "attack_kb", 0.3));
            case SPECIAL -> List.of();
        };
    }

    private static List<Mod> headOrTailModifiers(BodySlot slot, Genome genome) {
        return switch (genome) {
            case AXOLOTL -> slot == BodySlot.HEAD
                    ? List.of(Mod.add(Attributes.OXYGEN_BONUS, "oxygen", 1.0))
                    : List.of(Mod.add(Attributes.WATER_MOVEMENT_EFFICIENCY, "swim", SWIM_BOOST));
            case BAT -> slot == BodySlot.HEAD
                    ? List.of()
                    : List.of(
                            Mod.mulBase(Attributes.GRAVITY, "gravity", -0.2),
                            Mod.add(Attributes.FALL_DAMAGE_MULTIPLIER, "fall_damage", -0.25));
            case FROG -> slot == BodySlot.HEAD
                    ? List.of(Mod.add(Attributes.JUMP_STRENGTH, "jump", FROG_HEAD_JUMP))
                    : List.of(Mod.add(Attributes.WATER_MOVEMENT_EFFICIENCY, "swim", FROG_TAIL_SWIM_BOOST));
            case PARROT -> slot == BodySlot.HEAD
                    ? List.of(Mod.add(Attributes.FALL_DAMAGE_MULTIPLIER, "fall_damage", -1.0))
                    : List.of(
                            Mod.mulBase(Attributes.GRAVITY, "gravity", -0.25),
                            Mod.add(Attributes.SAFE_FALL_DISTANCE, "safe_fall", 3.0));
            case CAT -> slot == BodySlot.HEAD
                    ? List.of(Mod.add(Attributes.ENTITY_INTERACTION_RANGE, "reach", 0.5))
                    : List.of(
                            Mod.add(Attributes.SAFE_FALL_DISTANCE, "safe_fall", 6.0),
                            Mod.add(Attributes.FALL_DAMAGE_MULTIPLIER, "fall_damage", -0.5));
            case WOLF -> slot == BodySlot.HEAD
                    ? List.of(Mod.add(Attributes.ATTACK_DAMAGE, "attack_damage", 2.0))
                    : List.of(
                            Mod.mulBase(Attributes.ATTACK_SPEED, "attack_speed", 0.10),
                            Mod.add(Attributes.KNOCKBACK_RESISTANCE, "kb_resist", 0.3));
            case GUARDIAN -> slot == BodySlot.HEAD
                    ? List.of(
                            Mod.add(Attributes.SUBMERGED_MINING_SPEED, "submerged_mining", 0.6),
                            Mod.add(Attributes.OXYGEN_BONUS, "oxygen", 1.0))
                    : List.of(
                            Mod.add(Attributes.WATER_MOVEMENT_EFFICIENCY, "swim", SWIM_BOOST),
                            Mod.add(Attributes.ARMOR, "armor", 2.0));
            case ENDERMAN -> slot == BodySlot.HEAD
                    ? List.of(
                            Mod.add(Attributes.ENTITY_INTERACTION_RANGE, "reach", 1.5),
                            Mod.add(Attributes.BLOCK_INTERACTION_RANGE, "block_reach", 1.5))
                    : List.of(
                            Mod.add(Attributes.ATTACK_DAMAGE, "attack_damage", 2.0),
                            Mod.add(Attributes.ENTITY_INTERACTION_RANGE, "reach", 1.0));
            case ENDER_DRAGON -> slot == BodySlot.HEAD
                    ? List.of(
                            Mod.add(Attributes.ENTITY_INTERACTION_RANGE, "reach", 1.5),
                            Mod.add(Attributes.ARMOR_TOUGHNESS, "toughness", 2.0))
                    : List.of(
                            Mod.add(Attributes.ATTACK_DAMAGE, "attack_damage", 2.5),
                            Mod.add(Attributes.KNOCKBACK_RESISTANCE, "kb_resist", 0.35),
                            Mod.add(Attributes.ENTITY_INTERACTION_RANGE, "reach", 1.0));
            case DARK_OOZE, WHITE_OOZE -> slot == BodySlot.HEAD
                    ? List.of(Mod.add(Attributes.MAX_HEALTH, "max_health", -2.0))
                    : List.of(
                            Mod.mulBase(Attributes.ATTACK_DAMAGE, "attack_damage", -0.10),
                            Mod.mulBase(Attributes.ATTACK_SPEED, "attack_speed", -0.10));
            default -> categoryHeadOrTail(slot, genome);
        };
    }

    private static List<Mod> categoryHeadOrTail(BodySlot slot, Genome genome) {
        return switch (genome.category()) {
            case FLIER -> slot == BodySlot.HEAD
                    ? (genome == Genome.BLAZE
                            ? List.of(
                                    Mod.add(Attributes.FALL_DAMAGE_MULTIPLIER, "fall_damage", -0.75),
                                    Mod.add(Attributes.BURNING_TIME, "burn_time", -0.6))
                            : List.of(
                                    Mod.add(Attributes.FALL_DAMAGE_MULTIPLIER, "fall_damage", -0.75),
                                    Mod.add(Attributes.ENTITY_INTERACTION_RANGE, "reach", 0.5)))
                    : (genome == Genome.BLAZE
                            ? List.of(
                                    Mod.mulBase(Attributes.GRAVITY, "gravity", -0.25),
                                    Mod.add(Attributes.SAFE_FALL_DISTANCE, "safe_fall", 3.0),
                                    Mod.add(Attributes.ATTACK_DAMAGE, "attack_damage", 1.5))
                            : List.of(
                                    Mod.mulBase(Attributes.GRAVITY, "gravity", -0.25),
                                    Mod.add(Attributes.SAFE_FALL_DISTANCE, "safe_fall", 3.0)));
            case SWIMMER -> slot == BodySlot.HEAD
                    ? List.of(
                            Mod.add(Attributes.OXYGEN_BONUS, "oxygen", 2.0),
                            Mod.add(Attributes.SUBMERGED_MINING_SPEED, "submerged_mining", 0.4))
                    : List.of(Mod.add(Attributes.WATER_MOVEMENT_EFFICIENCY, "swim",
                            genome == Genome.DOLPHIN ? 0.45 : 0.35));
            case AGILE_LAND -> slot == BodySlot.HEAD
                    ? (genome == Genome.RABBIT
                            ? List.of(
                                    Mod.add(Attributes.STEP_HEIGHT, "step_height", 0.4),
                                    Mod.add(Attributes.JUMP_STRENGTH, "jump", 0.05))
                            : List.of(Mod.add(Attributes.STEP_HEIGHT, "step_height",
                                    genome == Genome.CAMEL ? 0.6 : 0.4)))
                    : List.of(
                            Mod.add(Attributes.SAFE_FALL_DISTANCE, "safe_fall", 3.0),
                            Mod.mulBase(Attributes.MOVEMENT_SPEED, "move_speed", 0.06));
            case ARMORED -> {
                boolean boss = (genome == Genome.ELDER_GUARDIAN);
                boolean armadillo = (genome == Genome.ARMADILLO);
                yield slot == BodySlot.HEAD
                        ? (boss
                                ? List.of(
                                        Mod.add(Attributes.ARMOR_TOUGHNESS, "toughness", 3.0),
                                        Mod.add(Attributes.OXYGEN_BONUS, "oxygen", 1.5),
                                        Mod.add(Attributes.SUBMERGED_MINING_SPEED, "submerged_mining", 0.6))
                                : armadillo
                                        ? List.of(Mod.add(Attributes.ARMOR_TOUGHNESS, "toughness", 2.0))
                                        : List.of(
                                                Mod.add(Attributes.ARMOR_TOUGHNESS, "toughness", 2.0),
                                                Mod.add(Attributes.OXYGEN_BONUS, "oxygen", 1.5)))
                        : (armadillo
                                ? List.of(
                                        Mod.add(Attributes.ARMOR, "armor", 2.0),
                                        Mod.add(Attributes.KNOCKBACK_RESISTANCE, "kb_resist", 0.25))
                                : List.of(
                                        Mod.add(Attributes.ARMOR, "armor", boss ? 3.0 : 2.0),
                                        Mod.add(Attributes.WATER_MOVEMENT_EFFICIENCY, "swim", SWIM_BOOST)));
            }
            case AMBUSHER -> slot == BodySlot.HEAD
                    ? List.of(
                            Mod.mulBase(Attributes.ATTACK_SPEED, "attack_speed", 0.12),
                            Mod.add(Attributes.ENTITY_INTERACTION_RANGE, "reach", 0.5))
                    : (genome == Genome.VEX
                            ? List.of(
                                    Mod.add(Attributes.ATTACK_DAMAGE, "attack_damage", 1.5),
                                    Mod.add(Attributes.FALL_DAMAGE_MULTIPLIER, "fall_damage", -0.35),
                                    Mod.mulBase(Attributes.GRAVITY, "gravity", -0.15))
                            : List.of(
                                    Mod.add(Attributes.ATTACK_DAMAGE, "attack_damage", 1.5),
                                    Mod.add(Attributes.FALL_DAMAGE_MULTIPLIER, "fall_damage", -0.35)));
            case DEFAULT_MISC -> slot == BodySlot.HEAD
                    ? (genome == Genome.SLIME
                            ? List.of(
                                    Mod.add(Attributes.MAX_HEALTH, "max_health", 2.0),
                                    Mod.add(Attributes.FALL_DAMAGE_MULTIPLIER, "fall_damage", -0.6))
                            : List.of(Mod.add(Attributes.MAX_HEALTH, "max_health", 2.0)))
                    : List.of(
                            Mod.add(Attributes.ATTACK_DAMAGE, "attack_damage", genome == Genome.POLAR_BEAR ? 2.5 : 1.5),
                            Mod.add(Attributes.MAX_HEALTH, "max_health", 2.0));
            case SPECIAL -> List.of();
        };
    }

    /** Short plain-language description for the station screen and Chimera Field Manual. */
    public static String describe(BodySlot slot, Genome genome) {
        if (slot == BodySlot.TORSO) {
            return describeTorso(genome);
        }
        if (slot.isArm()) {
            return describeArm(genome);
        }
        if (slot.isLeg()) {
            return describeLeg(genome);
        }
        return describeHeadOrTail(slot, genome);
    }

    private static String describeTorso(Genome genome) {
        if (genome.isOozeGenome()) return "Corrupted: -1 heart, -10% knockback resist";
        if (genome == Genome.ENDERMAN) return "+1 max heart, +0.5 attack reach";
        if (genome == Genome.ENDER_DRAGON) return "+4 armor, +2 hearts, -35% fall, -15% gravity";
        return switch (genome.category()) {
            case FLIER -> genome == Genome.BLAZE ? "-25% fall dmg, -40% burn time" : "-25% fall dmg, -10% gravity";
            case SWIMMER -> "+1.5 oxygen, +15% swim efficiency";
            case AGILE_LAND -> "+1 max heart, +6% move speed";
            case ARMORED -> genome == Genome.ELDER_GUARDIAN ? "+4 armor, +2 toughness" : "+3 armor, +1 toughness";
            case AMBUSHER -> "+0.5 heart, +6% speed, faster sneak";
            case DEFAULT_MISC -> genome == Genome.SLIME ? "+1 heart, -40% fall damage" : "+2 max hearts, +20% KB resist";
            case SPECIAL -> "";
        };
    }

    private static String describeArm(Genome genome) {
        if (genome.isOozeGenome()) return "Corrupted: -6% dmg & attack speed (per arm)";
        if (genome == Genome.ENDERMAN) return "+0.75 block & attack reach (per arm)";
        if (genome == Genome.ENDER_DRAGON) return "+2 dmg, +0.5 KB, +8% atk speed (per arm)";
        return switch (genome.category()) {
            case FLIER -> genome == Genome.BLAZE ? "+1 melee dmg, +5% atk speed (per arm)" : "+0.35 reach, +5% atk speed (per arm)";
            case SWIMMER -> "+35% underwater mining, +6% break speed";
            case AGILE_LAND -> genome == Genome.WOLF ? "+1 melee dmg, +6% atk speed (per arm)" : "+6% atk speed, +knockback (per arm)";
            case ARMORED -> genome == Genome.ELDER_GUARDIAN ? "+1.5 armor, underwater mining (per arm)" : "+1 armor, +0.75 melee dmg (per arm)";
            case AMBUSHER -> "+1 melee dmg, +6% atk speed (per arm)";
            case DEFAULT_MISC -> genome == Genome.POLAR_BEAR ? "+1.5 melee dmg, +knockback (per arm)" : "+1 melee dmg, +knockback (per arm)";
            case SPECIAL -> "";
        };
    }

    private static String describeLeg(Genome genome) {
        return switch (genome) {
            case AXOLOTL -> "Swim boost (50% per leg, stacks)";
            case BAT -> "-25% fall dmg/leg, sneak slow-fall";
            case FROG -> "Jump boost (50% per leg, stacks)";
            case PARROT -> "+5% speed, +2 safe fall (per leg)";
            case CAT -> "+6% speed, faster sneak (per leg)";
            case WOLF -> "+7.5% speed, +0.2 step (per leg)";
            case GUARDIAN -> "+1.5 armor, +12% KB resist (per leg)";
            case ENDERMAN -> "+6% speed, +0.25 step (per leg)";
            case ENDER_DRAGON -> "+8% speed, +jump, +3 safe fall (per leg)";
            case DARK_OOZE, WHITE_OOZE -> "Corrupted: -5% move speed (per leg)";
            default -> switch (genome.category()) {
                case FLIER -> "+5% speed, +2 safe fall (per leg)";
                case SWIMMER -> genome == Genome.DOLPHIN
                        ? "Fast swim boost (50% per leg)"
                        : (genome == Genome.PUFFERFISH ? "Swim boost + spiny armor (per leg)" : "Swim boost (50% per leg)");
                case AGILE_LAND -> genome == Genome.HORSE
                        ? "+8% speed, strong jump (per leg)"
                        : (genome == Genome.RABBIT ? "+6% speed, high jump (per leg)" : "+6% speed, jump boost (per leg)");
                case ARMORED -> genome == Genome.ELDER_GUARDIAN
                        ? "+2 armor, +12% KB resist (per leg)"
                        : "+1.5 armor, +12% KB resist (per leg)";
                case AMBUSHER -> genome == Genome.SPIDER
                        ? "+5% speed, sneak, +0.25 step (per leg)"
                        : "+5% speed, faster sneak (per leg)";
                case DEFAULT_MISC -> genome == Genome.SLIME
                        ? "+12% KB resist, jump, +2 safe fall (per leg)"
                        : "+12% KB resist, terrain speed (per leg)";
                case SPECIAL -> "";
            };
        };
    }

    private static String describeHeadOrTail(BodySlot slot, Genome genome) {
        return switch (genome) {
            case AXOLOTL -> slot == BodySlot.HEAD ? "Water Breathing + Night Vision" : "Swim speed boost (stacks)";
            case BAT -> slot == BodySlot.HEAD ? "Echolocation: nearby mobs glow briefly" : "Slow-fall assist (stacks)";
            case FROG -> slot == BodySlot.HEAD ? "Small jump-height boost" : "Swim speed boost (stacks)";
            case PARROT -> slot == BodySlot.HEAD ? "Fall-damage immunity" : "-25% gravity, +3 safe fall (stacks)";
            case CAT -> slot == BodySlot.HEAD ? "Night Vision + longer attack reach" : "+6 safe fall, -50% fall dmg";
            case WOLF -> slot == BodySlot.HEAD ? "+2 melee attack damage" : "+10% atk speed, +30% KB resist";
            case GUARDIAN -> slot == BodySlot.HEAD ? "Faster underwater mining + oxygen" : "Swim speed + 2 armor (stacks)";
            case ENDERMAN -> slot == BodySlot.HEAD ? "+1.5 block & attack reach" : "+2 melee dmg, +1 reach (stacks)";
            case ENDER_DRAGON -> slot == BodySlot.HEAD
                    ? "+1.5 reach, +2 toughness, Night Vision"
                    : "+2.5 dmg, +35% KB resist, +1 reach";
            case DARK_OOZE, WHITE_OOZE -> slot == BodySlot.HEAD
                    ? "Corrupted: -1 max heart, periodic blindness"
                    : "Corrupted: -10% melee dmg & attack speed";
            default -> switch (genome.category()) {
                case FLIER -> slot == BodySlot.HEAD
                        ? (genome == Genome.BLAZE ? "-75% fall dmg, shorter burn" : "-75% fall dmg, +0.5 reach")
                        : (genome == Genome.BLAZE ? "-25% gravity, +3 safe fall, +1.5 dmg" : "-25% gravity, +3 safe fall");
                case SWIMMER -> slot == BodySlot.HEAD
                        ? "+2 oxygen, faster underwater mining"
                        : (genome == Genome.DOLPHIN ? "Fast swim speed boost (stacks)" : "Swim speed boost (stacks)");
                case AGILE_LAND -> slot == BodySlot.HEAD
                        ? (genome == Genome.CAMEL ? "+0.6 step height" : (genome == Genome.RABBIT ? "+0.4 step, jump boost" : "+0.4 step height"))
                        : "+6% move speed, +3 safe fall (stacks)";
                case ARMORED -> slot == BodySlot.HEAD
                        ? (genome == Genome.ELDER_GUARDIAN ? "+3 toughness, underwater mining + O2" : (genome == Genome.ARMADILLO ? "+2 armor toughness" : "+2 toughness + oxygen"))
                        : (genome == Genome.ELDER_GUARDIAN ? "+3 armor, swim speed" : (genome == Genome.ARMADILLO ? "+2 armor, +25% KB resist" : "+2 armor, swim speed"));
                case AMBUSHER -> slot == BodySlot.HEAD
                        ? "+12% attack speed, +0.5 reach"
                        : (genome == Genome.VEX ? "+1.5 dmg, -35% fall, -15% gravity" : "+1.5 dmg, -35% fall dmg");
                case DEFAULT_MISC -> slot == BodySlot.HEAD
                        ? (genome == Genome.SLIME ? "+1 max heart, -60% fall dmg" : "+1 max heart")
                        : (genome == Genome.POLAR_BEAR ? "+2.5 melee dmg, +1 max heart" : "+1.5 melee dmg, +1 max heart");
                case SPECIAL -> "";
            };
        };
    }
}
