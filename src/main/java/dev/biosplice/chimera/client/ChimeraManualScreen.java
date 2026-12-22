package dev.biosplice.chimera.client;

import dev.biosplice.chimera.graft.ChimeraEffects;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.registry.BioSpliceRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * In-game visual reference for all 29 BioSplice {@code dna_vial} Chimera genomes across all 7 body slots,
 * styled after BioSplice's {@code LabManualScreen}.
 */
public final class ChimeraManualScreen extends Screen {
    private static final int PANEL_W = 368;
    private static final int PANEL_H = 236;
    private static final int SIDEBAR_W = 92;
    private static final int CARDS_PER_PAGE = 2;

    // BioSplice dark-slate lab color palette
    private static final int COL_BG = 0xF2141B26;
    private static final int COL_SIDEBAR = 0xFF101620;
    private static final int COL_HEADER = 0xFF192332;
    private static final int COL_CARD = 0xFF1C2636;
    private static final int COL_BORDER = 0xFF2F4562;
    private static final int COL_ACCENT = 0xFF38D9C0;
    private static final int COL_TEXT = 0xFFE6F0FA;
    private static final int COL_MUTED = 0xFF8FA3BA;
    private static final int COL_SLOT_LABEL = 0xFF7AD9F5;

    private static Genome.Category activeCategory = Genome.Category.FLIER;
    private static int activePage = 0;

    private final Map<Genome.Category, List<Genome>> byCategory = new EnumMap<>(Genome.Category.class);
    private final Map<Genome, ItemStack> ingredientIcons = new EnumMap<>(Genome.class);
    private final ItemStack dnaVialIcon = new ItemStack(BioSpliceRegistries.DNA_VIAL);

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
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        // Outer frame & header bar
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, COL_BG);
        graphics.outline(left, top, PANEL_W, PANEL_H, COL_BORDER);
        graphics.fill(left + 1, top + 1, left + PANEL_W - 1, top + 20, COL_HEADER);
        graphics.text(this.font, "CHIMERA FIELD MANUAL (7-SLOT)", left + 8, top + 6, COL_ACCENT);

        String totalBadge = this.ingredientIcons.size() + " GENOMES";
        graphics.text(this.font, totalBadge, left + PANEL_W - this.font.width(totalBadge) - 8, top + 6, COL_MUTED);

        // Left category sidebar
        int sideTop = top + 21;
        graphics.fill(left + 1, sideTop, left + SIDEBAR_W, top + PANEL_H - 1, COL_SIDEBAR);
        graphics.fill(left + SIDEBAR_W, sideTop, left + SIDEBAR_W + 1, top + PANEL_H - 1, COL_BORDER);

        Genome.Category[] categories = Genome.Category.values();
        for (int i = 0; i < categories.length; i++) {
            Genome.Category cat = categories[i];
            int bx = left + 5;
            int by = sideTop + 6 + i * 25;
            int bw = SIDEBAR_W - 10;
            int bh = 21;
            boolean sel = (cat == activeCategory);
            boolean hover = inRect(mouseX, mouseY, bx, by, bw, bh);
            int fill = sel ? 0xFF213A4A : (hover ? 0xFF1D293B : COL_CARD);
            int border = sel ? COL_ACCENT : COL_BORDER;
            graphics.fill(bx, by, bx + bw, by + bh, fill);
            graphics.outline(bx, by, bw, bh, border);

            int count = this.byCategory.get(cat).size();
            String label = cat.displayName() + " (" + count + ")";
            graphics.text(this.font, fit(label, bw - 8), bx + 4, by + 6, sel ? COL_TEXT : COL_MUTED);
        }

        // Main content area
        int contentX = left + SIDEBAR_W + 8;
        int contentY = sideTop + 6;
        int contentW = PANEL_W - SIDEBAR_W - 16;

        List<Genome> list = this.byCategory.get(activeCategory);
        int pageCount = Math.max(1, (list.size() + CARDS_PER_PAGE - 1) / CARDS_PER_PAGE);
        if (activePage >= pageCount) {
            activePage = pageCount - 1;
        }
        if (activePage < 0) {
            activePage = 0;
        }

        // Category title + BioSplice extraction hint
        graphics.text(this.font, activeCategory.displayName().toUpperCase(), contentX, contentY, COL_ACCENT);
        String hint = "Input: BioSplice DNA Vial";
        graphics.text(this.font, hint, contentX + contentW - this.font.width(hint), contentY, COL_MUTED);

        // Genome cards (2 per page so all 5 slot rows fit cleanly)
        int startIdx = activePage * CARDS_PER_PAGE;
        int cardY = contentY + 13;
        int cardH = 82;
        int cardGap = 6;

        for (int i = 0; i < CARDS_PER_PAGE; i++) {
            int idx = startIdx + i;
            if (idx >= list.size()) {
                break;
            }
            Genome genome = list.get(idx);
            int cy = cardY + i * (cardH + cardGap);
            drawGenomeCard(graphics, contentX, cy, contentW, cardH, genome);
        }

        // Pagination footer
        int footY = top + PANEL_H - 22;
        String pageLabel = "Page " + (activePage + 1) + " / " + pageCount;
        graphics.centeredText(this.font, pageLabel, contentX + contentW / 2, footY + 4, COL_MUTED);

        boolean hasPrev = activePage > 0;
        boolean hasNext = activePage < pageCount - 1;
        drawMiniBtn(graphics, contentX, footY, 44, 15, "< Prev", mouseX, mouseY, hasPrev);
        drawMiniBtn(graphics, contentX + contentW - 44, footY, 44, 15, "Next >", mouseX, mouseY, hasNext);
    }

    private void drawGenomeCard(GuiGraphicsExtractor graphics, int x, int y, int w, int h, Genome genome) {
        graphics.fill(x, y, x + w, y + h, COL_CARD);
        graphics.outline(x, y, w, h, COL_BORDER);

        // BioSplice DNA Vial icon box (left)
        int iconX = x + 5;
        int iconY = y + 5;
        graphics.fill(iconX - 1, iconY - 1, iconX + 17, iconY + 17, 0xFF0E141D);
        graphics.outline(iconX - 1, iconY - 1, 18, 18, genome.color());
        graphics.item(this.dnaVialIcon, iconX, iconY);

        // Genome name + BioSplice source sample (icon + label)
        int textX = x + 27;
        graphics.text(this.font, genome.displayName(), textX, y + 4, genome.color());

        int ingTextMax = w - 27 - this.font.width(genome.displayName()) - 28;
        String ingStr = fit(genome.ingredientLabel(), Math.max(40, ingTextMax));
        int ingLabelX = x + w - this.font.width(ingStr) - 6;
        graphics.item(this.ingredientIcons.get(genome), ingLabelX - 18, y + 1);
        graphics.text(this.font, ingStr, ingLabelX, y + 4, COL_MUTED);

        // All 7 slots grouped cleanly into 5 rows
        int lineW = w - 32;
        drawSlotLine(graphics, textX, y + 19, lineW, "Head:", ChimeraEffects.describe(BodySlot.HEAD, genome));
        drawSlotLine(graphics, textX, y + 31, lineW, "Torso:", ChimeraEffects.describe(BodySlot.TORSO, genome));
        drawSlotLine(graphics, textX, y + 43, lineW, "Arm:", ChimeraEffects.describe(BodySlot.LEFT_ARM, genome));
        drawSlotLine(graphics, textX, y + 55, lineW, "Leg:", ChimeraEffects.describe(BodySlot.LEFT_LEG, genome));
        drawSlotLine(graphics, textX, y + 67, lineW, "Tail:", ChimeraEffects.describe(BodySlot.TAIL, genome));
    }

    private void drawSlotLine(GuiGraphicsExtractor graphics, int x, int y, int maxW, String prefix, String summary) {
        graphics.text(this.font, prefix, x, y, COL_SLOT_LABEL);
        int px = this.font.width(prefix) + 3;
        graphics.text(this.font, fit(summary, maxW - px), x + px, y, COL_TEXT);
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

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;
        int sideTop = top + 21;

        Genome.Category[] categories = Genome.Category.values();
        for (int i = 0; i < categories.length; i++) {
            int bx = left + 5;
            int by = sideTop + 6 + i * 25;
            int bw = SIDEBAR_W - 10;
            int bh = 21;
            if (inRect(mx, my, bx, by, bw, bh)) {
                activeCategory = categories[i];
                activePage = 0;
                return true;
            }
        }

        int contentX = left + SIDEBAR_W + 8;
        int contentW = PANEL_W - SIDEBAR_W - 16;
        int footY = top + PANEL_H - 22;
        int listSize = this.byCategory.get(activeCategory).size();
        int pageCount = Math.max(1, (listSize + CARDS_PER_PAGE - 1) / CARDS_PER_PAGE);

        if (activePage > 0 && inRect(mx, my, contentX, footY, 44, 15)) {
            activePage--;
            return true;
        }
        if (activePage < pageCount - 1 && inRect(mx, my, contentX + contentW - 44, footY, 44, 15)) {
            activePage++;
            return true;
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
