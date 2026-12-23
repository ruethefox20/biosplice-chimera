package dev.biosplice.chimera.gametest;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.client.VanillaMobPartCache;
import dev.biosplice.chimera.graft.ChimeraEffectHandler;
import dev.biosplice.chimera.graft.DragonAbilities;
import dev.biosplice.chimera.graft.DragonWings;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import dev.biosplice.dna.DnaVialComponent;
import dev.biosplice.registry.BioSpliceRegistries;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.CreativeModeTabs;
import org.joml.Matrix4f;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

/**
 * In-game half of the genome snapshot ({@code golden/ingame.txt}, recorded before genomes became data-driven): the
 * modifiers a live player really gets per slot, passive effects, dragon hooks, creative vials and every baked limb.
 * Covers the 34 genomes that existed then. Re-record only for an intended change ({@code -PwriteGolden}).
 */
public final class GenomeParityClientGameTest implements FabricClientGameTest {
    private static final int ORIGINAL_COUNT = 34;

    @Override
    public void runTest(ClientGameTestContext context) {
        List<Genome> genomes = List.of(Genome.values()).subList(0, ORIGINAL_COUNT);
        List<String> out = new ArrayList<>();
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            TestServerContext server = world.getServer();
            server.runCommand("gamemode survival @a");
            server.runCommand("difficulty peaceful");
            server.runCommand("tick rate 100"); // same tick counts, less waiting

            // Real attribute modifiers, one slot at a time. Switching genome without clearing also proves that the
            // previous genome's modifiers are removed.
            out.addAll(server.computeOnServer(srv -> {
                ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
                List<String> lines = new ArrayList<>();
                for (BodySlot slot : BodySlot.values()) {
                    for (Genome g : genomes) {
                        graft(p, ChimeraState.EMPTY.withGraft(slot, new GraftEntry(g, 0L)));
                        lines.add("MODS " + slot.getSerializedName() + "/" + g.getSerializedName() + " " + mods(p));
                    }
                }
                graft(p, ChimeraState.EMPTY.withGraft(BodySlot.TORSO, new GraftEntry(Genome.ENDER_DRAGON, 0L, 40)));
                lines.add("MODS potency40 " + mods(p));
                ChimeraEffectHandler.reconcilePlayerState(p, true);
                lines.add("MODS suppressed " + mods(p));
                graft(p, ChimeraState.EMPTY);
                lines.add("MODS empty " + mods(p));
                return lines;
            }));

            // Passive effects and ability hooks with a full-body graft, through the real server tick
            for (Genome g : genomes) {
                server.runOnServer(srv -> {
                    ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
                    p.removeAllEffects();
                    p.setAttached(ChimeraRegistries.CHIMERA_STATE, full(g));
                });
                context.waitTicks(17);
                out.add("PASSIVE " + g.getSerializedName() + " " + server.computeOnServer(srv -> {
                    ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
                    return effects(p) + " wings=" + DragonWings.hasDragonWings(p)
                            + " breath=" + (DragonAbilities.dragonHead(p) != null);
                }));
            }

            // Slow periodic hooks: watch for the effect instead of sampling, so timing can't hide it
            out.add("BLINDNESS dark_ooze " + sees(context, server, Genome.DARK_OOZE, "minecraft:blindness"));
            out.add("BLINDNESS white_ooze " + sees(context, server, Genome.WHITE_OOZE, "minecraft:blindness"));
            out.add("ECHOLOCATION bat " + mobGlows(context, server, Genome.BAT));
            out.add("ECHOLOCATION wolf " + mobGlows(context, server, Genome.WOLF));
            out.add("SNEAK_GLIDE bat " + sneakGlides(context, server, Genome.BAT));
            out.add("SNEAK_GLIDE cat " + sneakGlides(context, server, Genome.CAT));

            out.addAll(context.computeOnClient(mc -> {
                List<String> lines = new ArrayList<>();
                TreeSet<String> vials = new TreeSet<>(); // BioSplice's own order differs per launch
                CreativeModeTabs.tryRebuildTabContents(mc.level.enabledFeatures(), true, mc.level.registryAccess());
                BuiltInRegistries.CREATIVE_MODE_TAB.getValue(BioSpliceRegistries.id("main")).getDisplayItems().forEach(s -> {
                    DnaVialComponent vial = s.get(BioSpliceRegistries.DNA_VIAL_COMPONENT);
                    if (s.is(BioSpliceRegistries.DNA_VIAL) && vial != null && vial.mobId() != null
                            && genomes.contains(Genome.byName(vial.mobId().getPath()))) {
                        vials.add("CREATIVE_VIAL " + vial.mobId() + " purity=" + vial.purity());
                    }
                });
                lines.addAll(vials);
                for (Genome g : genomes) {
                    for (BodySlot slot : BodySlot.values()) {
                        for (VanillaMobPartCache.ResolvedLimb l : VanillaMobPartCache.getAll(slot, g)) {
                            lines.add("LIMB " + g.getSerializedName() + "/" + slot.getSerializedName() + " " + limb(l));
                        }
                    }
                    VanillaMobPartCache.ResolvedLimb saddle = VanillaMobPartCache.getSaddleFor(g);
                    if (saddle != null) {
                        lines.add("SADDLE " + g.getSerializedName() + " " + limb(saddle));
                    }
                }
                return lines;
            }));
        }
        compareOrWrite(out);
    }

    private static ChimeraState full(Genome g) {
        ChimeraState s = ChimeraState.EMPTY;
        for (BodySlot slot : BodySlot.values()) {
            s = s.withGraft(slot, new GraftEntry(g, 0L));
        }
        return s;
    }

    private static void graft(ServerPlayer p, ChimeraState s) {
        p.setAttached(ChimeraRegistries.CHIMERA_STATE, s);
        ChimeraEffectHandler.reconcilePlayerState(p, false);
    }

    private static String mods(ServerPlayer p) {
        TreeSet<String> set = new TreeSet<>();
        BuiltInRegistries.ATTRIBUTE.listElements().forEach(a -> {
            AttributeInstance inst = p.getAttribute(a);
            if (inst != null) {
                for (AttributeModifier m : inst.getModifiers()) {
                    if (m.id().getNamespace().equals("biosplice_chimera")) {
                        set.add(a.getRegisteredName() + "{" + m.id().getPath() + " " + m.amount() + " " + m.operation() + "}");
                    }
                }
            }
        });
        return set.toString();
    }

    private static String effects(ServerPlayer p) {
        TreeSet<String> set = new TreeSet<>();
        p.getActiveEffects().forEach(e -> set.add(e.getEffect().getRegisteredName() + ":" + e.getAmplifier()));
        return set.toString();
    }

    private static void setFull(TestServerContext server, Genome g) {
        server.runOnServer(srv -> {
            ServerPlayer p = srv.getPlayerList().getPlayers().get(0);
            p.removeAllEffects();
            p.setAttached(ChimeraRegistries.CHIMERA_STATE, full(g));
        });
    }

    private static boolean sees(ClientGameTestContext context, TestServerContext server, Genome g, String effect) {
        setFull(server, g);
        for (int i = 0; i < 42; i++) { // hook period is 400 ticks, the effect lasts 30
            context.waitTicks(10);
            if (server.computeOnServer(srv -> effects(srv.getPlayerList().getPlayers().get(0)).contains(effect))) {
                return true;
            }
        }
        return false;
    }

    private static boolean mobGlows(ClientGameTestContext context, TestServerContext server, Genome g) {
        server.runCommand("execute at @p run summon minecraft:pig ~3 ~1 ~3 {NoAI:1b,Tags:[\"glowtest\"]}");
        setFull(server, g);
        context.waitTicks(105); // period 100
        boolean glows = server.computeOnServer(srv -> srv.overworld().getEntitiesOfClass(
                net.minecraft.world.entity.animal.pig.Pig.class,
                srv.getPlayerList().getPlayers().get(0).getBoundingBox().inflate(12),
                pig -> pig.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING)).size() > 0);
        server.runCommand("kill @e[tag=glowtest]");
        return glows;
    }

    private static boolean sneakGlides(ClientGameTestContext context, TestServerContext server, Genome g) {
        setFull(server, g);
        server.runCommand("execute as @p at @s run tp @s ~ ~25 ~");
        boolean[] seen = {false};
        context.getInput().holdKey(o -> o.keyShift);
        for (int i = 0; i < 12 && !seen[0]; i++) {
            context.waitTicks(1);
            seen[0] = server.computeOnServer(srv ->
                    effects(srv.getPlayerList().getPlayers().get(0)).contains("slow_falling"));
        }
        context.getInput().releaseKey(o -> o.keyShift);
        setFull(server, Genome.PARROT); // fall-damage immune landing
        server.runCommand("effect clear @a");
        context.waitTicks(50);
        return seen[0];
    }

    /** Every number that decides how a limb is drawn, plus its visible cubes with child poses applied. */
    private static String limb(VanillaMobPartCache.ResolvedLimb l) {
        StringBuilder sb = new StringBuilder();
        sb.append(l.texture()).append(" hide=").append(l.hidePlayerPart())
                .append(String.format(Locale.ROOT, " s=%.4f,%.4f,%.4f r=%.3f,%.3f,%.3f c=%.4f,%.4f,%.4f t=%.4f,%.4f,%.4f ",
                        l.scaleX(), l.scaleY(), l.scaleZ(), l.rotXDeg(), l.rotYDeg(), l.rotZDeg(),
                        l.centerX(), l.centerY(), l.centerZ(), l.targetX(), l.targetY(), l.targetZ()))
                .append(l.animKind()).append('#').append(l.chainIndex())
                .append(" ears=").append(l.leftEar() != null).append(l.rightEar() != null).append(" cubes=");
        ModelPart part = l.part();
        part.visit(new PoseStack(), (pose, path, idx, cube) -> {
            if (visible(part, path)) {
                Matrix4f m = pose.pose();
                sb.append(String.format(Locale.ROOT, "[%s#%d %.1f,%.1f,%.1f>%.1f,%.1f,%.1f @%.2f,%.2f,%.2f %.2f,%.2f,%.2f]",
                        path, idx, cube.minX, cube.minY, cube.minZ, cube.maxX, cube.maxY, cube.maxZ,
                        m.m30() * 16, m.m31() * 16, m.m32() * 16, m.m00(), m.m11(), m.m22()));
            }
        });
        return sb.toString().replace("-0.00,", "0.00,").replace("-0.00]", "0.00]").replace("-0.00 ", "0.00 ");
    }

    private static boolean visible(ModelPart root, String path) {
        ModelPart current = root;
        for (String seg : path.split("/")) {
            if (!seg.isEmpty()) {
                current = current.getChild(seg);
            }
            if (!current.visible) {
                return false;
            }
        }
        return true;
    }

    private static void compareOrWrite(List<String> actual) {
        String write = System.getProperty("chimera.golden.write");
        try {
            if (write != null) {
                Files.writeString(Path.of(write, "ingame.txt"), String.join("\n", actual) + "\n");
                System.out.println("[GenomeParityTest] recorded " + actual.size() + " lines");
                return;
            }
            try (InputStream in = GenomeParityClientGameTest.class.getResourceAsStream("/golden/ingame.txt")) {
                List<String> expected = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
                for (int i = 0; i < Math.min(expected.size(), actual.size()); i++) {
                    if (!expected.get(i).equals(actual.get(i))) {
                        throw new AssertionError("FAILED: in-game snapshot line " + (i + 1)
                                + "\n  expected " + expected.get(i) + "\n  actual   " + actual.get(i));
                    }
                }
                if (expected.size() != actual.size()) {
                    throw new AssertionError("FAILED: snapshot length " + expected.size() + " vs " + actual.size());
                }
                System.out.println("[GenomeParityTest] PASS: all " + expected.size() + " in-game snapshot lines match");
            }
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }
}
