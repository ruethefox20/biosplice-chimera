package dev.biosplice.chimera.gametest;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.serialization.JsonOps;
import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.client.ChimeraManualScreen;
import dev.biosplice.chimera.client.ChimeraNeedleScreen;
import dev.biosplice.chimera.client.ChimeraOozeMorphScreen;
import dev.biosplice.chimera.client.EffectPreview;
import dev.biosplice.chimera.graft.ChimeraEffects;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.item.FilledGraftNeedleItem;
import dev.biosplice.chimera.menu.ChimeraStationMenu;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;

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

            context.runOnClient(mc -> checkNothingIsCutOff((ChimeraManualScreen) mc.gui.screen()));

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
            server.runOnServer(srv -> srv.getPlayerList().getPlayers().get(0).setAttached(ChimeraRegistries.CHIMERA_STATE,
                    ChimeraState.EMPTY.withGraft(BodySlot.HEAD, new GraftEntry(Genome.ZOMBIE, 0L))
                            .withGraft(BodySlot.LEFT_ARM, new GraftEntry(Genome.HUSK, 0L))));
            for (Genome zombie : List.of(Genome.ZOMBIE, Genome.HUSK, Genome.DROWNED, Genome.ZOMBIE_VILLAGER,
                    Genome.ZOMBIFIED_PIGLIN, Genome.GIANT)) {
                showGenome(context, zombie);
            }
            context.setScreen(() -> null);
            effectPreviews(context, server);

            // Layout with all 10 categories, two of which have no genomes yet
            Map<Genome, Genome.Category> borrowed = Map.of(Genome.GOAT, Genome.Category.HUMANOID, Genome.MULE, Genome.Category.CONSTRUCT);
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

    /** Station and Graft Needle: every effect of every genome wraps into the lines their cards leave for it. */
    private static void effectPreviews(ClientGameTestContext context, TestServerContext server) {
        context.runOnClient(mc -> {
            int longest = 0;
            for (Genome genome : Genome.values()) {
                for (BodySlot slot : BodySlot.values()) {
                    List<String> lines = EffectPreview.lines(mc.font, slot, genome);
                    longest = Math.max(longest, lines.size());
                    if (lines.size() > EffectPreview.MAX_LINES
                            || !String.join(" ", lines).equals(ChimeraEffects.describe(slot, genome))
                            || lines.stream().anyMatch(line -> mc.font.width(line) > EffectPreview.TEXT_W)) {
                        check(false, genome + " " + slot + " preview is shown in full: " + lines);
                    }
                }
            }
            check(true, "Station and Graft Needle show every effect in full (at most " + longest + " lines)");
        });

        Genome loaded = longestEffect(BodySlot.HEAD);
        server.runOnServer(srv -> {
            var player = srv.getPlayerList().getPlayers().get(0);
            player.setAttached(ChimeraRegistries.CHIMERA_STATE, ChimeraState.EMPTY
                    .withGraft(BodySlot.HEAD, new GraftEntry(Genome.ENDER_DRAGON, 0L))
                    .withGraft(BodySlot.LEFT_ARM, new GraftEntry(Genome.HUSK, 0L)));
            player.setItemInHand(InteractionHand.MAIN_HAND, FilledGraftNeedleItem.create(loaded, null));
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ChimeraStationMenu(id, inventory),
                    Component.empty()));
        });
        context.waitTicks(5);
        context.takeScreenshot("ui_station_active_graft");
        server.runOnServer(srv -> srv.getPlayerList().getPlayers().get(0).containerMenu.getSlot(0)
                .set(ChimeraRegistries.createMobDnaVial(loaded.getSerializedName())));
        context.waitTicks(5);
        context.takeScreenshot("ui_station_vial_loaded");
        hover(context, 230, 242, 30, 50);
        context.takeScreenshot("ui_station_slot_tooltip");
        context.runOnClient(mc -> mc.player.closeContainer());
        context.waitTicks(3);
        context.setScreen(() -> new ChimeraNeedleScreen(InteractionHand.MAIN_HAND));
        context.waitTicks(3);
        context.takeScreenshot("ui_graft_needle");
        context.setScreen(() -> null);
    }

    private static Genome longestEffect(BodySlot slot) {
        return Arrays.stream(Genome.values()).filter(Genome::isCraftableGenome)
                .filter(genome -> ChimeraEffects.supports(slot, genome))
                .max(java.util.Comparator.comparingInt(genome -> ChimeraEffects.describe(slot, genome).length())).orElseThrow();
    }

    /** Moves the mouse to a point of a centred panel. */
    private static void hover(ClientGameTestContext context, int panelW, int panelH, int x, int y) {
        double[] at = context.computeOnClient(mc -> {
            double scale = mc.getWindow().getGuiScale();
            return new double[]{((mc.getWindow().getGuiScaledWidth() - panelW) / 2 + x) * scale,
                    ((mc.getWindow().getGuiScaledHeight() - panelH) / 2 + y) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(3);
    }

    /** Opens the manual on the page that has the genome. */
    private static void showGenome(ClientGameTestContext context, Genome genome) {
        List<Genome> all = Arrays.stream(Genome.values()).filter(Genome::isCraftableGenome).toList();
        List<Genome.Category> categories = all.stream().map(Genome::category).distinct().sorted().toList();
        context.setScreen(ChimeraManualScreen::new);
        context.waitTicks(2);
        clickSidebar(context, categories.indexOf(genome.category()), categories.size());
        for (int page = 0; page < all.size() && !isVisible(context, genome); page++) {
            context.getInput().pressKey(InputConstants.KEY_PAGEDOWN);
            context.waitTicks(1);
        }
        check(isVisible(context, genome), genome + " is reachable by paging");
        context.waitTicks(3);
        context.takeScreenshot("ui_field_manual_" + genome.getSerializedName());
    }

    private static boolean isVisible(ClientGameTestContext context, Genome genome) {
        return context.computeOnClient(mc -> ((ChimeraManualScreen) mc.gui.screen()).visibleGenomes().contains(genome));
    }

    /** Every effect of every genome is shown in full, on a page it fits on. */
    private static void checkNothingIsCutOff(ChimeraManualScreen manual) {
        var font = net.minecraft.client.Minecraft.getInstance().font;
        List<Genome> shown = new java.util.ArrayList<>();
        int wrapped = 0;
        for (var pages : manual.pages().values()) {
            for (var page : pages) {
                int height = -ChimeraManualScreen.CARD_GAP;
                for (var card : page) {
                    shown.add(card.genome());
                    height += card.height() + ChimeraManualScreen.CARD_GAP;
                    if (card.rows().stream().mapToInt(row -> row.slots().size()).sum()
                            != Arrays.stream(BodySlot.values()).filter(slot -> ChimeraEffects.supports(slot, card.genome())).count()) {
                        check(false, card.genome() + " has a row for each of its body parts: " + card.rows());
                    }
                    for (var row : card.rows()) {
                        String where = card.genome() + " " + row.label();
                        String full = ChimeraManualScreen.rowText(row.slots().getFirst(), card.genome());
                        if (!String.join(" ", row.lines()).equals(full)) {
                            check(false, where + " shows its whole text: " + row.lines());
                        }
                        if (row.lines().stream().anyMatch(line -> font.width(line) > manual.rowTextWidth())) {
                            check(false, where + " fits the card: " + row.lines());
                        }
                        wrapped += row.lines().size() > 1 ? 1 : 0;
                    }
                }
                if (height > ChimeraManualScreen.CARDS_AREA_H) {
                    check(false, "page fits the panel: " + page);
                }
            }
        }
        List<Genome> all = Arrays.stream(Genome.values()).filter(Genome::isCraftableGenome).toList();
        check(shown.size() == all.size() && shown.containsAll(all), "manual lists all " + all.size() + " genomes once");
        check(true, "manual shows every effect in full (" + wrapped + " rows wrap)");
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
