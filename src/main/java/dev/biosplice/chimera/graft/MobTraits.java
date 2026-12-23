package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Passive {@link Trait}s that came with the all-mob genomes. Everything that changes the world is decided on the server;
 * {@link #canClimbWalls} also runs on the client because players move themselves, exactly as with vanilla ladders.
 */
public final class MobTraits {
    public static final float SUN_BURN_SECONDS = 4.0f;
    /** Share of the base price that {@link Trait#WORSE_TRADES} adds, at least one item. */
    public static final double PRICE_INCREASE = 0.25;
    /** The same for {@link Trait#BETTER_TRADES}, off the price. */
    public static final double PRICE_DISCOUNT = 0.2;
    private static final int UNHAPPY_TICKS = 40;

    private static final int CLOAK_INTERVAL_TICKS = 10;
    private static final int STILL_TICKS = 10;
    /** In biomes where a Snow Golem melts. Fire Resistance helps, as it does the golem. */
    public static final int HEAT_INTERVAL_TICKS = 40;
    private static final float HEAT_DAMAGE = 1.0f;
    public static final int LIGHTNING_RANGE = 32;
    private static final int FLOAT_INTERVAL_TICKS = 5;
    public static final float DEFLECT_CHANCE = 0.3f;

    public static final int WATER_HURT_INTERVAL_TICKS = 20;
    public static final float WATER_HURT_DAMAGE = 1.0f;

    public static final int REGEN_INTERVAL_TICKS = 100;
    public static final int REGEN_MIN_FOOD = 14;

    private static final double LAVA_STANDING_DEPTH = 0.5;
    public static final VoxelShape LAVA_SURFACE = Block.column(16.0, 0.0, 16.0 * LAVA_STANDING_DEPTH);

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
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STILL.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> STILL.clear());
        Surroundings.init();
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            InteractionResult result = refuseTrade(player, entity);
            return result == InteractionResult.PASS ? refuseBarter(player, entity, player.getItemInHand(hand)) : result;
        });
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

    // --- Trades --------------------------------------------------------------

    /** Called while a Villager works out its prices for this player; they are worked out anew for every visit. */
    public static void adjustPrices(Player player, MerchantOffers offers) {
        ChimeraState state = ChimeraRegistries.getState(player);
        double change = slotHas(state, BodySlot.HEAD, Trait.WORSE_TRADES) ? PRICE_INCREASE
                : slotHas(state, BodySlot.HEAD, Trait.BETTER_TRADES) ? -PRICE_DISCOUNT : 0.0;
        if (change == 0.0 || ChimeraGuard.isSuppressed(player)) {
            return;
        }
        for (MerchantOffer offer : offers) {
            int items = Math.max(1, (int) Math.round(offer.getBaseCostA().getCount() * Math.abs(change)));
            offer.addToSpecialPriceDiff(change > 0.0 ? items : -items); // the game keeps the price at one item or more
        }
    }

    /** Runs on both sides, so that the client doesn't use the held item instead. */
    private static InteractionResult refuseTrade(Player player, Entity entity) {
        if (!(entity instanceof Villager villager) || player.isSpectator() || ChimeraGuard.isSuppressed(player)
                || ChimeraEffects.count(ChimeraRegistries.getState(player), Trait.NO_TRADES) == 0) {
            return InteractionResult.PASS;
        }
        if (!player.level().isClientSide()) {
            villager.setUnhappyCounter(UNHAPPY_TICKS);
            villager.makeSound(SoundEvents.VILLAGER_NO);
        }
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult refuseBarter(Player player, Entity entity, ItemStack held) {
        if (!(entity instanceof Piglin piglin) || !piglin.isAdult() || !held.is(PiglinAi.BARTERING_ITEM) || !isRefusedBarter(player)) {
            return InteractionResult.PASS;
        }
        if (!player.level().isClientSide()) {
            piglin.makeSound(SoundEvents.PIGLIN_JEALOUS);
        }
        return InteractionResult.SUCCESS;
    }

    /** Also asked about gold that lies on the ground, for whoever threw it. */
    public static boolean isRefusedBarter(Player player) {
        return !player.isSpectator() && ChimeraEffects.count(ChimeraRegistries.getState(player), Trait.NO_BARTER) > 0
                && !ChimeraGuard.isSuppressed(player);
    }

    // --- Projectiles ---------------------------------------------------------

    /** Whether this projectile, about to hit the player, bounces off instead. */
    public static boolean deflects(ServerPlayer player, Projectile projectile) {
        return projectile.getOwner() != player && ChimeraEffects.count(ChimeraRegistries.getState(player), Trait.DEFLECTION) > 0
                && !ChimeraGuard.isSuppressed(player) && player.getRandom().nextFloat() < DEFLECT_CHANCE;
    }

    // --- Snow and lightning --------------------------------------------------

    /** Like a Snow Golem: one layer where the player walks, if mobs may change blocks and the player may build. */
    private static void leaveSnow(ServerPlayer player) {
        ServerLevel level = player.level();
        if (!player.onGround() || player.isSpectator() || !player.mayBuild() || !level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            return;
        }
        BlockPos pos = player.blockPosition();
        BlockState snow = Blocks.SNOW.defaultBlockState();
        if (level.getBlockState(pos).isAir() && snow.canSurvive(level, pos)) {
            level.setBlockAndUpdate(pos, snow);
            level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, snow));
        }
    }

    /** Where lightning about to strike near {@code pos} goes instead, or {@code null}. */
    public static BlockPos lightningTarget(ServerLevel level, BlockPos pos) {
        ServerPlayer nearest = null;
        for (ServerPlayer player : level.players()) {
            BlockPos at = player.blockPosition();
            if (player.isAlive() && !player.isSpectator() && Math.max(Math.abs(at.getX() - pos.getX()), Math.abs(at.getZ() - pos.getZ())) <= LIGHTNING_RANGE
                    && ChimeraEffects.count(ChimeraRegistries.getState(player), Trait.LIGHTNING_MAGNET) > 0
                    && !ChimeraGuard.isSuppressed(player) && level.canSeeSky(at)
                    && (nearest == null || at.distSqr(pos) < nearest.blockPosition().distSqr(pos))) {
                nearest = player;
            }
        }
        return nearest == null ? null : nearest.blockPosition();
    }

    // --- Standing still ------------------------------------------------------

    private record Still(Vec3 position, long since) {
    }

    private static final Map<UUID, Still> STILL = new HashMap<>();

    public static boolean standsStill(ServerPlayer player) {
        Still still = STILL.get(player.getUUID());
        return still != null && still.position.equals(player.position()) && player.level().getGameTime() - still.since >= STILL_TICKS;
    }

    // --- Healing -------------------------------------------------------------

    /** What healing from food comes to for this player. */
    public static float naturalHealing(ServerPlayer player, float amount) {
        return ChimeraEffects.count(ChimeraRegistries.getState(player), Trait.HALF_HEALING) > 0 && !ChimeraGuard.isSuppressed(player)
                ? amount * 0.5f : amount;
    }

    // --- Lava ----------------------------------------------------------------

    /** Needs both legs. Asked on both sides, because players move on their own client. */
    public static boolean canWalkOnLava(Player player) {
        ChimeraState state = ChimeraRegistries.getState(player);
        return slotHas(state, BodySlot.LEFT_LEG, Trait.LAVA_WALK) && slotHas(state, BodySlot.RIGHT_LEG, Trait.LAVA_WALK)
                && !ChimeraGuard.isSuppressed(player);
    }

    /** The feet sink in half a block, like a Strider's, and that doesn't burn. Being deeper in does. */
    public static boolean standsOnLava(Player player) {
        return player.getFluidHeight(FluidTags.LAVA) <= LAVA_STANDING_DEPTH && canWalkOnLava(player);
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
        if (tick % CLOAK_INTERVAL_TICKS == 0 && traits.contains(Trait.NIGHT_CLOAK)
                && player.isShiftKeyDown() && player.level().isDarkOutside()) {
            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, CLOAK_INTERVAL_TICKS * 2, 0, true, false, true));
        }
        if (tick % FLOAT_INTERVAL_TICKS == 0 && traits.contains(Trait.SNEAK_FLOAT) && player.isShiftKeyDown() && !player.onGround()) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, FLOAT_INTERVAL_TICKS * 3, 0, true, false, true));
        }
        if (tick % HEAT_INTERVAL_TICKS == 0 && traits.contains(Trait.HEAT_HURTS)
                && player.level().environmentAttributes().getValue(EnvironmentAttributes.SNOW_GOLEM_MELTS, player.position())) {
            player.hurtServer(player.level(), player.damageSources().onFire(), HEAT_DAMAGE);
        }
        if (traits.contains(Trait.SNOW_TRAIL)) {
            leaveSnow(player);
        }
        Still still = STILL.get(player.getUUID());
        if (still == null || !still.position.equals(player.position())) {
            STILL.put(player.getUUID(), new Still(player.position(), player.level().getGameTime()));
        }
        endEffect(player, MobEffects.POISON);
        endEffect(player, MobEffects.WITHER);
        MobAttitudes.tick(player, traits, tick);
        Surroundings.tick(player, traits, tick);
    }
}
