package dev.biosplice.chimera.gametest;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.JsonOps;
import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.client.ChimeraManualScreen;
import dev.biosplice.chimera.client.ChimeraOozeMorphScreen;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Chimera UI screens (Ooze morph selection, Field Manual) with a representative player state, plus the
 * "ever spliced" discovery tracking the Field Manual relies on (Dragon tracking, legacy-save backfill).
 */
public final class ChimeraUiScreenshotClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            var server = world.getServer();

            // Legacy save (no "spliced_history"): loads with discovery backfilled from grafts + absorbed history
            ChimeraState legacy = server.computeOnServer(srv -> {
                ChimeraState original = new ChimeraState(Map.of(BodySlot.TORSO, new GraftEntry(Genome.ENDER_DRAGON, 0L)),
                        0, 0, List.of(Genome.BAT), Optional.empty());
                JsonObject json = ChimeraState.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow().getAsJsonObject();
                json.remove("spliced_history");
                return ChimeraState.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            });
            check(legacy.hasEverSpliced(Genome.ENDER_DRAGON) && legacy.hasEverSpliced(Genome.BAT),
                    "legacy save backfills spliced history from current grafts + absorbed history " + legacy.splicedHistory());

            // Ender Dragon (not in absorbed history) stays discovered after its graft is removed, and syncs to the client
            server.runOnServer(srv -> {
                var p = srv.getPlayerList().getPlayers().get(0);
                ChimeraState s = ChimeraState.EMPTY.withGraft(BodySlot.TORSO, new GraftEntry(Genome.ENDER_DRAGON, 0L))
                        .withoutSlot(BodySlot.TORSO);
                p.setAttached(ChimeraRegistries.CHIMERA_STATE, s);
            });
            context.waitTicks(5);
            check(context.computeOnClient(mc -> ChimeraRegistries.getState(mc.player).hasEverSpliced(Genome.ENDER_DRAGON)),
                    "Dragon stays 'ever spliced' after removal, synced to the client");

            // Representative state: Wolf + Fox active, Bat/Axolotl/Spider spliced before, Dragon spliced before
            ChimeraState infected = new ChimeraState(
                    Map.of(BodySlot.HEAD, new GraftEntry(Genome.WOLF, 0L), BodySlot.TAIL, new GraftEntry(Genome.FOX, 0L)),
                    42, 0, List.of(Genome.WOLF, Genome.FOX, Genome.BAT, Genome.AXOLOTL, Genome.SPIDER),
                    Optional.empty(), List.of(Genome.ENDER_DRAGON));
            server.runOnServer(srv -> srv.getPlayerList().getPlayers().get(0)
                    .setAttached(ChimeraRegistries.CHIMERA_STATE, infected));
            context.waitTicks(10);

            context.setScreen(ChimeraOozeMorphScreen::new);
            context.waitTicks(3);
            context.takeScreenshot("ui_ooze_morph_screen");

            context.setScreen(ChimeraManualScreen::new);
            context.waitTicks(3);
            context.takeScreenshot("ui_field_manual_flier_p1"); // Bat spliced before, Parrot not yet spliced
            context.getInput().pressKey(InputConstants.KEY_PAGEDOWN);
            context.waitTicks(3);
            context.takeScreenshot("ui_field_manual_flier_p2_after_pagedown");

            // Click the "Agile Land" sidebar button (index 2): Wolf/Fox are ACTIVE there
            double[] click = context.computeOnClient(mc -> {
                double scale = mc.getWindow().getGuiScale();
                int w = mc.getWindow().getGuiScaledWidth();
                int h = mc.getWindow().getGuiScaledHeight();
                int left = (w - 368) / 2;
                int top = (h - 236) / 2;
                double gx = left + 5 + 40;
                double gy = top + 21 + 6 + 2 * 25 + 10;
                return new double[]{gx * scale, gy * scale};
            });
            context.getInput().setCursorPos(click[0], click[1]);
            context.waitTicks(1);
            context.getInput().pressMouse(0);
            context.waitTicks(3);
            context.takeScreenshot("ui_field_manual_agile_land");

            // Hover Wolf's clipped "Arm (each)" row (2nd card, 3rd row): full text appears as a tooltip
            double[] hover = context.computeOnClient(mc -> {
                double scale = mc.getWindow().getGuiScale();
                int left = (mc.getWindow().getGuiScaledWidth() - 368) / 2;
                int top = (mc.getWindow().getGuiScaledHeight() - 236) / 2;
                double cardY = top + 21 + 6 + 13 + (84 + 3);
                return new double[]{(left + 92 + 8 + 150) * scale, (cardY + 23 + 2 * 12 + 6) * scale};
            });
            context.getInput().setCursorPos(hover[0], hover[1]);
            context.waitTicks(3);
            context.takeScreenshot("ui_field_manual_tooltip_clipped_row");

            // New genomes come last in their category
            server.runOnServer(srv -> srv.getPlayerList().getPlayers().get(0).setAttached(ChimeraRegistries.CHIMERA_STATE,
                    ChimeraState.EMPTY.withGraft(BodySlot.HEAD, new GraftEntry(Genome.GOAT, 0L))
                            .withGraft(BodySlot.LEFT_ARM, new GraftEntry(Genome.CAVE_SPIDER, 0L))
                            .withGraft(BodySlot.TORSO, new GraftEntry(Genome.GLOW_SQUID, 0L))));
            showGenome(context, Genome.GLOW_SQUID);
            showGenome(context, Genome.TRADER_LLAMA);
            showGenome(context, Genome.GOAT);
            showGenome(context, Genome.CAVE_SPIDER);
            showGenome(context, Genome.MOOSHROOM);
            context.setScreen(() -> null);

            // Layout with all 10 categories, three of which have no genomes yet
            Map<Genome, Genome.Category> borrowed = Map.of(Genome.SHEEP, Genome.Category.UNDEAD,
                    Genome.GOAT, Genome.Category.HUMANOID, Genome.MULE, Genome.Category.CONSTRUCT);
            Map<Genome, Genome.Category> own = new EnumMap<>(Genome.class);
            borrowed.keySet().forEach(g -> own.put(g, g.category()));
            try {
                borrowed.forEach(ChimeraUiScreenshotClientGameTest::setCategory);
                context.setScreen(ChimeraManualScreen::new);
                context.waitTicks(2);
                clickSidebar(context, 9, 10);
                context.waitTicks(3);
                context.takeScreenshot("ui_field_manual_ten_categories");
                context.setScreen(() -> null);
            } finally {
                own.forEach(ChimeraUiScreenshotClientGameTest::setCategory);
            }
        }
    }

    /** Opens the manual on the page that has the genome. */
    private static void showGenome(ClientGameTestContext context, Genome genome) {
        List<Genome> all = Arrays.stream(Genome.values()).filter(Genome::isCraftableGenome).toList();
        List<Genome.Category> categories = all.stream().map(Genome::category).distinct().sorted().toList();
        int position = all.stream().filter(g -> g.category() == genome.category()).toList().indexOf(genome);
        context.setScreen(ChimeraManualScreen::new);
        context.waitTicks(2);
        clickSidebar(context, categories.indexOf(genome.category()), categories.size());
        for (int page = 0; page < position / 2; page++) {
            context.getInput().pressKey(InputConstants.KEY_PAGEDOWN);
            context.waitTicks(1);
        }
        context.waitTicks(3);
        context.takeScreenshot("ui_field_manual_" + genome.getSerializedName());
    }

    private static void clickSidebar(ClientGameTestContext context, int index, int categories) {
        double[] at = context.computeOnClient(mc -> {
            double scale = mc.getWindow().getGuiScale();
            int left = (mc.getWindow().getGuiScaledWidth() - 368) / 2;
            int top = (mc.getWindow().getGuiScaledHeight() - 236) / 2;
            return new double[]{(left + 45) * scale, (top + 27 + index * Math.min(25, 204 / categories) + 8) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(1);
        context.getInput().pressMouse(0);
        context.waitTicks(1);
    }

    private static void setCategory(Genome genome, Genome.Category category) {
        try {
            Field field = Genome.class.getDeclaredField("category");
            field.setAccessible(true);
            field.set(genome, category);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError("FAILED: " + what);
        }
        System.out.println("[UiTest] PASS: " + what);
    }
}
