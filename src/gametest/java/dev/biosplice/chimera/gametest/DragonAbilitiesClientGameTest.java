package dev.biosplice.chimera.gametest;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.client.ClientHeadAbilities;
import dev.biosplice.chimera.graft.DragonWings;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.graft.Trait;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import dev.biosplice.registry.BioSpliceRegistries;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;

/**
 * Functional checks for the Ender Dragon abilities in a real client + integrated server:
 * Dragon Breath ignition/cooldown, sprint-jump takeoff + glide deploy, glide caps (and no crash past the tick-20
 * elytra-durability step), rocket boosting within the rocket ceiling, the Dragon Head recipe, plus screenshots.
 */
public final class DragonAbilitiesClientGameTest implements FabricClientGameTest {
    private static final double EPS = 1.0e-4;

    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();
            server.runCommand("time set noon");
            server.runCommand("weather clear");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("effect give @a minecraft:resistance infinite 255 true");
            server.runCommand("effect give @a minecraft:saturation infinite 255 true");
            graftDragonEverywhere(world);
            context.runOnClient(mc -> {
                mc.options.fov().set(50);
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            });
            context.waitTicks(20);
            // Another test in this client may have hidden the HUD with F1; the breath shot should show the cooldown bar
            if (context.computeOnClient(mc -> mc.gui.hud.isHidden())) {
                context.getInput().pressKey(options -> options.keyToggleGui);
                context.waitTicks(2);
            }

            checkRecipe(world);
            checkBreath(context, world);
            checkLaunchReachesClient(context, world);
            graftDragonEverywhere(world);
            context.waitTicks(20);
            checkTakeoff(context, world);
            checkHighGlideCapsAndFireworks(context, world);
            checkHornsHiddenUnderDragonHead(context, world);
        }
    }

    private static void graftDragonEverywhere(TestSingleplayerContext world) {
        world.getServer().runOnServer(srv -> {
            ServerPlayer player = srv.getPlayerList().getPlayers().get(0);
            ChimeraState state = ChimeraState.EMPTY;
            for (BodySlot slot : BodySlot.values()) {
                state = state.withGraft(slot, new GraftEntry(Genome.ENDER_DRAGON, 0L, GraftEntry.MAX_POTENCY));
            }
            player.setAttached(ChimeraRegistries.CHIMERA_STATE, state);
        });
    }

    private static void checkRecipe(TestSingleplayerContext world) {
        boolean present = world.getServer().computeOnServer(srv -> srv.getRecipeManager().byKey(
                ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath("biosplice_chimera", "dragon_head")))
                .isPresent());
        check(present, "recipe biosplice_chimera:dragon_head loaded");

        // Real recipe lookup on the grid contents: result is a Dragon Head and the vial leaves a Dirty Vial behind
        String outcome = world.getServer().computeOnServer(srv -> {
            CraftingInput input = CraftingInput.of(2, 1, List.of(
                    new ItemStack(Items.SKELETON_SKULL), new ItemStack(ChimeraRegistries.DRAGON_BREATH_VIAL)));
            var holder = srv.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, srv.overworld());
            if (holder.isEmpty()) {
                return "no recipe matched";
            }
            ItemStack result = holder.get().value().assemble(input);
            List<ItemStack> remaining = holder.get().value().getRemainingItems(input);
            boolean dirty = remaining.stream().anyMatch(st -> st.is(BioSpliceRegistries.DIRTY_VIAL));
            return result.is(Items.DRAGON_HEAD) && dirty ? "ok" : ("result=" + result + " remaining=" + remaining);
        });
        check("ok".equals(outcome), "Dragon Head craft returns a biosplice:dirty_vial (" + outcome + ")");
    }

    private static void checkBreath(ClientGameTestContext context, TestSingleplayerContext world) {
        var server = world.getServer();
        server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 0");
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
        context.waitTicks(5);
        server.runCommand("execute as @p at @s run summon minecraft:pig ^ ^ ^3 {NoAI:1b}");
        context.waitTicks(5);
        context.getInput().pressKey(options -> findKey(options, "key.biosplice_chimera.dragon_breath"));
        context.waitTicks(8);
        context.takeScreenshot("dragon_breath_hud");
        boolean onFire = server.computeOnServer(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
            List<Pig> pigs = p.level().getEntitiesOfClass(Pig.class, p.getBoundingBox().inflate(8), Pig::isNoAi);
            return !pigs.isEmpty() && pigs.get(0).isOnFire();
        });
        check(onFire, "Dragon Breath set the pig in the cone on fire");
        long remaining = context.computeOnClient(mc -> ClientHeadAbilities.ticksRemaining(mc, Trait.DRAGON_BREATH));
        check(remaining > 0, "breath cooldown synced to client (remaining=" + remaining + " ticks)");
        server.runCommand("kill @e[type=minecraft:pig]");
    }

    /** Players move on their own client, so the launch only happens if the server's velocity gets there. */
    private static void checkLaunchReachesClient(ClientGameTestContext context, TestSingleplayerContext world) {
        double[] plain = sprintJump(context, world, ChimeraState.EMPTY);
        // Wings alone: no Leg grafts that raise the jump itself
        double[] winged = sprintJump(context, world, ChimeraState.EMPTY.withGraft(BodySlot.TORSO,
                new GraftEntry(Genome.ENDER_DRAGON, 0L, GraftEntry.MAX_POTENCY)));
        check(plain[0] < 0.42 + EPS, String.format("plain sprint-jump rises at most at jump speed (%.3f b/t)", plain[0]));
        check(winged[0] > 0.45, String.format("client receives the upward launch (%.3f b/t, plain jump %.3f)", winged[0], plain[0]));
        check(winged[1] > plain[1] + 0.15,
                String.format("client receives the forward launch (%.3f b/t, plain jump %.3f)", winged[1], plain[1]));
        check(winged[2] > plain[2] + 1.0,
                String.format("wings lift the player higher than a plain jump (+%.2f blocks, plain jump +%.2f)", winged[2], plain[2]));
    }

    /** Fastest rise and horizontal speed on the client before the wings open, then the peak height. */
    private static double[] sprintJump(ClientGameTestContext context, TestSingleplayerContext world, ChimeraState state) {
        world.getServer().runOnServer(srv -> srv.getPlayerList().getPlayers().get(0)
                .setAttached(ChimeraRegistries.CHIMERA_STATE, state));
        context.waitTicks(20);
        double startY = context.computeOnClient(mc -> mc.player.getY());
        context.getInput().holdKey(options -> options.keyUp);
        context.getInput().holdKey(options -> options.keySprint);
        context.waitTicks(10);
        context.getInput().holdKey(options -> options.keyJump);
        double rise = 0;
        double forward = 0;
        double peak = 0;
        for (int i = 0; i < 25; i++) {
            context.waitTick();
            if (i == 2) {
                context.getInput().releaseKey(options -> options.keyJump);
            }
            Vec3 v = context.computeOnClient(mc -> mc.player.getDeltaMovement());
            if (!context.computeOnClient(mc -> mc.player.isFallFlying())) {
                rise = Math.max(rise, v.y);
                forward = Math.max(forward, v.horizontalDistance());
            }
            peak = Math.max(peak, context.computeOnClient(mc -> mc.player.getY()) - startY);
        }
        context.getInput().releaseKey(options -> options.keyUp);
        context.getInput().releaseKey(options -> options.keySprint);
        context.waitTicks(60); // land
        return new double[]{rise, forward, peak};
    }

    private static void checkTakeoff(ClientGameTestContext context, TestSingleplayerContext world) {
        double startY = context.computeOnClient(mc -> mc.player.getY());
        context.getInput().holdKey(options -> options.keyUp);
        context.getInput().holdKey(options -> options.keySprint);
        context.waitTicks(10);
        context.getInput().holdKeyFor(options -> options.keyJump, 3); // movement reads "held", not clicks
        double peak = startY;
        boolean glided = false;
        for (int i = 0; i < 30; i++) {
            context.waitTick();
            peak = Math.max(peak, context.computeOnClient(mc -> mc.player.getY()));
            boolean serverGliding = world.getServer().computeOnServer(srv -> srv.getPlayerList().getPlayers().get(0).isFallFlying());
            glided |= serverGliding;
            if (i == 8) {
                context.takeScreenshot("dragon_takeoff_glide");
            }
        }
        context.getInput().releaseKey(options -> options.keyUp);
        context.getInput().releaseKey(options -> options.keySprint);
        check(peak - startY > 1.6, String.format("sprint-jump takeoff lifted the player (peak +%.2f blocks; plain jump ~1.25)", peak - startY));
        check(glided, "wings deployed into a server-confirmed glide after takeoff");
        context.waitTicks(40);
    }

    private static void checkHighGlideCapsAndFireworks(ClientGameTestContext context, TestSingleplayerContext world) {
        var server = world.getServer();
        server.runCommand("execute as @p at @s run tp @s ~ ~60 ~ 0 25");
        context.waitTicks(3);
        context.getInput().holdKeyFor(options -> options.keyJump, 3); // movement reads "held", not clicks
        context.waitTicks(2);
        check(context.computeOnClient(mc -> mc.player.isFallFlying()), "mid-air jump deploys dragon wings");

        double maxH = 0;
        double maxVyAfterGrace = -1;
        for (int i = 0; i < 70; i++) { // well past fallFlyTicks 20 (vanilla's elytra-durability step)
            context.waitTick();
            Vec3 v = context.computeOnClient(mc -> mc.player.getDeltaMovement());
            int flyTicks = context.computeOnClient(mc -> mc.player.getFallFlyingTicks());
            boolean wingGliding = context.computeOnClient(mc -> DragonWings.isWingGliding(mc.player));
            if (!wingGliding) {
                break;
            }
            if (i < 40) {
                maxH = Math.max(maxH, v.horizontalDistance()); // natural glide only (before the forced over-speed)
            }
            if (flyTicks > DragonWings.CLIMB_GRACE_TICKS + 1) {
                maxVyAfterGrace = Math.max(maxVyAfterGrace, v.y);
            }
            if (i == 30) {
                context.takeScreenshot("dragon_high_glide");
            }
            if (i == 40) {
                // Natural glides rarely reach the cap, so force an over-speed, climbing velocity mid-glide and let one
                // real movement tick (vanilla travelFallFlying + our cap mixin) run on it.
                context.runOnClient(mc -> mc.player.setDeltaMovement(2.5, 0.5, 0.0));
                context.waitTick();
                Vec3 capped = context.computeOnClient(mc -> mc.player.getDeltaMovement());
                check(capped.horizontalDistance() < 2.5 && capped.horizontalDistance() > DragonWings.MAX_HORIZONTAL_SPEED,
                        String.format("forced 2.5 b/t bleeds instead of snapping (%.3f b/t after 1 tick)", capped.horizontalDistance()));
                check(capped.y <= -DragonWings.MIN_SINK_SPEED + EPS,
                        String.format("forced climb (+0.5) clamped to sink (vy %.3f)", capped.y));
                context.waitTicks(25);
                double settled = context.computeOnClient(mc -> mc.player.getDeltaMovement().horizontalDistance());
                check(settled <= DragonWings.MAX_HORIZONTAL_SPEED + EPS,
                        String.format("over-speed bled back to the unpowered cap (%.3f b/t)", settled));
            }
        }
        int serverFlyTicks = server.computeOnServer(srv -> srv.getPlayerList().getPlayers().get(0).getFallFlyingTicks());
        check(serverFlyTicks > 25, "server glided past tick 20 without the elytra-durability crash (fallFlyTicks=" + serverFlyTicks + ")");
        check(maxH <= DragonWings.MAX_HORIZONTAL_SPEED + EPS, String.format("horizontal speed capped (max %.3f b/t)", maxH));
        check(maxVyAfterGrace <= -DragonWings.MIN_SINK_SPEED + EPS, String.format("always sinking after launch window (max vy %.3f)", maxVyAfterGrace));

        // Firework rockets boost a wings-only glide like an elytra, up to the rocket ceiling
        server.runCommand("execute as @p at @s run tp @s ~ ~40 ~");
        context.waitTicks(3);
        context.getInput().holdKeyFor(options -> options.keyJump, 3);
        context.waitTicks(3);
        context.runOnClient(mc -> mc.player.setXRot(0f));
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:firework_rocket 4");
        context.waitTicks(2);
        context.getInput().pressKey(options -> options.keyUse); // the Use binding (pressMouse(1) never fired an item use)
        double maxBoosted = 0;
        for (int i = 0; i < 20; i++) {
            context.waitTick();
            context.runOnClient(mc -> mc.player.setXRot(0f));
            maxBoosted = Math.max(maxBoosted, context.computeOnClient(mc -> mc.player.getDeltaMovement().horizontalDistance()));
            if (i == 10) {
                context.takeScreenshot("dragon_rocket_boost");
            }
        }
        boolean rocketSeen = context.computeOnClient(mc -> DragonWings.isRocketBoosted(mc.player));
        check(maxBoosted > DragonWings.MAX_HORIZONTAL_SPEED + 0.2,
                String.format("rocket boosts past the unpowered cap (max %.3f b/t)", maxBoosted));
        check(maxBoosted <= DragonWings.ROCKET_MAX_HORIZONTAL_SPEED + EPS,
                String.format("rocket boost stays within the rocket ceiling (max %.3f b/t <= %.1f)", maxBoosted, DragonWings.ROCKET_MAX_HORIZONTAL_SPEED));
        check(rocketSeen, "rocket boost registered on the gliding player");
        context.waitTicks(45); // rocket burns out (~1-2 s) + carry window + bleed
        boolean stillGliding = context.computeOnClient(mc -> DragonWings.isWingGliding(mc.player));
        double after = context.computeOnClient(mc -> mc.player.getDeltaMovement().horizontalDistance());
        check(!stillGliding || after <= DragonWings.MAX_HORIZONTAL_SPEED + EPS,
                String.format("after the rocket, speed returns to the unpowered cap (%.3f b/t)", after));
        server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
        context.waitTicks(120); // land
    }

    private static void checkHornsHiddenUnderDragonHead(ClientGameTestContext context, TestSingleplayerContext world) {
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        world.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 20");
        context.waitTicks(5);
        context.takeScreenshot("dragon_torso_front");
        world.getServer().runCommand("item replace entity @p armor.head with minecraft:dragon_head");
        context.waitTicks(5);
        context.takeScreenshot("dragon_head_worn_front");
        world.getServer().runCommand("item replace entity @p armor.head with minecraft:air");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(5);
        context.takeScreenshot("dragon_torso_back");
    }

    private static KeyMapping findKey(Options options, String name) {
        return Arrays.stream(options.keyMappings).filter(k -> k.getName().equals(name)).findFirst()
                .orElseThrow(() -> new AssertionError("key mapping not registered: " + name));
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError("FAILED: " + what);
        }
        System.out.println("[DragonAbilitiesTest] PASS: " + what);
    }
}
