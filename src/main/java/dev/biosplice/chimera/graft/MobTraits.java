package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Passive {@link Trait}s that came with the all-mob genomes. Everything that changes the world is decided on the server;
 * {@link #canClimbWalls} also runs on the client because players move themselves, exactly as with vanilla ladders.
 */
public final class MobTraits {
    public static final float SUN_BURN_SECONDS = 4.0f;
    /** Share of the base price that {@link Trait#WORSE_TRADES} adds, at least one item. */
    public static final double PRICE_INCREASE = 0.25;

    public static final int WATER_HURT_INTERVAL_TICKS = 20;
    public static final float WATER_HURT_DAMAGE = 1.0f;

    public static final int REGEN_INTERVAL_TICKS = 100;
    public static final int REGEN_MIN_FOOD = 14;

    public static final int NOTICE_INTERVAL_TICKS = 40;
    /** Times the mob's own follow range. */
    public static final double NOTICE_RANGE_FACTOR = 1.5;
    /** Covers the longest follow range of the mobs concerned (Zombie, 35) times the factor. */
    private static final double NOTICE_SCAN_RADIUS = 56.0;

    /** Mobs that only target a player because of {@link Trait#CONSPICUOUS}; nothing in vanilla would make them stop. */
    private static final Map<Mob, UUID> NOTICED = new WeakHashMap<>();

    private MobTraits() {
    }

    public static void init() {
        MobAttitudes.init();
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damage, blocked) -> {
            if (damage <= 0.0f || blocked) {
                return;
            }
            HitEffects.apply(victim, source);
            if (victim instanceof ServerPlayer player) {
                HurtBursts.trigger(player, source);
            }
        });
        HurtBursts.init();
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> NOTICED.clear());
    }

    /** True if the graft in {@code slot} has the trait. Ignores morphing. */
    private static boolean slotHas(ChimeraState state, BodySlot slot, Trait trait) {
        GraftEntry entry = state.get(slot);
        return entry != null && ChimeraEffects.has(slot, entry.genome(), trait);
    }

    // --- Undead healing ------------------------------------------------------

    public static boolean hasUndeadHealing(Player player) {
        return slotHas(ChimeraRegistries.getState(player), BodySlot.TORSO, Trait.UNDEAD_HEALING) && !ChimeraGuard.isSuppressed(player);
    }

    // --- Worse trades --------------------------------------------------------

    /** Called while a Villager works out its prices for this player; they are worked out anew for every visit. */
    public static void raisePrices(Player player, MerchantOffers offers) {
        if (!slotHas(ChimeraRegistries.getState(player), BodySlot.HEAD, Trait.WORSE_TRADES) || ChimeraGuard.isSuppressed(player)) {
            return;
        }
        for (MerchantOffer offer : offers) {
            offer.addToSpecialPriceDiff(Math.max(1, (int) Math.round(offer.getBaseCostA().getCount() * PRICE_INCREASE)));
        }
    }

    // --- Sunlight ------------------------------------------------------------

    /** The same rule as for a Zombie, except that the helmet doesn't wear out. */
    private static void burnInSunlight(ServerPlayer player) {
        ServerLevel level = player.level();
        if (player.isCreative() || player.isSpectator() || player.hasEffect(MobEffects.FIRE_RESISTANCE)
                || !player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                || player.isInWaterOrRain() || player.isInPowderSnow || player.wasInPowderSnow
                || !level.environmentAttributes().getValue(EnvironmentAttributes.MONSTERS_BURN, player.position())) {
            return;
        }
        float light = player.getLightLevelDependentMagicValue();
        if (light > 0.5f && player.getRandom().nextFloat() * 30.0f < (light - 0.4f) * 2.0f
                && level.canSeeSky(BlockPos.containing(player.getX(), player.getEyeY(), player.getZ()))) {
            player.igniteForSeconds(SUN_BURN_SECONDS);
        }
    }

    // --- Wall climbing -------------------------------------------------------

    /**
     * Makes the wall a player pushes against count as climbable, like a spider's. Needs both legs. The client reports
     * the collision in its movement packets, so the server also checks that there really is a block to hold on to.
     */
    public static boolean canClimbWalls(Player player) {
        if (!player.horizontalCollision || player.isSpectator() || player.getAbilities().flying || player.isFallFlying()) {
            return false;
        }
        ChimeraState state = ChimeraRegistries.getState(player);
        return slotHas(state, BodySlot.LEFT_LEG, Trait.WALL_CLIMB) && slotHas(state, BodySlot.RIGHT_LEG, Trait.WALL_CLIMB)
                && !ChimeraGuard.isSuppressed(player)
                && !player.level().noCollision(player, player.getBoundingBox().inflate(0.1, -0.01, 0.1));
    }

    // --- Cold immunity -------------------------------------------------------

    public static boolean isColdImmune(Player player) {
        ChimeraState state = ChimeraRegistries.getState(player);
        return (slotHas(state, BodySlot.HEAD, Trait.COLD_IMMUNITY) || slotHas(state, BodySlot.TORSO, Trait.COLD_IMMUNITY))
                && !ChimeraGuard.isSuppressed(player);
    }

    // --- Immunities ----------------------------------------------------------

    public static boolean isImmuneTo(Player player, Holder<MobEffect> effect) {
        Trait immunity = effect.is(MobEffects.POISON) ? Trait.POISON_IMMUNITY : effect.is(MobEffects.WITHER) ? Trait.WITHER_IMMUNITY : null;
        return immunity != null && ChimeraEffects.count(ChimeraRegistries.getState(player), immunity) > 0
                && !ChimeraGuard.isSuppressed(player);
    }

    /** For effects that were already there when the graft went in. */
    private static void endEffect(ServerPlayer player, Holder<MobEffect> effect) {
        if (player.hasEffect(effect) && isImmuneTo(player, effect)) {
            player.removeEffect(effect);
        }
    }

    // --- Ticking (called by ChimeraEffectHandler for living, unmorphed players) -------------------------------

    static void tick(ServerPlayer player, Set<Trait> traits, long tick) {
        if (tick % REGEN_INTERVAL_TICKS == 0 && traits.contains(Trait.FED_REGENERATION)
                && player.getHealth() < player.getMaxHealth()
                && player.getFoodData().getFoodLevel() >= REGEN_MIN_FOOD
                && player.level().getGameRules().get(GameRules.NATURAL_HEALTH_REGENERATION)) {
            player.heal(1.0f);
        }
        if (traits.contains(Trait.SUN_BURN)) {
            burnInSunlight(player);
        }
        if (tick % WATER_HURT_INTERVAL_TICKS == 0 && traits.contains(Trait.WATER_HURTS) && player.isInWaterOrRain()) {
            player.hurtServer(player.level(), player.damageSources().drown(), WATER_HURT_DAMAGE);
        }
        if (tick % NOTICE_INTERVAL_TICKS == 0 && traits.contains(Trait.CONSPICUOUS)) {
            attractMobs(player);
        }
        endEffect(player, MobEffects.POISON);
        endEffect(player, MobEffects.WITHER);
        MobAttitudes.tick(player, traits, tick);
    }

    /** Hostile mobs that have no target yet go for this player from farther away than they normally would. */
    private static void attractMobs(ServerPlayer player) {
        ServerLevel level = player.level();
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(NOTICE_SCAN_RADIUS),
                m -> m instanceof Enemy && !(m instanceof NeutralMob) && m.isAlive() && !m.isNoAi() && m.getTarget() == null)) {
            if (mob instanceof Spider && mob.getLightLevelDependentMagicValue() >= 0.5f) {
                continue; // spiders are peaceful in daylight
            }
            // The usual rules still apply: line of sight, sneaking, invisibility, Creative, Peaceful
            if (TargetingConditions.forCombat().range(noticeRange(mob)).test(level, mob, player)) {
                mob.setTarget(player);
                NOTICED.put(mob, player.getUUID());
            }
        }
    }

    private static double noticeRange(Mob mob) {
        return mob.getAttributeValue(Attributes.FOLLOW_RANGE) * NOTICE_RANGE_FACTOR;
    }

    /** Lets mobs give up once the player is out of the larger range or no longer conspicuous. */
    static void tickNoticed(long tick) {
        if (tick % NOTICE_INTERVAL_TICKS != 0 || NOTICED.isEmpty()) {
            return;
        }
        for (Iterator<Map.Entry<Mob, UUID>> it = NOTICED.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Mob, UUID> e = it.next();
            Mob mob = e.getKey();
            LivingEntity target = mob.getTarget();
            if (!mob.isAlive() || !(target instanceof ServerPlayer player) || !player.getUUID().equals(e.getValue())) {
                it.remove();
                continue;
            }
            double distance = mob.distanceTo(player);
            if (distance <= mob.getAttributeValue(Attributes.FOLLOW_RANGE)) {
                it.remove(); // close enough to be an ordinary target now
            } else if (distance > noticeRange(mob) || ChimeraGuard.isSuppressed(player)
                    || !ChimeraEffects.traits(ChimeraRegistries.getState(player)).contains(Trait.CONSPICUOUS)) {
                mob.setTarget(null);
                it.remove();
            }
        }
    }
}
