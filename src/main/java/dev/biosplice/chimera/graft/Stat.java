package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.state.GraftEntry;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/** Every attribute change a graft can make, with how it is applied and how it reads in effect text. */
public enum Stat {
    ARMOR(Attributes.ARMOR, "armor", Operation.ADD_VALUE, Unit.NUMBER, "%s armor"),
    TOUGHNESS(Attributes.ARMOR_TOUGHNESS, "toughness", Operation.ADD_VALUE, Unit.NUMBER, "%s toughness"),
    MAX_HEALTH(Attributes.MAX_HEALTH, "max_health", Operation.ADD_VALUE, Unit.HEARTS, "%s hearts"),
    KB_RESIST(Attributes.KNOCKBACK_RESISTANCE, "kb_resist", Operation.ADD_VALUE, Unit.PERCENT, "%s KB resist"),
    ATTACK_DAMAGE(Attributes.ATTACK_DAMAGE, "attack_damage", Operation.ADD_VALUE, Unit.NUMBER, "%s melee dmg"),
    ATTACK_DAMAGE_PERCENT(Attributes.ATTACK_DAMAGE, "attack_damage", Operation.ADD_MULTIPLIED_BASE, Unit.PERCENT, "%s melee dmg"),
    ATTACK_SPEED(Attributes.ATTACK_SPEED, "attack_speed", Operation.ADD_MULTIPLIED_BASE, Unit.PERCENT, "%s atk speed"),
    ATTACK_KB(Attributes.ATTACK_KNOCKBACK, "attack_kb", Operation.ADD_VALUE, Unit.NUMBER, "%s knockback"),
    REACH(Attributes.ENTITY_INTERACTION_RANGE, "reach", Operation.ADD_VALUE, Unit.NUMBER, "%s attack reach"),
    BLOCK_REACH(Attributes.BLOCK_INTERACTION_RANGE, "block_reach", Operation.ADD_VALUE, Unit.NUMBER, "%s block reach"),
    MOVE_SPEED(Attributes.MOVEMENT_SPEED, "move_speed", Operation.ADD_MULTIPLIED_BASE, Unit.PERCENT, "%s speed"),
    /** Only while out of the water, see {@link #activeFor}. */
    LAND_SPEED(Attributes.MOVEMENT_SPEED, "land_speed", Operation.ADD_MULTIPLIED_BASE, Unit.PERCENT, "%s speed on land"),
    TERRAIN_SPEED(Attributes.MOVEMENT_EFFICIENCY, "terrain_speed", Operation.ADD_VALUE, Unit.PERCENT, "%s terrain speed"),
    SNEAK_SPEED(Attributes.SNEAKING_SPEED, "sneak_speed", Operation.ADD_VALUE, Unit.PERCENT, "%s sneak speed"),
    STEP_HEIGHT(Attributes.STEP_HEIGHT, "step_height", Operation.ADD_VALUE, Unit.NUMBER, "%s step height"),
    JUMP(Attributes.JUMP_STRENGTH, "jump", Operation.ADD_VALUE, Unit.JUMP, "%s jump power"),
    SAFE_FALL(Attributes.SAFE_FALL_DISTANCE, "safe_fall", Operation.ADD_VALUE, Unit.NUMBER, "%s safe fall"),
    FALL_DAMAGE(Attributes.FALL_DAMAGE_MULTIPLIER, "fall_damage", Operation.ADD_VALUE, Unit.PERCENT, "%s fall dmg"),
    GRAVITY(Attributes.GRAVITY, "gravity", Operation.ADD_MULTIPLIED_BASE, Unit.PERCENT, "%s gravity"),
    BURN_TIME(Attributes.BURNING_TIME, "burn_time", Operation.ADD_VALUE, Unit.PERCENT, "%s burn time"),
    SWIM(Attributes.WATER_MOVEMENT_EFFICIENCY, "swim", Operation.ADD_VALUE, Unit.PERCENT, "%s swim speed"),
    OXYGEN(Attributes.OXYGEN_BONUS, "oxygen", Operation.ADD_VALUE, Unit.NUMBER, "%s oxygen"),
    SUBMERGED_MINING(Attributes.SUBMERGED_MINING_SPEED, "submerged_mining", Operation.ADD_VALUE, Unit.PERCENT, "%s underwater mining"),
    MINE_SPEED(Attributes.BLOCK_BREAK_SPEED, "mine_speed", Operation.ADD_MULTIPLIED_BASE, Unit.PERCENT, "%s break speed"),
    SNOW_SPEED(Attributes.MOVEMENT_SPEED, "snow_speed", Operation.ADD_MULTIPLIED_BASE, Unit.PERCENT, "%s speed on snow"),
    SAND_SPEED(Attributes.MOVEMENT_SPEED, "sand_speed", Operation.ADD_MULTIPLIED_BASE, Unit.PERCENT, "%s speed on sand"),
    BODY_SIZE(Attributes.SCALE, "body_size", Operation.ADD_MULTIPLIED_BASE, Unit.PERCENT, "%s size"),
    OVERWORLD_DAMAGE(Attributes.ATTACK_DAMAGE, "overworld_damage", Operation.ADD_MULTIPLIED_BASE, Unit.PERCENT, "%s melee dmg in the Overworld"),
    /** Full amount after {@link #OXIDATION_TICKS}, in three steps. */
    OXIDIZED_SPEED(Attributes.MOVEMENT_SPEED, "oxidized_speed", Operation.ADD_MULTIPLIED_BASE, Unit.PERCENT, "%s speed once oxidized"),
    BLAST_KB_RESIST(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, "blast_kb_resist", Operation.ADD_VALUE, Unit.PERCENT, "%s blast KB resist"),
    BOUNCE(Attributes.BOUNCINESS, "bounce", Operation.ADD_VALUE, Unit.PERCENT, "%s bounce when landing"),
    GRIP(Attributes.FRICTION_MODIFIER, "grip", Operation.ADD_MULTIPLIED_BASE, Unit.PERCENT, "%s grip on the ground"),
    NIGHT_ATTACK_SPEED(Attributes.ATTACK_SPEED, "night_attack_speed", Operation.ADD_MULTIPLIED_BASE, Unit.PERCENT, "%s atk speed at night"),
    DAYLIGHT_SPEED(Attributes.MOVEMENT_SPEED, "daylight_speed", Operation.ADD_MULTIPLIED_BASE, Unit.PERCENT, "%s speed in daylight"),
    SNEAK_ARMOR(Attributes.ARMOR, "sneak_armor", Operation.ADD_VALUE, Unit.NUMBER, "%s armor while sneaking"),
    /** This and the following have no attribute; {@link DamageStats} applies them. */
    PROJECTILE_DAMAGE("projectile_damage", "%s projectile dmg taken"),
    ARROW_DAMAGE("arrow_damage", "%s arrow dmg"),
    MAGIC_DAMAGE("magic_damage", "%s magic dmg taken"),
    EXPLOSION_DAMAGE("explosion_damage", "%s explosion dmg taken"),
    STILL_DAMAGE("still_damage", "%s dmg taken while standing still");

    /** Three Minecraft days. */
    public static final long OXIDATION_TICKS = 72000L;
    private static final int OXIDATION_STAGES = 3;

    private enum Unit {
        NUMBER(1.0),
        PERCENT(100.0),
        /** Two health points per heart. */
        HEARTS(0.5),
        /** Percent of the player's base jump strength, 0.42. */
        JUMP(100.0 / 0.42);

        final double scale;

        Unit(double scale) {
            this.scale = scale;
        }
    }

    private final Holder<Attribute> attribute;
    /** Part of the modifier id applied to the player, together with slot and genome. */
    private final String key;
    private final Operation operation;
    private final Unit unit;
    private final String english;

    Stat(Holder<Attribute> attribute, String key, Operation operation, Unit unit, String english) {
        this.attribute = attribute;
        this.key = key;
        this.operation = operation;
        this.unit = unit;
        this.english = english;
    }

    Stat(String key, String english) {
        this(null, key, null, Unit.PERCENT, english);
    }

    public ChimeraEffects.Mod of(double amount) {
        return new ChimeraEffects.Mod(this, amount);
    }

    /** Null for the stats that are read with {@link ChimeraEffects#total} when they matter. */
    public Holder<Attribute> attribute() {
        return this.attribute;
    }

    public String key() {
        return this.key;
    }

    public Operation operation() {
        return this.operation;
    }

    /** Share of the amount that counts at the moment, for stats that change as the graft ages. */
    double shareFor(LivingEntity entity, GraftEntry graft) {
        if (this != OXIDIZED_SPEED) {
            return 1.0;
        }
        long age = entity.level().getGameTime() - graft.graftedAtTick();
        return Math.clamp(age * OXIDATION_STAGES / OXIDATION_TICKS, 0, OXIDATION_STAGES) / (double) OXIDATION_STAGES;
    }

    /** False while the player's surroundings switch this stat off. */
    public boolean activeFor(LivingEntity entity) {
        return switch (this) {
            case LAND_SPEED -> !entity.isInWater();
            case SNOW_SPEED -> isOver(entity, BlockTags.SNOW);
            case SAND_SPEED -> isOver(entity, BlockTags.SAND);
            case OVERWORLD_DAMAGE -> entity.level().dimension() == Level.OVERWORLD;
            case NIGHT_ATTACK_SPEED -> entity.level().isDarkOutside();
            case DAYLIGHT_SPEED -> entity.level().isBrightOutside() && entity.level().canSeeSky(entity.blockPosition());
            case SNEAK_ARMOR -> entity.isShiftKeyDown();
            default -> true;
        };
    }

    /** Looks at the first block below the feet, up to two down, so that jumping doesn't switch the stat off. */
    private static boolean isOver(LivingEntity entity, TagKey<Block> tag) {
        for (int down = 0; down <= 2; down++) {
            BlockState state = entity.level().getBlockState(entity.blockPosition().below(down));
            if (!state.isAir()) {
                return state.is(tag);
            }
        }
        return false;
    }

    public String translationKey() {
        return "stat.biosplice_chimera." + name().toLowerCase(Locale.ROOT);
    }

    /** "+1.5 armor", "-5% speed", "+1 heart". */
    MutableComponent text(double amount) {
        double shown = amount * this.unit.scale;
        boolean percent = this.unit == Unit.PERCENT || this.unit == Unit.JUMP;
        String number = new BigDecimal(shown).setScale(percent ? 1 : 2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        if (percent && Math.abs(shown) >= 10) {
            number = String.valueOf(Math.round(shown));
        }
        String signed = (shown > 0 ? "+" : "") + number + (percent ? "%" : "");
        if (this == MAX_HEALTH && Math.abs(shown) <= 1.0) {
            return Component.translatableWithFallback(translationKey() + ".one", "%s heart", signed);
        }
        return Component.translatableWithFallback(translationKey(), this.english, signed);
    }
}
