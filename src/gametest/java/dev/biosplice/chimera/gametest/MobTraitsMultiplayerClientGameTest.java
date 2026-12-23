package dev.biosplice.chimera.gametest;

import com.mojang.authlib.GameProfile;
import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.client.ClientHeadAbilities;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.graft.GoatCharge;
import dev.biosplice.chimera.graft.MobTraits;
import dev.biosplice.chimera.graft.Trait;
import dev.biosplice.chimera.network.HeadAbilityPayload;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.EquipmentType;
import dev.biosplice.chimera.state.GraftEntry;
import dev.tocraft.walkers.api.PlayerShape;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

/**
 * The all-mob genome mechanics on a real dedicated server with a client connected over the network, plus a second
 * player on the server. What matters is always read from the server's side; the client only presses keys.
 */
public final class MobTraitsMultiplayerClientGameTest implements FabricClientGameTest {
    /** Superflat floor surface in the test world, found at start. */
    private int floor;
    private ClientGameTestContext context;
    private TestDedicatedServerContext server;

    @Override
    public void runTest(ClientGameTestContext context) {
        this.context = context;
        Properties properties = new Properties();
        properties.setProperty("allow-flight", "false"); // the server must accept wall climbing without this
        try (TestDedicatedServerContext server = context.worldBuilder().createServer(properties);
             TestDedicatedServerConnection connection = server.connect()) {
            this.server = server;
            connection.waitForChunksRender();
            check(server.computeOnServer(MinecraftServer::isDedicatedServer), "running against a dedicated server");
            server.runCommand("time set noon");
            server.runCommand("weather clear");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule natural_health_regeneration false");
            server.runCommand("gamemode survival @a");
            this.floor = server.computeOnServer(srv -> player(srv).getBlockY());
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));

            ServerPlayer other = server.computeOnServer(this::joinSecondPlayer);
            try {
                poison(other);
                wallClimb();
                charge(other);
                inkBurst(other);
                conspicuous();
                coldRegenerationAndLandSpeed();
                muleSaddle();
                undeadTruce(other);
                zombifiedPiglinTruce();
                sunlight();
                undeadHealingHungerAndFire(other);
                worseTrades(other);
            } finally {
                server.runOnServer(srv -> srv.getPlayerList().remove(other));
            }
        }
        if (!FAILURES.isEmpty()) {
            throw new AssertionError(FAILURES.size() + " checks failed: " + String.join("; ", FAILURES));
        }
    }

    // --- Poison ------------------------------------------------------------------------------------------------

    private void poison(ServerPlayer other) {
        clear();
        graft(Genome.CAVE_SPIDER, BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM);
        facePosition(0.5, 0.5, 0f);
        Mob cow = spawn(EntityTypes.COW, 0.5, 2.5, true);
        context.waitTicks(20);
        // A real click: client -> attack packet -> server
        context.getInput().pressKey(options -> options.keyAttack);
        context.waitTicks(4);
        int both = server.computeOnServer(srv -> poisonTicks(cow));
        check(both > MobTraits.POISON_TICKS && both <= 2 * MobTraits.POISON_TICKS,
                "attack over the network poisons for both arms' time (" + both + " ticks left)");

        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            Mob target = create(srv, EntityTypes.COW, 3.5, 2.5, true);
            setGrafts(p, Genome.CAVE_SPIDER, BodySlot.RIGHT_ARM);
            p.attack(target);
            check(poisonTicks(target) == MobTraits.POISON_TICKS, "one arm poisons for half the time");

            Mob pricked = create(srv, EntityTypes.COW, 5.5, 2.5, true);
            pricked.hurtServer(p.level(), p.damageSources().thorns(p), 2f);
            check(isHurt(pricked) && poisonTicks(pricked) == 0, "thorns damage does not poison");
            Mob shot = create(srv, EntityTypes.COW, 5.5, 5.5, true);
            shot.hurtServer(p.level(), p.damageSources().arrow(new Arrow(p.level(), p, new ItemStack(Items.ARROW), null), p), 2f);
            check(isHurt(shot) && poisonTicks(shot) == 0, "arrows do not poison");

            setGrafts(p, Genome.SPIDER, BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM);
            Mob bitten = create(srv, EntityTypes.COW, 5.5, 8.5, true);
            p.attack(bitten);
            check(isHurt(bitten) && poisonTicks(bitten) == 0, "ordinary Spider arms do not poison");

            setGrafts(p, Genome.CAVE_SPIDER, BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM);
            Mob zombie = create(srv, EntityTypes.ZOMBIE, 7.5, 2.5, true);
            p.attack(zombie);
            check(isHurt(zombie) && poisonTicks(zombie) == 0, "undead stay immune to poison");

            // Player against player, with the server's PvP rule on and off
            other.snapTo(9.5, floor, 2.5);
            srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack(), "gamerule pvp false");
            p.attack(other);
            check(poisonTicks(other) == 0 && other.getHealth() == other.getMaxHealth(), "PvP off: other player neither hurt nor poisoned");
            srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack(), "gamerule pvp true");
            p.attack(other);
            check(poisonTicks(other) > 0, "PvP on: other player is poisoned");
            other.removeAllEffects();
            other.setHealth(other.getMaxHealth());

            LivingEntity bat = (LivingEntity) EntityTypes.BAT.create(p.level(), EntitySpawnReason.COMMAND);
            PlayerShape.updateShapes(p, bat);
            Mob spared = create(srv, EntityTypes.COW, 11.5, 2.5, true);
            p.attack(spared);
            check(isHurt(spared) && poisonTicks(spared) == 0, "no poison while morphed");
            PlayerShape.updateShapes(p, null);
        });
    }

    private static boolean isHurt(LivingEntity e) {
        return e.getHealth() < e.getMaxHealth();
    }

    private static int poisonTicks(LivingEntity e) {
        var effect = e.getEffect(MobEffects.POISON);
        return effect == null ? 0 : effect.getDuration();
    }

    // --- Wall climbing -----------------------------------------------------------------------------------------

    private void wallClimb() {
        clear();
        server.runCommand("fill -3 " + floor + " 4 3 " + (floor + 30) + " 5 minecraft:stone");

        graft(Genome.CAVE_SPIDER, BodySlot.LEFT_LEG);
        check(climb(40) < 1.5, "one leg is not enough to climb");
        graft(Genome.SPIDER, BodySlot.LEFT_LEG, BodySlot.RIGHT_LEG);
        check(climb(40) < 1.5, "ordinary Spider legs do not climb");

        graft(Genome.CAVE_SPIDER, BodySlot.LEFT_LEG, BodySlot.RIGHT_LEG);
        facePosition(0.5, 3.0, 0f);
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(50);
        double high = serverHeight();
        context.takeScreenshot("multiplayer_wall_climb");
        check(high > 4.0, String.format("both legs: server sees the player climb (+%.1f blocks)", high));
        // Stay on the wall longer than the server's 80-tick limit for floating without permission
        context.waitTicks(100);
        check(context.computeOnClient(mc -> mc.getConnection() != null && mc.player != null)
                && server.computeOnServer(srv -> !srv.getPlayerList().getPlayers().isEmpty() && player(srv).connection.isAcceptingMessages()),
                "no 'flying is not enabled' kick after 150 ticks on the wall");
        double held = serverHeight();
        check(held > high + 5 && held < 30, String.format("still climbing, not standing on top (+%.1f)", held));
        check(server.computeOnServer(srv -> player(srv).fallDistance) < 1.0, "server keeps the fall distance at zero while climbing");

        // Let go: ordinary fall with fall damage, decided by the server
        server.runOnServer(srv -> player(srv).setHealth(player(srv).getMaxHealth()));
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitTicks(50);
        float damage = server.computeOnServer(srv -> player(srv).getMaxHealth() - player(srv).getHealth());
        check(serverHeight() < 0.1 && Math.abs(damage - (held - 3)) <= 1.5,
                String.format("letting go is an ordinary fall: %.0f damage from %.1f blocks", damage, held));

        // A modified client could claim to touch a wall in mid-air; the server looks for the block itself
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            Vec3 before = p.position();
            p.snapTo(0.5, floor + 6, -20.5);
            p.horizontalCollision = true;
            check(!p.onClimbable(), "claimed collision without a wall is not climbable");
            p.snapTo(0.5, floor + 6, 3.7);
            p.horizontalCollision = true;
            check(p.onClimbable(), "same claim next to a real wall is");
            p.snapTo(before);
            p.horizontalCollision = false;
            p.fallDistance = 0;
        });
        server.runCommand("fill -3 " + floor + " 4 3 " + (floor + 30) + " 5 minecraft:air");
    }

    private double climb(int ticks) {
        facePosition(0.5, 3.0, 0f);
        context.getInput().holdKeyFor(options -> options.keyUp, ticks);
        return serverHeight();
    }

    private double serverHeight() {
        return server.computeOnServer(srv -> player(srv).getY() - floor);
    }

    // --- Goat charge -------------------------------------------------------------------------------------------

    private void charge(ServerPlayer other) {
        clear();
        facePosition(0.5, 0.5, 0f);
        Mob cow = spawn(EntityTypes.COW, 0.5, 3.5, false);
        server.runOnServer(srv -> cow.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0));

        // A client that sends the request without the graft gets nothing
        context.runOnClient(mc -> ClientPlayNetworking.send(new HeadAbilityPayload()));
        context.waitTicks(15);
        check(server.computeOnServer(srv -> cow.getHealth() == cow.getMaxHealth() && Math.abs(player(srv).getZ() - 0.5) < 0.1),
                "request without a Goat Head is ignored by the server");

        graft(Genome.GOAT, BodySlot.HEAD);
        double cowZ = server.computeOnServer(srv -> cow.getZ());
        pressAbility();
        context.waitTicks(4);
        context.takeScreenshot("multiplayer_goat_charge");
        context.waitTicks(16);
        double pushed = server.computeOnServer(srv -> cow.getZ()) - cowZ;
        float hurt = server.computeOnServer(srv -> cow.getMaxHealth() - cow.getHealth());
        check(hurt == GoatCharge.DAMAGE, "charge deals its damage once (" + hurt + ")");
        check(pushed > 2.0, String.format("charge knocks the target away (%.1f blocks)", pushed));
        long remaining = context.computeOnClient(mc -> ClientHeadAbilities.ticksRemaining(mc, Trait.RAM_CHARGE));
        check(remaining > 50 && remaining <= GoatCharge.COOLDOWN_TICKS, "cooldown reached the client (" + remaining + " ticks)");

        // Spamming the request past the client's own check does not beat the server's cooldown
        facePosition(0.5, 0.5, 0f);
        double z = server.computeOnServer(srv -> player(srv).getZ());
        for (int i = 0; i < 5; i++) {
            context.runOnClient(mc -> ClientPlayNetworking.send(new HeadAbilityPayload()));
            context.waitTick();
        }
        context.waitTicks(10);
        check(Math.abs(server.computeOnServer(srv -> player(srv).getZ()) - z) < 0.1, "server cooldown blocks repeated requests");

        // Other players: respects PvP, and works on them when it is allowed
        for (boolean pvp : new boolean[]{false, true}) {
            context.waitTicks(GoatCharge.COOLDOWN_TICKS);
            server.runCommand("kill @e[type=minecraft:cow]");
            server.runCommand("gamerule pvp " + pvp);
            facePosition(0.5, 0.5, 0f);
            server.runOnServer(srv -> {
                other.snapTo(0.5, floor, 3.5);
                other.setHealth(other.getMaxHealth());
                other.setDeltaMovement(Vec3.ZERO);
                other.setInvulnerableTime(0);
            });
            pressAbility();
            double knocked = 0;
            for (int i = 0; i < 20; i++) {
                context.waitTick();
                knocked = Math.max(knocked, (double) server.computeOnServer(srv -> other.getDeltaMovement().z));
            }
            float lost = server.computeOnServer(srv -> other.getMaxHealth() - other.getHealth());
            double push = knocked;
            check(pvp ? lost > 0 && push > 0.5 : lost == 0 && push < 0.1,
                    String.format("charge at another player, PvP %s: %.1f damage, knockback speed %.2f", pvp ? "on" : "off", lost, push));
        }

        // In the air the server refuses even if the client asks
        context.waitTicks(GoatCharge.COOLDOWN_TICKS);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            p.setOnGround(false);
            Vec3 before = p.getDeltaMovement();
            GoatCharge.handle(p);
            check(p.getDeltaMovement().equals(before), "no charge without ground under the feet");
            p.setOnGround(true);
        });
    }

    private void pressAbility() {
        context.getInput().pressKey(options -> Arrays.stream(options.keyMappings)
                .filter(k -> k.getName().equals("key.biosplice_chimera.dragon_breath")).findFirst().orElseThrow());
    }

    // --- Ink burst ---------------------------------------------------------------------------------------------

    private void inkBurst(ServerPlayer other) {
        clear();
        graft(Genome.GLOW_SQUID, BodySlot.TORSO);
        facePosition(0.5, 0.5, 0f);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            Mob near = create(srv, EntityTypes.HUSK, 0.5, 2.5, true);
            Mob second = create(srv, EntityTypes.HUSK, 2.5, 0.5, true);
            Mob far = create(srv, EntityTypes.HUSK, 0.5, 12.5, true);
            // Rising damage, so that each hit gets past the hurt immunity of the one before
            check(p.hurtServer(p.level(), p.damageSources().mobAttack(far), 2f) && !far.hasEffect(MobEffects.SLOWNESS),
                    "ink does not reach a distant attacker");
            check(p.hurtServer(p.level(), p.damageSources().mobAttack(near), 6f)
                    && near.hasEffect(MobEffects.SLOWNESS) && near.hasEffect(MobEffects.BLINDNESS), "ink slows and blinds the attacker");
            check(p.hurtServer(p.level(), p.damageSources().mobAttack(second), 12f) && !second.hasEffect(MobEffects.SLOWNESS),
                    "ink burst has a cooldown");
            p.setHealth(p.getMaxHealth());
        });
    }

    // --- Noticed from farther ----------------------------------------------------------------------------------

    private void conspicuous() {
        clear();
        server.runCommand("time set midnight");
        facePosition(0.5, 0.5, 0f);
        // Husk: follow range 35, so 45 blocks is out of its own range and inside the enlarged one
        Mob husk = spawn(EntityTypes.HUSK, 0.5, 45.5, false);
        server.runOnServer(srv -> husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0));
        context.waitTicks(90);
        check(server.computeOnServer(srv -> husk.getTarget() == null), "a husk 45 blocks away ignores an ordinary player");
        graft(Genome.GLOW_SQUID, BodySlot.HEAD);
        context.waitTicks(90);
        check(server.computeOnServer(srv -> husk.getTarget() == player(srv)), "Glow Squid Head: the same husk notices the player");
        server.runOnServer(srv -> player(srv).setAttached(ChimeraRegistries.CHIMERA_STATE, ChimeraState.EMPTY));
        context.waitTicks(90);
        check(server.computeOnServer(srv -> husk.getTarget() == null), "and loses interest once the graft is gone");
        server.runCommand("time set noon");
    }

    // --- Cold, regeneration, speed on land ---------------------------------------------------------------------

    private void coldRegenerationAndLandSpeed() {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runCommand("setblock 0 " + floor + " 0 minecraft:powder_snow");
        context.waitTicks(30);
        int frozen = server.computeOnServer(srv -> player(srv).getTicksFrozen());
        check(frozen > 0, "powder snow freezes an ordinary player (" + frozen + ")");
        graft(Genome.SHEEP, BodySlot.TORSO);
        context.waitTicks(60);
        check(server.computeOnServer(srv -> player(srv).getTicksFrozen()) == 0, "Sheep Torso: no freezing");
        server.runCommand("setblock 0 " + floor + " 0 minecraft:air");

        graft(Genome.MOOSHROOM, BodySlot.TORSO);
        server.runOnServer(srv -> {
            player(srv).setHealth(10f);
            player(srv).getFoodData().setFoodLevel(MobTraits.REGEN_MIN_FOOD - 1);
        });
        context.waitTicks(MobTraits.REGEN_INTERVAL_TICKS + 5);
        check(server.computeOnServer(srv -> player(srv).getHealth()) == 10f, "Mooshroom Torso: no regeneration when hungry");
        server.runOnServer(srv -> player(srv).getFoodData().setFoodLevel(20));
        context.waitTicks(MobTraits.REGEN_INTERVAL_TICKS + 5);
        check(server.computeOnServer(srv -> player(srv).getHealth()) == 10f, "respects natural_health_regeneration = false");
        server.runCommand("gamerule natural_health_regeneration true");
        server.runOnServer(srv -> player(srv).getFoodData().setFoodLevel(MobTraits.REGEN_MIN_FOOD)); // vanilla itself needs 18
        context.waitTicks(MobTraits.REGEN_INTERVAL_TICKS + 5);
        float healed = server.computeOnServer(srv -> player(srv).getHealth());
        check(healed > 10f && healed <= 12f, "Mooshroom Torso heals slowly when fed (" + healed + ")");

        double plain = server.computeOnServer(srv -> player(srv).getAttributeBaseValue(Attributes.MOVEMENT_SPEED));
        graft(Genome.GLOW_SQUID, BodySlot.TORSO);
        context.waitTicks(20);
        double land = server.computeOnServer(srv -> player(srv).getAttributeValue(Attributes.MOVEMENT_SPEED));
        server.runCommand("setblock 0 " + floor + " 0 minecraft:water");
        context.waitTicks(20);
        double water = server.computeOnServer(srv -> player(srv).getAttributeValue(Attributes.MOVEMENT_SPEED));
        server.runCommand("setblock 0 " + floor + " 0 minecraft:air");
        check(Math.abs(land - plain * 0.96) < 1e-6 && Math.abs(water - plain) < 1e-6,
                String.format("Glow Squid Torso is slower on land only (%.4f on land, %.4f in water)", land, water));
    }

    private void muleSaddle() {
        clear();
        graft(Genome.MULE, BodySlot.TORSO);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SADDLE));
            dev.biosplice.chimera.graft.ChimeraEffectHandler.handleSaddleEquip(p, p.getMainHandItem());
            check(ChimeraRegistries.getState(p).equipped().orElse(null) == EquipmentType.SADDLE && p.getMainHandItem().isEmpty(),
                    "Mule Torso accepts a Saddle");
        });
    }

    // --- Zombies: truces ---------------------------------------------------------------------------------------

    private void undeadTruce(ServerPlayer other) {
        clear();
        server.runCommand("time set midnight"); // spiders are peaceful by day
        server.runOnServer(srv -> other.snapTo(200.5, floor, 200.5));
        facePosition(0.5, 0.5, 0f);
        Mob first = spawn(EntityTypes.HUSK, 0.5, 8.5, false);
        Mob second = spawn(EntityTypes.HUSK, 3.5, 8.5, false);
        rooted(first, second);
        context.waitTicks(40);
        check(targets(first, null) && targets(second, null), "undead attack an ordinary player");

        graft(Genome.ZOMBIE, BodySlot.HEAD);
        context.waitTicks(40);
        check(server.computeOnServer(srv -> first.getTarget() == null && second.getTarget() == null),
                "Zombie Head: undead already chasing the player give up and don't start again");
        Mob spider = spawn(EntityTypes.SPIDER, -3.5, 6.5, false);
        rooted(spider);
        context.waitTicks(60);
        check(targets(spider, null), "mobs that aren't undead still attack");
        server.runOnServer(srv -> {
            spider.discard();
            LivingEntity wither = (LivingEntity) EntityTypes.WITHER.create(srv.overworld(), EntitySpawnReason.COMMAND);
            check(wither.canAttack(player(srv)), "the Wither ignores the truce");
        });

        server.runOnServer(srv -> player(srv).attack(first));
        context.waitTicks(40);
        check(targets(first, null), "an undead mob the player hit fights back");
        check(server.computeOnServer(srv -> second.getTarget() == null), "but its friends stay out of it");

        server.runOnServer(srv -> other.snapTo(3.5, floor, 4.5));
        context.waitTicks(40);
        check(targets(second, other), "the truce does not cover other players");
        server.runOnServer(srv -> other.snapTo(30.5, floor, 30.5));
        server.runCommand("time set noon");
    }

    private void zombifiedPiglinTruce() {
        for (boolean grafted : new boolean[]{false, true}) {
            clear();
            facePosition(0.5, 0.5, 0f);
            if (grafted) {
                graft(Genome.ZOMBIFIED_PIGLIN, BodySlot.HEAD);
            }
            Mob hit = spawn(EntityTypes.ZOMBIFIED_PIGLIN, 0.5, 6.5, false);
            Mob friend = spawn(EntityTypes.ZOMBIFIED_PIGLIN, 3.5, 6.5, false);
            rooted(hit, friend);
            context.waitTicks(5);
            server.runOnServer(srv -> player(srv).attack(hit));
            context.waitTicks(150); // the group is called at once and again every 4 to 6 seconds
            check(targets(hit, null), "a Zombified Piglin fights back when hit" + (grafted ? " (grafted)" : ""));
            boolean joined = targets(friend, null);
            check(joined != grafted, grafted ? "Zombified Piglin Head: the others stay neutral" : "without the graft the others join in");
        }
    }

    /** Keeps mobs where they are without switching off their AI. */
    private void rooted(Mob... mobs) {
        server.runOnServer(srv -> {
            for (Mob mob : mobs) {
                mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            }
        });
    }

    /** @param who null for the client's player */
    private boolean targets(Mob mob, ServerPlayer who) {
        return server.computeOnServer(srv -> mob.getTarget() == (who == null ? player(srv) : who));
    }

    // --- Zombies: sunlight, healing, hunger, fire --------------------------------------------------------------

    private void sunlight() {
        clear();
        server.runCommand("time set noon");
        facePosition(0.5, 0.5, 0f);
        graft(Genome.HUSK, BodySlot.HEAD);
        check(!burnsWithin(150), "Husk Head does not burn in sunlight");
        graft(Genome.ZOMBIE, BodySlot.HEAD);
        server.runCommand("item replace entity @a[limit=1,sort=nearest,x=0,y=" + floor + ",z=0] armor.head with minecraft:leather_helmet");
        check(!burnsWithin(150), "Zombie Head with a helmet does not burn");
        server.runOnServer(srv -> player(srv).getInventory().clearContent());
        check(burnsWithin(300), "Zombie Head without a helmet burns in sunlight");
        context.waitTicks(5); // for the packet
        check(context.computeOnClient(mc -> mc.player.isOnFire()), "the client sees the fire too");
        context.takeScreenshot("multiplayer_sunburn");
        server.runCommand("setblock 0 " + (floor + 4) + " 0 minecraft:stone");
        server.runOnServer(srv -> player(srv).clearFire());
        check(!burnsWithin(150), "no burning under a roof");
        server.runCommand("setblock 0 " + (floor + 4) + " 0 minecraft:air");
        server.runCommand("time set midnight");
        check(!burnsWithin(150), "no burning at night");
        server.runCommand("time set noon");
    }

    private boolean burnsWithin(int ticks) {
        for (int i = 0; i < ticks; i += 5) {
            context.waitTicks(5);
            if (server.computeOnServer(srv -> player(srv).isOnFire())) {
                return true;
            }
        }
        return false;
    }

    private void undeadHealingHungerAndFire(ServerPlayer other) {
        clear();
        facePosition(0.5, 0.5, 0f);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            p.setHealth(10f);
            MobEffects.INSTANT_HEALTH.value().applyInstantaneousEffect(p.level(), null, null, p, 0, 1.0);
            check(p.getHealth() > 10f, "Instant Health heals an ordinary player (" + p.getHealth() + ")");
            setGrafts(p, Genome.ZOMBIE, BodySlot.TORSO);
            p.setHealth(10f);
            p.setInvulnerableTime(0);
            MobEffects.INSTANT_HEALTH.value().applyInstantaneousEffect(p.level(), null, null, p, 0, 1.0);
            check(p.getHealth() < 10f, "Zombie Torso: Instant Health harms (" + p.getHealth() + ")");
            p.setHealth(10f);
            MobEffects.INSTANT_DAMAGE.value().applyInstantaneousEffect(p.level(), null, null, p, 0, 1.0);
            check(p.getHealth() > 10f, "Zombie Torso: Harming heals (" + p.getHealth() + ")");
            p.setHealth(p.getMaxHealth());

            setGrafts(p, Genome.HUSK, BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM);
            other.snapTo(2.5, floor, 0.5);
            other.setInvulnerableTime(0);
            srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack(), "gamerule pvp false");
            p.attack(other);
            check(!other.hasEffect(MobEffects.HUNGER), "PvP off: Husk Arms do nothing to other players");
            srv.getCommands().performPrefixedCommand(srv.createCommandSourceStack(), "gamerule pvp true");
            p.attack(other);
            check(other.hasEffect(MobEffects.HUNGER) && other.getEffect(MobEffects.HUNGER).getDuration() == 2 * MobTraits.HUNGER_TICKS,
                    "PvP on: Husk Arms make other players hungry, longer with both");
            other.removeAllEffects();
            other.snapTo(30.5, floor, 30.5);
        });
        graft(Genome.ZOMBIFIED_PIGLIN, BodySlot.TORSO);
        context.waitTicks(20);
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            p.setInvulnerableTime(0);
            check(!p.hurtServer(p.level(), p.damageSources().lava(), 4f), "Zombified Piglin Torso: fire and lava don't hurt");
        });
        server.runOnServer(srv -> player(srv).setAttached(ChimeraRegistries.CHIMERA_STATE, ChimeraState.EMPTY));
        context.waitTicks(80);
        check(server.computeOnServer(srv -> !player(srv).hasEffect(MobEffects.FIRE_RESISTANCE)), "and it ends with the graft");
    }

    // --- Zombies: trades ---------------------------------------------------------------------------------------

    private void worseTrades(ServerPlayer other) {
        clear();
        facePosition(0.5, 0.5, 0f);
        Villager villager = (Villager) spawn(EntityTypes.VILLAGER, 0.5, 2.5, true);
        server.runOnServer(srv -> {
            MerchantOffers offers = new MerchantOffers();
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 8), new ItemStack(Items.BREAD), 16, 1, 0.05f));
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.APPLE), 16, 1, 0.05f));
            villager.setOffers(offers);
        });
        check(pricesSeenByClient(villager).equals(List.of(8, 1)), "an ordinary player pays the normal price");
        graft(Genome.ZOMBIE_VILLAGER, BodySlot.HEAD);
        List<Integer> raised = pricesSeenByClient(villager);
        check(raised.equals(List.of(10, 2)), "Zombie Villager Head: a quarter more, at least one item " + raised);
        check(pricesSeenByClient(villager).equals(raised), "and the increase does not add up over visits");
        server.runOnServer(srv -> {
            other.snapTo(1.5, floor, 2.5);
            villager.mobInteract(other, InteractionHand.MAIN_HAND);
            check(villager.getOffers().getFirst().getCostA().getCount() == 8, "other players still pay the normal price");
            other.closeContainer();
            other.snapTo(30.5, floor, 30.5);
        });
    }

    /** Opens the trading screen, reads the prices the client was sent and closes it again. */
    private List<Integer> pricesSeenByClient(Villager villager) {
        server.runOnServer(srv -> villager.mobInteract(player(srv), InteractionHand.MAIN_HAND));
        context.waitTicks(5);
        List<Integer> prices = context.computeOnClient(mc -> mc.player.containerMenu instanceof MerchantMenu menu
                ? menu.getOffers().stream().map(o -> o.getCostA().getCount()).toList() : List.<Integer>of());
        server.runOnServer(srv -> player(srv).closeContainer());
        context.waitTicks(3);
        return prices;
    }

    // --- Helpers -----------------------------------------------------------------------------------------------

    /** The connected client's player; the second one is always added later. */
    private static ServerPlayer player(MinecraftServer srv) {
        return srv.getPlayerList().getPlayers().getFirst();
    }

    /** A second survival player without a client behind it: placed by the server like any joining player. */
    private ServerPlayer joinSecondPlayer(MinecraftServer srv) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "second_player"), false);
        ServerPlayer second = new ServerPlayer(srv, srv.overworld(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        srv.getPlayerList().placeNewPlayer(connection, second, cookie);
        // Players take no damage until their client reports that it has loaded
        second.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        second.setGameMode(GameType.SURVIVAL);
        second.snapTo(30.5, floor, 30.5);
        return second;
    }

    private void clear() {
        server.runCommand("kill @e[type=!minecraft:player]");
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            p.setAttached(ChimeraRegistries.CHIMERA_STATE, ChimeraState.EMPTY);
            p.removeAllEffects();
            p.setHealth(p.getMaxHealth());
            p.getInventory().clearContent();
        });
        context.waitTicks(3);
    }

    private void graft(Genome genome, BodySlot... slots) {
        server.runOnServer(srv -> setGrafts(player(srv), genome, slots));
        context.waitTicks(3);
    }

    private static void setGrafts(ServerPlayer player, Genome genome, BodySlot... slots) {
        ChimeraState state = ChimeraState.EMPTY;
        for (BodySlot slot : slots) {
            state = state.withGraft(slot, new GraftEntry(genome, 0L, GraftEntry.MAX_POTENCY));
        }
        player.setAttached(ChimeraRegistries.CHIMERA_STATE, state);
    }

    private void facePosition(double x, double z, float yaw) {
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            p.teleportTo(srv.overworld(), x, floor, z, java.util.Set.of(), yaw, 10f, true);
            p.fallDistance = 0;
        });
        context.waitTicks(5);
    }

    private Mob spawn(EntityType<? extends Mob> type, double x, double z, boolean noAi) {
        return server.computeOnServer(srv -> create(srv, type, x, z, noAi));
    }

    private Mob create(MinecraftServer srv, EntityType<? extends Mob> type, double x, double z, boolean noAi) {
        ServerLevel level = srv.overworld();
        Mob mob = type.create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(x, floor, z);
        mob.setNoAi(noAi);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    private static final List<String> FAILURES = new ArrayList<>();

    /** Collects failures so that one run shows all of them; {@link #runTest} fails at the end. */
    private static void check(boolean ok, String what) {
        if (!ok) {
            FAILURES.add(what);
        }
        System.out.println("[MobTraitsTest] " + (ok ? "PASS: " : "FAILED: ") + what);
    }
}
