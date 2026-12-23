package dev.biosplice.chimera.gametest;

import dev.biosplice.chimera.ChimeraConfig;
import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.EquipmentType;
import dev.biosplice.chimera.state.GraftEntry;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Real death + respawn: a full Chimera state (grafts, Dark/White Ooze corruption, absorbed history, Saddle) must be
 * identical afterwards on the server AND on the client (station/HUD/attachments read the client copy).
 */
public final class ChimeraDeathPersistenceClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            server.runCommand("gamemode survival @a");
            server.runCommand("gamerule keep_inventory false");

            Map<BodySlot, GraftEntry> grafts = new EnumMap<>(BodySlot.class);
            grafts.put(BodySlot.HEAD, new GraftEntry(Genome.WOLF, 0L));
            grafts.put(BodySlot.TORSO, new GraftEntry(Genome.HORSE, 0L));
            grafts.put(BodySlot.TAIL, new GraftEntry(Genome.FOX, 0L));
            ChimeraState expected = new ChimeraState(grafts, 40, 15, List.of(Genome.WOLF, Genome.HORSE, Genome.FOX),
                    Optional.of(EquipmentType.SADDLE));

            server.runOnServer(srv -> srv.getPlayerList().getPlayers().get(0)
                    .setAttached(ChimeraRegistries.CHIMERA_STATE, expected));
            context.waitTicks(10);
            check(expected.equals(clientState(context)), "before death: client has the full state");
            int instabilityBefore = clientState(context).instability();

            dieAndRespawn(context, server);

            ChimeraState serverAfter = server.computeOnServer(srv -> ChimeraRegistries.getState(srv.getPlayerList().getPlayers().get(0)));
            ChimeraState clientAfter = clientState(context);
            System.out.println("[DeathPersistenceTest] server after respawn: " + describe(serverAfter));
            System.out.println("[DeathPersistenceTest] client after respawn: " + describe(clientAfter));
            check(expected.equals(serverAfter), "after respawn: SERVER state intact");
            check(expected.equals(clientAfter), "after respawn: CLIENT state intact (station/HUD/attachments)");
            check(clientAfter.instability() == instabilityBefore, "Instability unchanged (" + instabilityBefore + ")");

            // --- persistOnDeath OFF: grafts reset, the equipped Saddle is a real item (drops / kept like equipment) ---
            ChimeraState saddled = new ChimeraState(Map.of(BodySlot.TORSO, new GraftEntry(Genome.HORSE, 0L)), 0, 0,
                    List.of(), Optional.of(EquipmentType.SADDLE), List.of(Genome.ENDER_DRAGON, Genome.WOLF));
            try {
                server.runOnServer(srv -> ChimeraConfig.get().persistOnDeath = false);

                // keepInventory off: the Saddle drops in the world at the death spot
                setState(server, saddled);
                context.waitTicks(5);
                Vec3 deathPos = server.computeOnServer(srv -> srv.getPlayerList().getPlayers().get(0).position());
                server.runCommand("kill @a");
                context.waitForScreen(DeathScreen.class);
                context.waitTicks(5);
                int droppedSaddles = server.computeOnServer(srv -> srv.overworld().getEntitiesOfClass(ItemEntity.class,
                        new AABB(deathPos, deathPos).inflate(6), e -> e.getItem().is(Items.SADDLE)).size());
                check(droppedSaddles == 1, "persistOnDeath off, keepInventory off: Saddle dropped as an item (" + droppedSaddles + ")");
                respawn(context);
                ChimeraState afterOff = clientState(context);
                check(resetExceptDiscoveries(afterOff), "persistOnDeath off: grafts/corruption/absorbed/equipment reset after respawn");
                check(afterOff.splicedHistory().containsAll(List.of(Genome.HORSE, Genome.ENDER_DRAGON, Genome.WOLF)),
                        "persistOnDeath off: 'ever spliced' discoveries survive death (client " + afterOff.splicedHistory() + ")");
                // The new player may respawn on top of the item and pick it up, so count both places
                int onGround = server.computeOnServer(srv -> srv.overworld().getEntitiesOfClass(ItemEntity.class,
                        new AABB(deathPos, deathPos).inflate(64), e -> e.getItem().is(Items.SADDLE)).size());
                int carried = inventorySaddles(server);
                check(onGround + carried == 1, "dropped Saddle not duplicated (" + onGround + " on the ground, " + carried + " picked up)");
                server.runCommand("clear @a");
                server.runCommand("kill @e[type=minecraft:item]");

                // keepInventory on: the Saddle is kept (handed back into the inventory), not dropped or deleted
                server.runCommand("gamerule keep_inventory true");
                setState(server, saddled);
                context.waitTicks(5);
                server.runCommand("kill @a");
                context.waitForScreen(DeathScreen.class);
                context.waitTicks(5);
                int droppedWithKeep = server.computeOnServer(srv -> srv.overworld().getEntitiesOfClass(ItemEntity.class,
                        new AABB(deathPos, deathPos).inflate(64), e -> e.getItem().is(Items.SADDLE)).size());
                check(droppedWithKeep == 0, "keepInventory on: Saddle not dropped (" + droppedWithKeep + ")");
                respawn(context);
                check(inventorySaddles(server) == 1, "keepInventory on: Saddle returned to the inventory");
                ChimeraState afterKeep = clientState(context);
                check(resetExceptDiscoveries(afterKeep), "keepInventory on, persistOnDeath off: grafts still reset");
                check(afterKeep.hasEverSpliced(Genome.HORSE), "keepInventory on: discoveries survive too");
            } finally {
                server.runOnServer(srv -> ChimeraConfig.get().persistOnDeath = true);
                server.runCommand("gamerule keep_inventory false");
            }
        }
    }

    private static boolean resetExceptDiscoveries(ChimeraState s) {
        return s.grafts().isEmpty() && s.corruption() == 0 && s.whiteCorruption() == 0
                && s.absorbedHistory().isEmpty() && s.equipped().isEmpty();
    }

    private static void setState(TestServerContext server, ChimeraState state) {
        server.runOnServer(srv -> srv.getPlayerList().getPlayers().get(0).setAttached(ChimeraRegistries.CHIMERA_STATE, state));
    }

    private static int inventorySaddles(TestServerContext server) {
        return server.computeOnServer(srv -> {
            var inv = srv.getPlayerList().getPlayers().get(0).getInventory();
            int n = 0;
            for (int i = 0; i < inv.getContainerSize(); i++) {
                if (inv.getItem(i).is(Items.SADDLE)) {
                    n += inv.getItem(i).getCount();
                }
            }
            return n;
        });
    }

    private static void dieAndRespawn(ClientGameTestContext context, TestServerContext server) {
        server.runCommand("kill @a");
        context.waitForScreen(DeathScreen.class);
        respawn(context);
    }

    private static void respawn(ClientGameTestContext context) {
        context.waitTicks(25); // DeathScreen enables its buttons after a short delay
        // Respawn keeps the entity id but replaces the LocalPlayer object, so track the instance itself
        Object playerBefore = context.computeOnClient(mc -> mc.player);
        context.clickScreenButton("deathScreen.respawn");
        context.waitFor(mc -> mc.player != null && mc.player != playerBefore && mc.player.isAlive()
                && mc.gui.screen() == null);
        context.waitTicks(20);
    }

    private static ChimeraState clientState(ClientGameTestContext context) {
        return context.computeOnClient(mc -> ChimeraRegistries.getState(mc.player));
    }

    private static String describe(ChimeraState s) {
        return "grafts=" + s.grafts().keySet() + " dark=" + s.corruption() + " white=" + s.whiteCorruption()
                + " absorbed=" + s.absorbedHistory() + " equipped=" + s.equipped() + " instability=" + s.instability();
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError("FAILED: " + what);
        }
        System.out.println("[DeathPersistenceTest] PASS: " + what);
    }
}
