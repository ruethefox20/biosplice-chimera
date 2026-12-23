package dev.biosplice.chimera.graft;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** Traits that depend on what is around the player. Server only; the effects reach the client by themselves. */
public final class Surroundings {
    public static final int CHECK_INTERVAL_TICKS = 20;
    /** Longer than the interval, so that an effect doesn't flicker, and short enough to end soon after leaving. */
    private static final int EFFECT_TICKS = 45;
    private static final int BLOCK_RADIUS = 5;
    public static final int DRY_OUT_TICKS = 1200;
    public static final int DARKNESS_INTERVAL_TICKS = 600;
    private static final int DARKNESS_TICKS = 120;
    private static final double CAT_RADIUS = 6.0;
    public static final int POLLINATE_INTERVAL_TICKS = 100;
    private static final int POLLINATE_RADIUS = 4;
    private static final int POLLINATE_TRIES = 12;

    /** Ticks since the player was last wet. */
    private static final Map<UUID, Integer> DRY = new HashMap<>();

    private Surroundings() {
    }

    static void init() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> DRY.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> DRY.clear());
    }

    static void tick(ServerPlayer player, Set<Trait> traits, long tick) {
        if (tick % CHECK_INTERVAL_TICKS != 0 || player.isSpectator()) {
            return;
        }
        dryOut(player, traits.contains(Trait.DRIES_OUT));
        if (traits.contains(Trait.CORAL_GRACE) && player.isInWater()
                && isNear(player, s -> s.is(BlockTags.CORALS) || s.is(BlockTags.WALL_CORALS) || s.is(BlockTags.CORAL_BLOCKS))) {
            give(player, MobEffects.DOLPHINS_GRACE);
        }
        if (tick % DARKNESS_INTERVAL_TICKS == 0 && traits.contains(Trait.DARKNESS)) {
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARKNESS_TICKS, 0, true, false, true));
        }
        if (tick % POLLINATE_INTERVAL_TICKS == 0 && traits.contains(Trait.POLLINATE)) {
            pollinate(player);
        }
        if (traits.contains(Trait.SOUL_FIRE_FEAR) && isNear(player, s -> s.is(BlockTags.PIGLIN_REPELLENTS))
                || traits.contains(Trait.WARPED_FEAR) && isNear(player, s -> s.is(BlockTags.HOGLIN_REPELLENTS))
                || traits.contains(Trait.CAT_FEAR) && isNearCat(player)
                || traits.contains(Trait.COLD_SLOWS) && isCold(player)) {
            give(player, MobEffects.SLOWNESS);
        }
    }

    private static void dryOut(ServerPlayer player, boolean canDryOut) {
        if (!canDryOut || player.isInWaterOrRain()) {
            DRY.remove(player.getUUID());
        } else if (DRY.merge(player.getUUID(), CHECK_INTERVAL_TICKS, Integer::sum) >= DRY_OUT_TICKS) {
            give(player, MobEffects.SLOWNESS);
        }
    }

    private static void give(ServerPlayer player, Holder<MobEffect> effect) {
        player.addEffect(new MobEffectInstance(effect, EFFECT_TICKS, 0, true, false, true));
    }

    private static boolean isNear(ServerPlayer player, Predicate<BlockState> block) {
        BlockPos center = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-BLOCK_RADIUS, -BLOCK_RADIUS, -BLOCK_RADIUS),
                center.offset(BLOCK_RADIUS, BLOCK_RADIUS, BLOCK_RADIUS))) {
            if (block.test(player.level().getBlockState(pos))) {
                return true;
            }
        }
        return false;
    }

    /** Where it snows instead of raining, and in powder snow. */
    private static boolean isCold(ServerPlayer player) {
        BlockPos pos = player.blockPosition();
        return player.isInPowderSnow || player.level().getBiome(pos).value().coldEnoughToSnow(pos, player.level().getSeaLevel());
    }

    /** One crop nearby grows by one stage, as when a bee with nectar flies over it. */
    private static void pollinate(ServerPlayer player) {
        ServerLevel level = player.level();
        for (int i = 0; i < POLLINATE_TRIES; i++) {
            BlockPos pos = player.blockPosition().offset(
                    player.getRandom().nextIntBetweenInclusive(-POLLINATE_RADIUS, POLLINATE_RADIUS),
                    player.getRandom().nextIntBetweenInclusive(-1, 1),
                    player.getRandom().nextIntBetweenInclusive(-POLLINATE_RADIUS, POLLINATE_RADIUS));
            BlockState state = level.getBlockState(pos);
            if (!state.is(BlockTags.BEE_GROWABLES) || state.getBlock() instanceof CaveVines) {
                continue; // the age of cave vines is about length, not ripeness
            }
            for (Property<?> property : state.getProperties()) {
                if (property instanceof IntegerProperty age && age.getName().equals("age")
                        && state.getValue(age) < Collections.max(age.getPossibleValues())) {
                    level.setBlockAndUpdate(pos, state.setValue(age, state.getValue(age) + 1));
                    level.levelEvent(LevelEvent.PARTICLES_BEE_GROWTH, pos, 0);
                    return;
                }
            }
        }
    }

    /** The animals Creepers run away from. */
    private static boolean isNearCat(ServerPlayer player) {
        return !player.level().getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(CAT_RADIUS),
                animal -> animal instanceof Cat || animal instanceof Ocelot).isEmpty();
    }
}
