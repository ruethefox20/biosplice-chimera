package dev.biosplice.chimera.gametest;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.ChimeraEffects;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;

/**
 * Visual regression harness: opens a real singleplayer world, grafts a genome onto every body slot
 * and captures third-person screenshots from several angles.
 *
 * <p>Run with {@code ./gradlew runClientGameTest}. Choose the genome with
 * {@code -Dchimera.visual.genome=ENDER_DRAGON} (default) or a comma-separated list. Output lands in
 * {@code build/run/clientGameTest/screenshots/}.
 */
public final class ChimeraVisualClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        String genomes = System.getProperty("chimera.visual.genome", "ENDER_DRAGON");

        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("weather clear");
            // Some Head grafts burn in sunlight, and the flames would cover the model
            world.getServer().runCommand("effect give @a minecraft:fire_resistance infinite 0 true");

            context.runOnClient(mc -> {
                mc.options.fov().set(50);
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            });

            context.getInput().pressKey(options -> options.keyToggleGui); // F1: hide HUD

            // Ungrafted reference so the player's own skin can be told apart from graft geometry.
            context.waitTicks(10);
            shot(context, "reference_front", CameraType.THIRD_PERSON_FRONT, 0f, 25f);

            for (String raw : genomes.split(",")) {
                Genome genome = Genome.valueOf(raw.trim().toUpperCase(Locale.ROOT));
                applyFullGraft(world, genome);
                context.waitTicks(10);
                captureAngles(context, genome.name().toLowerCase(Locale.ROOT));
            }
        }
    }

    private static void applyFullGraft(TestSingleplayerContext world, Genome genome) {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().get(0); // singleplayer host
            ChimeraState state = ChimeraState.EMPTY;
            long tick = server.overworld().getGameTime();
            for (BodySlot slot : BodySlot.values()) {
                if (ChimeraEffects.supports(slot, genome)) {
                    state = state.withGraft(slot, new GraftEntry(genome, tick, GraftEntry.MAX_POTENCY));
                }
            }
            player.setAttached(ChimeraRegistries.CHIMERA_STATE, state);
        });
    }

    /** yaw = view yaw relative to the (held) body yaw; camera is in front for THIRD_PERSON_FRONT. */
    private static void captureAngles(ClientGameTestContext context, String name) {
        shot(context, name + "_front", CameraType.THIRD_PERSON_FRONT, 0f, 25f);
        shot(context, name + "_front_left", CameraType.THIRD_PERSON_FRONT, 45f, 25f);
        shot(context, name + "_front_right", CameraType.THIRD_PERSON_FRONT, -45f, 25f);
        shot(context, name + "_back", CameraType.THIRD_PERSON_BACK, 0f, 25f);
        shot(context, name + "_back_left", CameraType.THIRD_PERSON_BACK, 45f, 25f);
    }

    private static void shot(ClientGameTestContext context, String name, CameraType camera, float yawOffset, float pitch) {
        context.runOnClient(mc -> {
            mc.options.setCameraType(camera);
            mc.player.setYRot(0f);
            mc.player.setYHeadRot(0f);
            mc.player.yBodyRot = 0f;
            mc.player.yBodyRotO = 0f;
        });
        context.waitTicks(5);
        context.runOnClient(mc -> {
            // Turn only the view/head: the body stays at yaw 0 (within the vanilla 50 deg head-turn clamp),
            // so the orbiting third-person camera sees the body from an angle.
            mc.player.setYRot(yawOffset);
            mc.player.yRotO = yawOffset;
            mc.player.setYHeadRot(yawOffset);
            mc.player.yHeadRotO = yawOffset;
            mc.player.setXRot(pitch);
            mc.player.xRotO = pitch;
            mc.player.yBodyRot = 0f;
            mc.player.yBodyRotO = 0f;
        });
        context.waitTicks(2);
        context.takeScreenshot(name);
    }
}
