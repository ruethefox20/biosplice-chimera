package dev.biosplice.chimera.client;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.ChimeraEffectHandler;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.network.ChimeraOozeMorphPayload;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.OozeVariant;
import dev.tocraft.walkers.api.PlayerShape;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Lightweight client-side selection menu opened by keybind {@code J} when infected with Dark Ooze.
 * Lists every genome in the player's synced {@code absorbedHistory} plus a pinned Human (Unmorph) option,
 * styled to match {@link ChimeraManualScreen} and {@link ChimeraStationScreen}.
 */
public final class ChimeraOozeMorphScreen extends Screen {
    private static final int PANEL_W = 264;
    private static final int PANEL_H = 216;
    private static final int CARDS_PER_PAGE = 8; // 2 columns x 4 rows

    private static final int COL_BG = 0xF2141B26;
    private static final int COL_HEADER = 0xFF192332;
    private static final int COL_CARD = 0xFF1C2636;
    private static final int COL_BORDER = 0xFF2F4562;
    private static final int COL_ACCENT = 0xFF38D9C0;
    private static final int COL_OOZE = 0xFFA855F7;
    private static final int COL_OOZE_HOVER = 0xFF3B1557;
    private static final int COL_TEXT = 0xFFE6F0FA;
    private static final int COL_MUTED = 0xFF8FA3BA;

    private int activePage = 0;
    private final Map<Genome, ItemStack> iconCache = new EnumMap<>(Genome.class);

    public ChimeraOozeMorphScreen() {
        super(Component.literal("Dark Ooze — Absorbed Forms"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private ItemStack iconFor(Genome genome) {
        return this.iconCache.computeIfAbsent(genome, g -> {
            Item item = BuiltInRegistries.ITEM.getValue(g.ingredientId());
            return new ItemStack(item);
        });
    }

    private static Genome currentMorphedGenome(Player player) {
        if (player == null) {
            return null;
        }
        LivingEntity shape = PlayerShape.getCurrentShape(player);
        if (shape == null) {
            return null;
        }
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(shape.getType());
        return id != null ? Genome.byName(id.getPath()) : null;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;

        Player player = Minecraft.getInstance().player;
        ChimeraState state = ChimeraRegistries.getState(player);
        OozeVariant variant = state.dominantOozeVariant();
        int oozeAccent = variant.uiAccent();
        List<Genome> history = state.absorbedHistory();
        boolean isMorphed = player != null && PlayerShape.getCurrentShape(player) != null;
        Genome activeMorph = currentMorphedGenome(player);

        // Outer frame & header bar
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, COL_BG);
        graphics.outline(left, top, PANEL_W, PANEL_H, oozeAccent);
        graphics.fill(left + 1, top + 1, left + PANEL_W - 1, top + 20, COL_HEADER);
        graphics.text(this.font, variant.displayName().toUpperCase() + " — ABSORBED FORMS", left + 8, top + 6, oozeAccent);

        String corrBadge = "CORR " + state.dominantCorruption() + "%";
        graphics.text(this.font, corrBadge, left + PANEL_W - this.font.width(corrBadge) - 8, top + 6, COL_MUTED);

        // Pinned top bar: Human (Unmorph)
        int contentX = left + 8;
        int contentW = PANEL_W - 16;
        int humanY = top + 25;
        int humanH = 20;
        boolean hoverHuman = isMorphed && inRect(mouseX, mouseY, contentX, humanY, contentW, humanH);
        int hFill = !isMorphed ? 0xFF151C26 : (hoverHuman ? 0xFF1F424A : COL_CARD);
        int hBorder = isMorphed ? COL_ACCENT : COL_BORDER;
        graphics.fill(contentX, humanY, contentX + contentW, humanY + humanH, hFill);
        // outline() takes (x, y, width, height), like the genome cards below; this previously passed the right/bottom
        // edge coordinates as width/height, so the border ran past the panel's right edge and off the bottom.
        graphics.outline(contentX, humanY, contentW, humanH, hBorder);

        String humanText = isMorphed ? "Human — Return to Human Form (Free)" : "Human (Currently Human)";
        graphics.centeredText(this.font, humanText, contentX + contentW / 2, humanY + 6, isMorphed ? COL_TEXT : COL_MUTED);

        // Paginated 2-column grid of absorbed genomes
        int pageCount = Math.max(1, (history.size() + CARDS_PER_PAGE - 1) / CARDS_PER_PAGE);
        if (this.activePage >= pageCount) {
            this.activePage = pageCount - 1;
        }
        if (this.activePage < 0) {
            this.activePage = 0;
        }

        int gridTop = humanY + humanH + 6;
        int gap = 5;
        int cardW = (contentW - gap) / 2;
        int cardH = 28;
        int startIdx = this.activePage * CARDS_PER_PAGE;

        for (int i = 0; i < CARDS_PER_PAGE; i++) {
            int idx = startIdx + i;
            if (idx >= history.size()) {
                break;
            }
            Genome genome = history.get(idx);
            int col = i % 2;
            int row = i / 2;
            int cx = contentX + col * (cardW + gap);
            int cy = gridTop + row * (cardH + gap);

            boolean isCurrent = (genome == activeMorph);
            boolean hover = inRect(mouseX, mouseY, cx, cy, cardW, cardH);
            int fill = hover ? COL_OOZE_HOVER : (isCurrent ? 0xFF251A38 : COL_CARD);
            int border = isCurrent ? COL_OOZE : (hover ? COL_ACCENT : COL_BORDER);

            graphics.fill(cx, cy, cx + cardW, cy + cardH, fill);
            graphics.outline(cx, cy, cardW, cardH, border);

            // Sample icon
            graphics.item(iconFor(genome), cx + 4, cy + 6);

            // Name & category
            int tx = cx + 24;
            int maxW = cardW - 28;
            graphics.text(this.font, fit(genome.displayName(), maxW), tx, cy + 5, genome.color());
            String sub = isCurrent ? "Active Form" : genome.category().displayName();
            graphics.text(this.font, fit(sub, maxW), tx, cy + 16, isCurrent ? COL_OOZE : COL_MUTED);
        }

        // Pagination + cost footer
        int footY = top + PANEL_H - 32;
        String costHint = "+5% Corruption per morph | Unmorph is free";
        graphics.centeredText(this.font, costHint, left + PANEL_W / 2, footY, COL_MUTED);

        int btnY = top + PANEL_H - 20;
        String pageStr = "Page " + (this.activePage + 1) + " / " + pageCount;
        graphics.centeredText(this.font, pageStr, left + PANEL_W / 2, btnY + 4, COL_MUTED);
        drawMiniBtn(graphics, contentX, btnY, 44, 14, "< Prev", mouseX, mouseY, this.activePage > 0);
        drawMiniBtn(graphics, contentX + contentW - 44, btnY, 44, 14, "Next >", mouseX, mouseY, this.activePage < pageCount - 1);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int left = (this.width - PANEL_W) / 2;
        int top = (this.height - PANEL_H) / 2;
        int contentX = left + 8;
        int contentW = PANEL_W - 16;

        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return super.mouseClicked(event, doubleClick);
        }
        ChimeraState state = ChimeraRegistries.getState(player);
        List<Genome> history = state.absorbedHistory();
        boolean isMorphed = PlayerShape.getCurrentShape(player) != null;

        // Pinned Human (Unmorph) click
        int humanY = top + 25;
        int humanH = 20;
        if (isMorphed && inRect(mx, my, contentX, humanY, contentW, humanH)) {
            ClientPlayNetworking.send(new ChimeraOozeMorphPayload(Optional.empty()));
            this.onClose();
            return true;
        }

        // Genome card clicks
        int gridTop = humanY + humanH + 6;
        int gap = 5;
        int cardW = (contentW - gap) / 2;
        int cardH = 28;
        int startIdx = this.activePage * CARDS_PER_PAGE;

        for (int i = 0; i < CARDS_PER_PAGE; i++) {
            int idx = startIdx + i;
            if (idx >= history.size()) {
                break;
            }
            int col = i % 2;
            int row = i / 2;
            int cx = contentX + col * (cardW + gap);
            int cy = gridTop + row * (cardH + gap);
            if (inRect(mx, my, cx, cy, cardW, cardH)) {
                Genome chosen = history.get(idx);
                if (!isMorphed) {
                    ClientOozeTransition.start(player.getId(), false,
                            ChimeraEffectHandler.OOZE_TRANSITION_MORPH_TICKS, chosen, state.dominantOozeVariant());
                }
                ClientPlayNetworking.send(new ChimeraOozeMorphPayload(Optional.of(chosen)));
                this.onClose();
                return true;
            }
        }

        // Pagination clicks
        int btnY = top + PANEL_H - 20;
        int pageCount = Math.max(1, (history.size() + CARDS_PER_PAGE - 1) / CARDS_PER_PAGE);
        if (this.activePage > 0 && inRect(mx, my, contentX, btnY, 44, 14)) {
            this.activePage--;
            return true;
        }
        if (this.activePage < pageCount - 1 && inRect(mx, my, contentX + contentW - 44, btnY, 44, 14)) {
            this.activePage++;
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    private void drawMiniBtn(
            GuiGraphicsExtractor graphics,
            int bx, int by, int bw, int bh,
            String label,
            int mouseX, int mouseY,
            boolean enabled
    ) {
        boolean hover = enabled && inRect(mouseX, mouseY, bx, by, bw, bh);
        int fill = !enabled ? 0xFF151C26 : (hover ? COL_OOZE : 0xFF221A30);
        int border = enabled ? COL_OOZE : COL_BORDER;
        int txtCol = !enabled ? 0xFF556578 : (hover ? 0xFF0E141D : COL_TEXT);
        graphics.fill(bx, by, bx + bw, by + bh, fill);
        graphics.outline(bx, by, bw, bh, border);
        graphics.centeredText(this.font, label, bx + bw / 2, by + 3, txtCol);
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
