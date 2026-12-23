package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.network.AbilityCooldownPayload;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.GraftEntry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Goat Head graft: a short charge that rams the first creature in the way. The client only asks for it; the server
 * checks the request, launches the player, finds the target and deals the damage and knockback.
 */
public final class GoatCharge {
    public static final double SPEED = 1.3;
    public static final double HOP = 0.15;
    /** Upper limit; a charge covers about 5 blocks in half that time. The rest allows for a slow connection. */
    public static final int MAX_TICKS = 20;
    public static final int COOLDOWN_TICKS = 100;
    public static final float DAMAGE = 4.0f;
    public static final double KNOCKBACK = 1.6;
    /** Blocks per tick along the charge below which touching someone is not a ram. */
    private static final double MIN_RAM_SPEED = 0.12;

    private static final class Charge {
        final Vec3 direction;
        final float power;
        Vec3 lastPosition;
        int ticks;

        Charge(Vec3 direction, float power, Vec3 position) {
            this.direction = direction;
            this.power = power;
            this.lastPosition = position;
        }
    }

    private static final Map<UUID, Long> READY_AT = new HashMap<>();
    private static final Map<UUID, Charge> ACTIVE = new HashMap<>();

    private GoatCharge() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(GoatCharge::onServerTick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            READY_AT.remove(handler.getPlayer().getUUID());
            ACTIVE.remove(handler.getPlayer().getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            READY_AT.clear();
            ACTIVE.clear();
        });
    }

    /** Head graft that can charge, or {@code null}. */
    public static GraftEntry ramHead(Player player) {
        GraftEntry head = ChimeraRegistries.getState(player).get(BodySlot.HEAD);
        return head != null && ChimeraEffects.has(BodySlot.HEAD, head.genome(), Trait.RAM_CHARGE) ? head : null;
    }

    /** What the player must be doing to start; also used by the client to explain a refusal. */
    public static boolean hasFooting(Player player) {
        return player.onGround() && !player.isPassenger() && !player.isInWater() && !player.isFallFlying()
                && !player.getAbilities().flying;
    }

    public static void handle(ServerPlayer player) {
        GraftEntry head = ramHead(player);
        UUID id = player.getUUID();
        long now = player.level().getGameTime();
        if (head == null || !player.isAlive() || player.isSpectator() || !hasFooting(player)
                || now < READY_AT.getOrDefault(id, 0L) || ChimeraGuard.isSuppressed(player)) {
            return;
        }
        READY_AT.put(id, now + COOLDOWN_TICKS);
        ServerPlayNetworking.send(player, new AbilityCooldownPayload(Trait.RAM_CHARGE, now + COOLDOWN_TICKS, COOLDOWN_TICKS));

        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        Vec3 direction = new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
        ACTIVE.put(id, new Charge(direction, (float) head.potencyMultiplier(), player.position()));
        player.setDeltaMovement(direction.x * SPEED, HOP, direction.z * SPEED);
        player.syncVelocity = true; // players move on their own client, so send it the launch velocity
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.GOAT_PREPARE_RAM, SoundSource.PLAYERS, 1.0f, 1.1f);
    }

    private static void onServerTick(MinecraftServer server) {
        for (Iterator<Map.Entry<UUID, Charge>> it = ACTIVE.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Charge> e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            Charge charge = e.getValue();
            if (player == null || !player.isAlive() || player.isSpectator() || ramHead(player) == null
                    || ++charge.ticks > MAX_TICKS || ChimeraGuard.isSuppressed(player) || tickCharge(player, charge)) {
                it.remove();
            }
        }
    }

    /** @return true when the charge has hit something and is over */
    private static boolean tickCharge(ServerPlayer player, Charge charge) {
        Vec3 from = charge.lastPosition;
        Vec3 moved = player.position().subtract(from);
        charge.lastPosition = player.position();
        double forward = moved.dot(charge.direction);
        // A jump this long is a teleport, not a charge
        if (forward < MIN_RAM_SPEED || moved.length() > SPEED * 4) {
            return false;
        }
        ServerLevel level = player.level();
        level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(), 2, 0.15, 0.05, 0.15, 0.01);

        // Everything between the last position and this one, so a fast charge can't pass through a target
        AABB box = player.getBoundingBox();
        AABB swept = box.minmax(box.move(moved.scale(-1.0))).inflate(0.3, 0.0, 0.3);
        LivingEntity target = level.getEntitiesOfClass(LivingEntity.class, swept, t -> t != player && t.isAlive()
                        && t.isPickable() && !t.isSpectator() && !t.isPassengerOfSameVehicle(player)
                        && !(t instanceof Player victim && !player.canHarmPlayer(victim))
                        && t.position().subtract(from).dot(charge.direction) > 0.0
                        && player.hasLineOfSight(t))
                .stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(from))).orElse(null);
        if (target == null) {
            return false;
        }
        // Not a player_attack: the ram is a head butt, so on-hit effects of the arms don't apply
        var source = level.damageSources().mobAttack(player);
        float damage = DAMAGE * charge.power;
        if (target.hurtServer(level, source, damage)) {
            // knockback() pushes away from the given vector
            target.knockback(KNOCKBACK * charge.power, -charge.direction.x, -charge.direction.z, source, damage);
            target.syncVelocity = true;
        }
        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.GOAT_RAM_IMPACT, SoundSource.PLAYERS, 1.0f, 1.0f);
        player.setDeltaMovement(charge.direction.x * -0.2, 0.1, charge.direction.z * -0.2);
        player.syncVelocity = true;
        return true;
    }
}
