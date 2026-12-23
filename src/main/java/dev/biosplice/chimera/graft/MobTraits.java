package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.HashMap;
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
    /** Per grafted arm. */
    public static final int POISON_TICKS = 60;

    /** Per grafted arm. Only players have a food bar, so on mobs the effect does nothing. */
    public static final int HUNGER_TICKS = 100;

    /** An undead mob you hurt fights back for this long after your last hit. */
    public static final int PROVOKED_TICKS = 600;
    public static final float SUN_BURN_SECONDS = 4.0f;
    /** Share of the base price that {@link Trait#WORSE_TRADES} adds, at least one item. */
    public static final double PRICE_INCREASE = 0.25;

    public static final double INK_RADIUS = 6.0;
    public static final int INK_EFFECT_TICKS = 60;
    public static final int INK_COOLDOWN_TICKS = 200;

    public static final int REGEN_INTERVAL_TICKS = 100;
    public static final int REGEN_MIN_FOOD = 14;

    public static final int NOTICE_INTERVAL_TICKS = 40;
    /** Times the mob's own follow range. */
    public static final double NOTICE_RANGE_FACTOR = 1.5;
    /** Covers the longest follow range of the mobs concerned (Zombie, 35) times the factor. */
    private static final double NOTICE_SCAN_RADIUS = 56.0;

    private static final Map<UUID, Long> INK_READY_AT = new HashMap<>();
    /** Mobs that only target a player because of {@link Trait#CONSPICUOUS}; nothing in vanilla would make them stop. */
    private static final Map<Mob, UUID> NOTICED = new WeakHashMap<>();

    /** Mob -> players it may attack despite a truce, with the game time until which. */
    private static final Map<Mob, Map<UUID, Long>> PROVOKED = new WeakHashMap<>();

    private MobTraits() {
    }

    public static void init() {
        // Before the damage, because some mobs pick their attacker as target while they are being hurt
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
            if (amount > 0.0f && victim instanceof Mob mob && source.getEntity() instanceof ServerPlayer player) {
                PROVOKED.computeIfAbsent(mob, m -> new HashMap<>())
                        .put(player.getUUID(), player.level().getGameTime() + PROVOKED_TICKS);
            }
            return true;
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damage, blocked) -> {
            if (damage <= 0.0f || blocked) {
                return;
            }
            effectsOnHit(victim, source);
            if (victim instanceof ServerPlayer player) {
                inkBurst(player, source);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> INK_READY_AT.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            INK_READY_AT.clear();
            NOTICED.clear();
            PROVOKED.clear();
        });
    }

    /** True if the graft in {@code slot} has the trait. Ignores morphing. */
    private static boolean slotHas(ChimeraState state, BodySlot slot, Trait trait) {
        GraftEntry entry = state.get(slot);
        return entry != null && ChimeraEffects.has(slot, entry.genome(), trait);
    }

    // --- Poison and hunger on hit --------------------------------------------

    private static void effectsOnHit(LivingEntity victim, DamageSource source) {
        // Only the player's own melee hits: not thorns, projectiles or the Goat charge
        if (!(source.getEntity() instanceof ServerPlayer attacker) || attacker == victim || !source.isDirect()
                || !source.is(DamageTypeTags.IS_PLAYER_ATTACK)) {
            return;
        }
        if (ChimeraGuard.isSuppressed(attacker)) {
            return;
        }
        effectPerArm(victim, attacker, Trait.POISON_HIT, MobEffects.POISON, POISON_TICKS);
        effectPerArm(victim, attacker, Trait.HUNGER_HIT, MobEffects.HUNGER, HUNGER_TICKS);
    }

    private static void effectPerArm(LivingEntity victim, ServerPlayer attacker, Trait trait, Holder<MobEffect> effect, int ticks) {
        ChimeraState state = ChimeraRegistries.getState(attacker);
        int arms = (slotHas(state, BodySlot.LEFT_ARM, trait) ? 1 : 0) + (slotHas(state, BodySlot.RIGHT_ARM, trait) ? 1 : 0);
        if (arms > 0) {
            victim.addEffect(new MobEffectInstance(effect, ticks * arms), attacker);
        }
    }

    // --- Truces --------------------------------------------------------------

    /**
     * True if the mob leaves this player alone because of their Head graft. A mob the player hurt fights back, but its
     * friends don't join in. The Wither, a boss, ignores the truce.
     */
    public static boolean hasTruce(Mob mob, ServerPlayer player) {
        GraftEntry head = ChimeraRegistries.getState(player).get(BodySlot.HEAD);
        if (head == null) {
            return false;
        }
        boolean undead = ChimeraEffects.has(BodySlot.HEAD, head.genome(), Trait.UNDEAD_TRUCE)
                && mob.is(EntityTypeTags.UNDEAD) && !(mob instanceof WitherBoss);
        boolean piglin = ChimeraEffects.has(BodySlot.HEAD, head.genome(), Trait.ZOMBIFIED_PIGLIN_TRUCE)
                && mob instanceof ZombifiedPiglin;
        return (undead || piglin) && !ChimeraGuard.isSuppressed(player)
                && player.level().getGameTime() >= PROVOKED.getOrDefault(mob, Map.of()).getOrDefault(player.getUUID(), 0L);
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

    // --- Ink burst when hurt -------------------------------------------------

    private static void inkBurst(ServerPlayer player, DamageSource source) {
        if (!(source.getEntity() instanceof LivingEntity attacker) || attacker == player
                || attacker.distanceToSqr(player) > INK_RADIUS * INK_RADIUS
                || attacker instanceof Player other && !player.canHarmPlayer(other)
                || !slotHas(ChimeraRegistries.getState(player), BodySlot.TORSO, Trait.INK_BURST)
                || ChimeraGuard.isSuppressed(player)) {
            return;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        if (now < INK_READY_AT.getOrDefault(player.getUUID(), 0L)) {
            return;
        }
        INK_READY_AT.put(player.getUUID(), now + INK_COOLDOWN_TICKS);
        attacker.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, INK_EFFECT_TICKS), player);
        attacker.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, INK_EFFECT_TICKS, 1), player);
        level.sendParticles(ParticleTypes.GLOW_SQUID_INK, player.getX(), player.getY(0.6), player.getZ(), 40, 0.5, 0.5, 0.5, 0.12);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.GLOW_SQUID_SQUIRT, SoundSource.PLAYERS, 1.0f, 1.0f);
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
        if (tick % NOTICE_INTERVAL_TICKS == 0 && traits.contains(Trait.CONSPICUOUS)) {
            attractMobs(player);
        }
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
