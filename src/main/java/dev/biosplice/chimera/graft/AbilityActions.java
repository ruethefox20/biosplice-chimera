package dev.biosplice.chimera.graft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** What each ability in {@link ActiveAbilities} does. All of it runs on the server. */
final class AbilityActions {
    static final int FANGS = 8;
    private static final double FANG_SPACING = 1.25;
    static final int VANISH_TICKS = 120;
    private static final double VANISH_RADIUS = 24.0;
    private static final double DASH_SPEED = 1.3;
    private static final double ROAR_RADIUS = 6.0;
    private static final double ROAR_SPEED = 1.3;

    /** What a Witch throws at its enemies. */
    private static final List<Holder<Potion>> THROWN_POTIONS =
            List.of(Potions.HARMING, Potions.POISON, Potions.SLOWNESS, Potions.WEAKNESS);

    private AbilityActions() {
    }

    private static void play(ServerPlayer player, SoundEvent sound, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 1.0f, pitch);
    }

    static boolean throwPotion(ServerPlayer player, float power) {
        ItemStack potion = PotionContents.createItemStack(Items.SPLASH_POTION, Util.getRandom(THROWN_POTIONS, player.getRandom()));
        Projectile.spawnProjectileFromRotation(ThrownSplashPotion::new, player.level(), potion, player, -20.0f, 0.75f, 1.0f);
        play(player, SoundEvents.WITCH_THROW, 1.0f);
        return true;
    }

    /** A line of fangs along the view, like an Evoker's. They look for the ground within two blocks up or down. */
    static boolean fangAttack(ServerPlayer player, float power) {
        ServerLevel level = player.level();
        float angle = (player.getYRot() + 90.0f) * Mth.DEG_TO_RAD;
        int placed = 0;
        for (int i = 0; i < FANGS; i++) {
            double distance = FANG_SPACING * (i + 1);
            double x = player.getX() + Mth.cos(angle) * distance;
            double z = player.getZ() + Mth.sin(angle) * distance;
            double y = groundNear(level, x, player.getY(), z);
            if (!Double.isNaN(y)) {
                level.addFreshEntity(new EvokerFangs(level, x, y, z, angle, i, player));
                placed++;
            }
        }
        if (placed > 0) {
            play(player, SoundEvents.EVOKER_CAST_SPELL, 1.0f);
        }
        return placed > 0;
    }

    private static double groundNear(ServerLevel level, double x, double y, double z) {
        BlockPos pos = BlockPos.containing(x, y + 2.0, z);
        for (int i = 0; i < 5; i++, pos = pos.below()) {
            if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (shape.isEmpty() || shape.max(Direction.Axis.Y) < 1.0) {
                return pos.getY() + (shape.isEmpty() ? 0.0 : shape.max(Direction.Axis.Y));
            }
        }
        return Double.NaN;
    }

    /** Invisible for a moment, and whoever was after the player loses track of them. */
    static boolean vanish(ServerPlayer player, float power) {
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, VANISH_TICKS));
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(VANISH_RADIUS),
                mob -> mob.getTarget() == player)) {
            MobAttitudes.confuse(mob, player, VANISH_TICKS / 2);
        }
        player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(0.5), player.getZ(), 30, 0.4, 0.8, 0.4, 0.02);
        play(player, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0f);
        return true;
    }

    static boolean dash(ServerPlayer player, float power) {
        if (!player.isInWater() || player.isPassenger()) {
            return false;
        }
        player.setDeltaMovement(player.getLookAngle().scale(DASH_SPEED));
        player.syncVelocity = true; // players move on their own client
        player.level().sendParticles(ParticleTypes.BUBBLE, player.getX(), player.getY(0.5), player.getZ(), 20, 0.3, 0.3, 0.3, 0.1);
        play(player, SoundEvents.DOLPHIN_SWIM, 1.0f);
        return true;
    }

    /** Everyone around the player who isn't one of theirs. Players count only where PvP is allowed. */
    private static List<LivingEntity> opponents(ServerPlayer player, double radius) {
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius), other -> other != player
                && other.isAlive() && !other.isSpectator() && !other.isPassengerOfSameVehicle(player)
                && player.distanceTo(other) <= radius && player.hasLineOfSight(other)
                && !(other instanceof Player victim && !player.canHarmPlayer(victim))
                && !(other instanceof OwnableEntity pet && pet.getOwner() == player));
    }

    /** Throws everyone nearby back, without damage. */
    static boolean roar(ServerPlayer player, float power) {
        for (LivingEntity other : opponents(player, ROAR_RADIUS)) {
            double speed = ROAR_SPEED * (1.0 - other.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            Vec3 away = other.position().subtract(player.position()).multiply(1.0, 0.0, 1.0).normalize();
            if (speed > 0.0) {
                other.push(away.x * speed, speed * 0.3, away.z * speed);
                other.syncVelocity = true;
            }
        }
        player.level().sendParticles(ParticleTypes.POOF, player.getX(), player.getY(0.5), player.getZ(), 40, 1.5, 0.5, 1.5, 0.15);
        play(player, SoundEvents.RAVAGER_ROAR, 1.0f);
        return true;
    }

    /** What a Sniffer would dig up here. Needs the same ground. */
    static boolean sniff(ServerPlayer player, float power) {
        ServerLevel level = player.level();
        if (!canSniffHere(player)) {
            return false;
        }
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.THIS_ENTITY, player).create(LootContextParamSets.GIFT);
        Vec3 front = player.position().add(player.getForward().multiply(1.0, 0.0, 1.0).normalize().scale(0.7));
        level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.SNIFFER_DIGGING).getRandomItems(params, stack ->
                level.addFreshEntity(new ItemEntity(level, front.x, front.y + 0.2, front.z, stack)));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, player.getBlockStateOn()), front.x, front.y, front.z, 30, 0.2, 0.1, 0.2, 0.0);
        play(player, SoundEvents.SNIFFER_DROP_SEED, 1.0f);
        return true;
    }

    static boolean canSniffHere(Player player) {
        return player.onGround() && player.getBlockStateOn().is(BlockTags.SNIFFER_DIGGABLE_BLOCK);
    }

    /** The player's own wind charge: shot at the ground it lifts them, like the item. */
    static boolean windBurst(ServerPlayer player, float power) {
        WindCharge charge = new WindCharge(player, player.level(), player.getX(), player.getEyeY(), player.getZ());
        charge.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 1.5f, 0.0f);
        player.level().addFreshEntity(charge);
        play(player, SoundEvents.BREEZE_SHOOT, 1.0f);
        return true;
    }

    /** Hurts what it hits. An explosion power of 0 leaves blocks alone and sets nothing on fire around it. */
    static boolean fireball(ServerPlayer player, float power) {
        LargeFireball fireball = new LargeFireball(player.level(), player, player.getLookAngle(), 0);
        fireball.setPos(player.getEyePosition().add(player.getLookAngle()).subtract(0.0, fireball.getBbHeight() / 2.0, 0.0));
        player.level().addFreshEntity(fireball);
        play(player, SoundEvents.GHAST_SHOOT, 1.0f);
        return true;
    }

    static boolean snowball(ServerPlayer player, float power) {
        Projectile.spawnProjectileFromRotation(Snowball::new, player.level(), new ItemStack(Items.SNOWBALL), player, 0.0f, 1.5f, 1.0f);
        play(player, SoundEvents.SNOWBALL_THROW, 0.5f);
        return true;
    }
}
