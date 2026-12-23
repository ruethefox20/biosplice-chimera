package dev.biosplice.chimera.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.ChimeraEffects;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import dev.biosplice.registry.BioSpliceRegistries;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * In-game visual reference for all craftable Chimera genomes across all 7 body slots, styled after BioSplice's
 * {@code LabManualScreen}.
 *
 * <p>Readability aids: per-genome discovery status from the player's synced {@link ChimeraState#splicedHistory()}
 * (ACTIVE in which slots / spliced before / dimmed "not yet spliced"), spliced counts per category and overall,
 * an aligned slot-label column with striped rows and the player's active slots highlighted, hover tooltips for any
 * clipped text, and mouse-wheel / arrow / Page Up-Down paging.
 */
public final class ChimeraManualScreen extends Screen {
    private static final int PANEL_W = 368;
    private static final int PANEL_H = 236;
    private static final int SIDEBAR_W = 92;
    private static final int CARDS_PER_PAGE = 2;
    private static final int CARD_H = 84;
    private static final int CARD_GAP = 3;
    private static final int ROW_PITCH = 12;
    private static final int ROWS_TOP = 23;
    /** Height shared by the sidebar buttons: 25px each up to 8 categories, tighter beyond that. */
    private static final int SIDEBAR_ROWS_H = 200;

    // BioSplice dark-slate lab color palette
    private static final int COL_BG = 0xF2141B26;
    private static final int COL_SIDEBAR = 0xFF101620;
    private static final int COL_HEADER = 0xFF192332;
    private static final int COL_CARD = 0xFF1C2636;
    private static final int COL_ROW_STRIPE = 0xFF212C3E;
    private static final int COL_ROW_ACTIVE = 0xFF1E3B45;
    private static final int COL_BORDER = 0xFF2F4562;
    private static final int COL_ACCENT = 0xFF38D9C0;
    private static final int COL_TEXT = 0xFFE6F0FA;
    private static final int COL_MUTED = 0xFF8FA3BA;
    private static final int COL_SLOT_LABEL = 0xFF7AD9F5;
    private static final int COL_SPLICED = 0xFF7FD67F;
    /** Translucent veil over never-spliced genome cards: dimmed, but every line stays readable. */
    private static final int COL_UNDISCOVERED_VEIL = 0x70141B26;

    /** The five rows a genome card shows; Arm/Leg apply per limb. */
    private enum Row {
        HEAD("Head", BodySlot.HEAD),
        TORSO("Torso", BodySlot.TORSO),
        ARM("Arm (each)", BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM),
        LEG("Leg (each)", BodySlot.LEFT_LEG, BodySlot.RIGHT_LEG),
        TAIL("Tail", BodySlot.TAIL);

        final String label;
        final BodySlot[] slots;

        Row(String label, BodySlot... slots) {
            this.label = label;
            this.slots = slots;
        }
    }

    private static Genome.Category activeCategory = Genome.Category.FLIER;
    private static int activePage = 0;

    private final Map<Genome.Category, List<Genome>> byCategory = new EnumMap<>(Genome.Category.class);
    private final Map<Genome, ItemStack> ingredientIcons = new EnumMap<>(Genome.class);
    /** Categories that have genomes, in enum order. */
    private final List<Genome.Category> categories;
    private final int sidebarPitch;
    private final ItemStack dnaVialIcon = new ItemStack(BioSpliceRegistries.DNA_VIAL);

    /** Set while rendering; shown via setTooltipForNextFrame after everything is drawn. */
    private Component pendingTooltip;

    public ChimeraManualScreen() {
        super(Component.literal("Chimera Field Manual"));
        for (Genome.Category cat : Genome.Category.values()) {
            this.byCategory.put(cat, new ArrayList<>());
        }
        for (Genome genome : Genome.values()) {
            if (!genome.isCraftableGenome()) {
                continue;
            }
            this.byCategory.get(genome.category()).add(genome);
            Item ingItem = BuiltInRegistries.ITEM.getValue(genome.ingredientId());
            this.ingredientIcons.put(genome, new ItemStack(ingItem));
        }
        this.byCategory.values().removeIf(List::isEmpty);
        this.categories = List.copyOf(this.byCategory.keySet());
        this.sidebarPitch = Math.min(25, SIDEBAR_ROWS_H / this.categories.size());
    }

    private boolean inSidebarButton(double mx, double my, int index) {
        return inRect(mx, my, sidebarButtonX(), sidebarButtonY(index), SIDEBAR_W - 10, sidebarButtonH());
    }

    private int sidebarButtonX() {
        return (this.width - PANEL_W) / 2 + 5;
    }

    private int sidebarButtonY(int index) {
        return (this.height - PANEL_H) / 2 + 27 + index * this.sidebarPitch;
    }

    private int sidebarButtonH() {
        return Math.min(21, this.sidebarPitch - 2);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static ChimeraState playerState() {
        Player player = Minecraft.getInstance().player;
        return ChimeraRegistries.getState(player);
    }

    /** Sidebar name; the two long ones have a short form so they never clip. */
    private static String categoryLabel(Genome.Category cat) {
        return switch (cat) {
            case DEFAULT_MISC, AGILE_LAND -> Component.translatable(cat.translationKey() + ".short").getString();
            default -> cat.displayName();
        };
    }

    private int splicedCount(List<Genome> genomes, ChimeraState state) {
        int n = 0;
        for (Genome g : genomes) {
            if (state.hasEverSpliced(g)) {
                n++;
            }
        }
        return n;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.pendingTooltip = null;
        ChimeraState state = playerState();
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        // Outer frame & header bar
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, COL_BG);
        graphics.outline(left, top, PANEL_W, PANEL_H, COL_BORDER);
        graphics.fill(left + 1, top + 1, left + PANEL_W - 1, top + 20, COL_HEADER);
        graphics.text(this.font, "CHIMERA FIELD MANUAL (7-SLOT)", left + 8, top + 6, COL_ACCENT);

        int splicedTotal = 0;
        for (List<Genome> list : this.byCategory.values()) {
            splicedTotal += splicedCount(list, state);
        }
        String totalBadge = "SPLICED " + splicedTotal + "/" + this.ingredientIcons.size();
        graphics.text(this.font, totalBadge, left + PANEL_W - this.font.width(totalBadge) - 8, top + 6,
                splicedTotal > 0 ? COL_SPLICED : COL_MUTED);

        // Left category sidebar: name (left) + spliced/total (right)
        int sideTop = top + 21;
        graphics.fill(left + 1, sideTop, left + SIDEBAR_W, top + PANEL_H - 1, COL_SIDEBAR);
        graphics.fill(left + SIDEBAR_W, sideTop, left + SIDEBAR_W + 1, top + PANEL_H - 1, COL_BORDER);

        for (int i = 0; i < this.categories.size(); i++) {
            Genome.Category cat = this.categories.get(i);
            int bx = sidebarButtonX();
            int by = sidebarButtonY(i);
            int bw = SIDEBAR_W - 10;
            int bh = sidebarButtonH();
            int textY = by + (bh - 9) / 2;
            boolean sel = (cat == activeCategory);
            boolean hover = inSidebarButton(mouseX, mouseY, i);
            int fill = sel ? 0xFF213A4A : (hover ? 0xFF1D293B : COL_CARD);
            int border = sel ? COL_ACCENT : COL_BORDER;
            graphics.fill(bx, by, bx + bw, by + bh, fill);
            graphics.outline(bx, by, bw, bh, border);

            List<Genome> list = this.byCategory.get(cat);
            String count = splicedCount(list, state) + "/" + list.size();
            int countW = this.font.width(count);
            graphics.text(this.font, count, bx + bw - countW - 4, textY, sel ? COL_ACCENT : COL_MUTED);
            String name = categoryLabel(cat);
            String shown = fit(name, bw - countW - 12);
            graphics.text(this.font, shown, bx + 4, textY, sel ? COL_TEXT : COL_MUTED);
            if (hover && !shown.equals(name)) {
                this.pendingTooltip = Component.literal(cat.displayName());
            }
        }

        // Main content area
        int contentX = left + SIDEBAR_W + 8;
        int contentY = sideTop + 6;
        int contentW = PANEL_W - SIDEBAR_W - 16;

        List<Genome> list = this.byCategory.get(activeCategory);
        int pageCount = pageCount(list.size());
        activePage = Math.max(0, Math.min(activePage, pageCount - 1));

        // Category title + BioSplice extraction hint
        graphics.text(this.font, activeCategory.displayName().toUpperCase(), contentX, contentY, COL_ACCENT);
        String hint = "Input: BioSplice DNA Vial";
        graphics.text(this.font, hint, contentX + contentW - this.font.width(hint), contentY, COL_MUTED);

        int startIdx = activePage * CARDS_PER_PAGE;
        int cardY = contentY + 13;
        for (int i = 0; i < CARDS_PER_PAGE; i++) {
            int idx = startIdx + i;
            if (idx >= list.size()) {
                break;
            }
            int cy = cardY + i * (CARD_H + CARD_GAP);
            drawGenomeCard(graphics, contentX, cy, contentW, CARD_H, list.get(idx), state, mouseX, mouseY);
        }

        // Pagination footer
        int footY = top + PANEL_H - 22;
        String pageLabel = "Page " + (activePage + 1) + " / " + pageCount;
        graphics.centeredText(this.font, pageLabel, contentX + contentW / 2, footY + 4, COL_MUTED);
        drawMiniBtn(graphics, contentX, footY, 44, 15, "< Prev", mouseX, mouseY, activePage > 0);
        drawMiniBtn(graphics, contentX + contentW - 44, footY, 44, 15, "Next >", mouseX, mouseY, activePage < pageCount - 1);

        if (this.pendingTooltip != null) {
            graphics.setTooltipForNextFrame(this.pendingTooltip, mouseX, mouseY);
        }
    }

    private void drawGenomeCard(
            GuiGraphicsExtractor graphics, int x, int y, int w, int h, Genome genome,
            ChimeraState state, int mouseX, int mouseY
    ) {
        List<BodySlot> activeSlots = new ArrayList<>();
        for (BodySlot slot : BodySlot.values()) {
            GraftEntry entry = state.get(slot);
            if (entry != null && entry.genome() == genome) {
                activeSlots.add(slot);
            }
        }
        boolean spliced = state.hasEverSpliced(genome);

        graphics.fill(x, y, x + w, y + h, COL_CARD);
        graphics.outline(x, y, w, h, activeSlots.isEmpty() ? COL_BORDER : COL_ACCENT);

        // DNA Vial icon box (left)
        int iconX = x + 5;
        int iconY = y + 4;
        graphics.fill(iconX - 1, iconY - 1, iconX + 17, iconY + 17, 0xFF0E141D);
        graphics.outline(iconX - 1, iconY - 1, 18, 18, genome.color());
        graphics.item(this.dnaVialIcon, iconX, iconY);

        // Name + BioSplice source sample (icon + label, right-aligned)
        int textX = x + 27;
        graphics.text(this.font, genome.displayName(), textX, y + 3, genome.color());
        int ingTextMax = w - 27 - this.font.width(genome.displayName()) - 28;
        String ingFull = genome.ingredientLabel();
        String ingStr = fit(ingFull, Math.max(40, ingTextMax));
        int ingLabelX = x + w - this.font.width(ingStr) - 6;
        graphics.item(this.ingredientIcons.get(genome), ingLabelX - 18, y);
        graphics.text(this.font, ingStr, ingLabelX, y + 3, COL_MUTED);
        if (!ingStr.equals(ingFull) && inRect(mouseX, mouseY, ingLabelX, y + 1, this.font.width(ingStr), 10)) {
            this.pendingTooltip = Component.literal(ingFull);
        }

        // Slot rows: fixed label column so every effect starts at the same x; stripes; active slots highlighted
        int labelColW = 0;
        for (Row row : Row.values()) {
            labelColW = Math.max(labelColW, this.font.width(row.label));
        }
        labelColW += 6;
        int rowX = x + 3;
        int rowW = w - 6;
        int valueX = x + 6 + labelColW;
        int valueMaxW = w - 10 - labelColW;
        Row[] rows = Row.values();
        for (int r = 0; r < rows.length; r++) {
            Row row = rows[r];
            int ry = y + ROWS_TOP + r * ROW_PITCH;
            boolean rowActive = false;
            for (BodySlot slot : row.slots) {
                rowActive |= activeSlots.contains(slot);
            }
            if (rowActive) {
                graphics.fill(rowX, ry, rowX + rowW, ry + ROW_PITCH, COL_ROW_ACTIVE);
                graphics.fill(rowX, ry, rowX + 2, ry + ROW_PITCH, COL_ACCENT);
            } else if (r % 2 == 1) {
                graphics.fill(rowX, ry, rowX + rowW, ry + ROW_PITCH, COL_ROW_STRIPE);
            }
            graphics.text(this.font, row.label, x + 6, ry + 2, rowActive ? COL_ACCENT : COL_SLOT_LABEL);
            String full = ChimeraEffects.describe(row.slots[0], genome);
            String shown = fit(full, valueMaxW);
            graphics.text(this.font, shown, valueX, ry + 2, COL_TEXT);
            if (!shown.equals(full) && inRect(mouseX, mouseY, rowX, ry, rowW, ROW_PITCH)) {
                this.pendingTooltip = Component.literal(row.label + ": " + full);
            }
        }

        // Discovery status (drawn after the veil so it stays crisp)
        if (!spliced) {
            graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, COL_UNDISCOVERED_VEIL);
        }
        String status;
        int statusColor;
        if (!activeSlots.isEmpty()) {
            StringBuilder sb = new StringBuilder("ACTIVE \u00B7 ");
            for (int i = 0; i < activeSlots.size(); i++) {
                sb.append(i > 0 ? ", " : "").append(activeSlots.get(i).buttonLabel());
            }
            status = sb.toString();
            statusColor = COL_ACCENT;
        } else if (spliced) {
            status = "Spliced before";
            statusColor = COL_SPLICED;
        } else {
            status = "Not yet spliced";
            statusColor = COL_MUTED;
        }
        String statusShown = fit(status, w - 27 - 6);
        graphics.text(this.font, statusShown, textX, y + 13, statusColor);
        if (!statusShown.equals(status) && inRect(mouseX, mouseY, textX, y + 12, this.font.width(statusShown), 10)) {
            this.pendingTooltip = Component.literal(status);
        }
    }

    private void drawMiniBtn(
            GuiGraphicsExtractor graphics,
            int bx, int by, int bw, int bh,
            String label,
            int mouseX, int mouseY,
            boolean enabled
    ) {
        boolean hover = enabled && inRect(mouseX, mouseY, bx, by, bw, bh);
        int fill = !enabled ? 0xFF151C26 : (hover ? COL_ACCENT : 0xFF1E2D40);
        int border = enabled ? COL_ACCENT : COL_BORDER;
        int txtCol = !enabled ? 0xFF556578 : (hover ? 0xFF0E141D : COL_TEXT);
        graphics.fill(bx, by, bx + bw, by + bh, fill);
        graphics.outline(bx, by, bw, bh, border);
        graphics.centeredText(this.font, label, bx + bw / 2, by + 4, txtCol);
    }

    private static int pageCount(int size) {
        return Math.max(1, (size + CARDS_PER_PAGE - 1) / CARDS_PER_PAGE);
    }

    /** Moves the page by {@code delta}, clamped; returns whether it changed. */
    private static boolean turnPage(int delta, int listSize) {
        int next = Math.max(0, Math.min(activePage + delta, pageCount(listSize) - 1));
        if (next == activePage) {
            return false;
        }
        activePage = next;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && turnPage(scrollY < 0 ? 1 : -1, this.byCategory.get(activeCategory).size())) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int size = this.byCategory.get(activeCategory).size();
        int key = event.key();
        if (key == InputConstants.KEY_RIGHT || key == InputConstants.KEY_PAGEDOWN) {
            turnPage(1, size);
            return true;
        }
        if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_PAGEUP) {
            turnPage(-1, size);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        for (int i = 0; i < this.categories.size(); i++) {
            if (inSidebarButton(mx, my, i)) {
                activeCategory = this.categories.get(i);
                activePage = 0;
                return true;
            }
        }

        int contentX = left + SIDEBAR_W + 8;
        int contentW = PANEL_W - SIDEBAR_W - 16;
        int footY = top + PANEL_H - 22;
        int listSize = this.byCategory.get(activeCategory).size();

        if (activePage > 0 && inRect(mx, my, contentX, footY, 44, 15)) {
            return turnPage(-1, listSize);
        }
        if (activePage < pageCount(listSize) - 1 && inRect(mx, my, contentX + contentW - 44, footY, 44, 15)) {
            return turnPage(1, listSize);
        }

        return super.mouseClicked(event, doubleClick);
    }

    private String fit(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int limit = Math.max(0, maxWidth - this.font.width(ellipsis));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (this.font.width(sb.toString() + ch) > limit) {
                break;
            }
            sb.append(ch);
        }
        return sb + ellipsis;
    }

    private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < (x + w) && my >= y && my < (y + h);
    }
}
