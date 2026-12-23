package dev.biosplice.chimera.gametest;

import com.mojang.authlib.GameProfile;
import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.ChimeraEffectHandler;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.level.GameType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

/**
 * Base of the genome tests that run on a real dedicated server with a client connected over the network, plus a second
 * player on the server. What matters is always read from the server's side; the client only presses keys.
 */
public abstract class MultiplayerGameTest implements FabricClientGameTest {
    /** Superflat floor surface in the test world, found at start. */
    protected int floor;
    protected ClientGameTestContext context;
    protected TestDedicatedServerContext server;
    private final List<String> failures = new ArrayList<>();

    protected abstract void runChecks(ServerPlayer other);

    @Override
    public final void runTest(ClientGameTestContext context) {
        this.context = context;
        Properties properties = new Properties();
        properties.setProperty("allow-flight", "false"); // the server must accept grafted movement without this
        // Another port lets two parts of the tests run at the same time from two copies of the project
        properties.setProperty("server-port", System.getProperty("chimera.test.port", "25565"));
        try (TestDedicatedServerContext server = context.worldBuilder().createServer(properties);
             TestDedicatedServerConnection connection = server.connect()) {
            this.server = server;
            connection.waitForChunksRender();
            check(server.computeOnServer(MinecraftServer::isDedicatedServer), "running against a dedicated server");
            server.runCommand("time set noon");
            server.runCommand("weather clear");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule natural_health_regeneration false");
            server.runCommand("difficulty normal"); // mob damage as written
            server.runCommand("gamemode survival @a");
            this.floor = server.computeOnServer(srv -> player(srv).getBlockY());
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));

            ServerPlayer other = server.computeOnServer(this::joinSecondPlayer);
            try {
                runChecks(other);
            } finally {
                server.runOnServer(srv -> srv.getPlayerList().remove(other));
            }
        }
        if (!this.failures.isEmpty()) {
            throw new AssertionError(this.failures.size() + " checks failed: " + String.join("; ", this.failures));
        }
    }

    /** The connected client's player; the second one is always added later. */
    protected static ServerPlayer player(MinecraftServer srv) {
        return srv.getPlayerList().getPlayers().getFirst();
    }

    /** A second survival player without a client behind it: placed by the server like any joining player. */
    protected ServerPlayer joinSecondPlayer(MinecraftServer srv) {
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

    protected void clear() {
        if (!server.computeOnServer(srv -> player(srv).isAlive())) {
            throw new AssertionError("the player died in the part before; failed so far: " + this.failures);
        }
        server.runCommand("kill @e[type=!minecraft:player]");
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            p.setAttached(ChimeraRegistries.CHIMERA_STATE, ChimeraState.EMPTY);
            p.removeAllEffects();
            // Otherwise the last graft's maximum health would count for up to 15 more ticks
            ChimeraEffectHandler.reconcilePlayerState(p, false);
            p.setHealth(p.getMaxHealth());
            p.getInventory().clearContent();
        });
        context.waitTicks(3);
    }

    protected void graft(Genome genome, BodySlot... slots) {
        server.runOnServer(srv -> setGrafts(player(srv), genome, slots));
        context.waitTicks(3);
    }

    protected static void setGrafts(ServerPlayer player, Genome genome, BodySlot... slots) {
        ChimeraState state = ChimeraState.EMPTY;
        for (BodySlot slot : slots) {
            state = state.withGraft(slot, new GraftEntry(genome, 0L, GraftEntry.MAX_POTENCY));
        }
        player.setAttached(ChimeraRegistries.CHIMERA_STATE, state);
    }

    protected void facePosition(double x, double z, float yaw) {
        server.runOnServer(srv -> {
            ServerPlayer p = player(srv);
            p.teleportTo(srv.overworld(), x, floor, z, java.util.Set.of(), yaw, 10f, true);
            p.fallDistance = 0;
        });
        context.waitTicks(5);
    }

    protected Mob spawn(EntityType<? extends Mob> type, double x, double z, boolean noAi) {
        return server.computeOnServer(srv -> create(srv, type, x, z, noAi));
    }

    protected Mob create(MinecraftServer srv, EntityType<? extends Mob> type, double x, double z, boolean noAi) {
        ServerLevel level = srv.overworld();
        Mob mob = type.create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(x, floor, z);
        mob.setNoAi(noAi);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    protected void pressAbility() {
        context.getInput().pressKey(options -> Arrays.stream(options.keyMappings)
                .filter(k -> k.getName().equals("key.biosplice_chimera.dragon_breath")).findFirst().orElseThrow());
    }

    /** Keeps mobs where they are without switching off their AI. */
    protected void rooted(Mob... mobs) {
        server.runOnServer(srv -> {
            for (Mob mob : mobs) {
                mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            }
        });
    }

    /** @param who null for the client's player */
    protected boolean targets(Mob mob, ServerPlayer who) {
        return server.computeOnServer(srv -> mob.getTarget() == (who == null ? player(srv) : who));
    }

    protected boolean burnsWithin(int ticks) {
        for (int i = 0; i < ticks; i += 5) {
            context.waitTicks(5);
            if (server.computeOnServer(srv -> player(srv).isOnFire())) {
                return true;
            }
        }
        return false;
    }

    /** Health the victim, first healed and out of its hit immunity, loses to one hit. */
    protected static float lost(LivingEntity victim, DamageSource source, float amount) {
        victim.setHealth(victim.getMaxHealth());
        vulnerable(victim);
        victim.hurtServer((ServerLevel) victim.level(), source, amount);
        return victim.getMaxHealth() - victim.getHealth();
    }

    protected static void vulnerable(LivingEntity victim) {
        victim.setInvulnerableTime(0);
        victim.damageCooldownTime = 0;
    }

    /** Opens the trading screen, reads the prices the client was sent and closes it again. */
    protected List<Integer> pricesSeenByClient(Villager villager) {
        server.runOnServer(srv -> villager.mobInteract(player(srv), InteractionHand.MAIN_HAND));
        context.waitTicks(5);
        List<Integer> prices = context.computeOnClient(mc -> mc.player.containerMenu instanceof MerchantMenu menu
                ? menu.getOffers().stream().map(o -> o.getCostA().getCount()).toList() : List.<Integer>of());
        server.runOnServer(srv -> player(srv).closeContainer());
        context.waitTicks(3);
        return prices;
    }

    protected float health() {
        return server.computeOnServer(srv -> player(srv).getHealth());
    }

    protected float maxHealth() {
        return server.computeOnServer(srv -> player(srv).getMaxHealth());
    }

    protected static boolean isHurt(LivingEntity e) {
        return e.getHealth() < e.getMaxHealth();
    }

    /** Collects failures so that one run shows all of them; {@link #runTest} fails at the end. */
    protected void check(boolean ok, String what) {
        if (!ok) {
            this.failures.add(what);
        }
        System.out.println("[" + getClass().getSimpleName().replace("ClientGameTest", "") + "] " + (ok ? "PASS: " : "FAILED: ") + what);
    }
}
