package dev.biosplice.chimera.client;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.graft.ChimeraEffects;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.item.FilledGraftNeedleItem;
import dev.biosplice.chimera.network.ChimeraNeedleInjectPayload;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import dev.biosplice.chimera.state.OozeVariant;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Lightweight self-injection slot picker for a filled Graft Needle. Same 2-row, 7-slot selector and palette as
 * {@link ChimeraStationScreen}; confirming sends {@link ChimeraNeedleInjectPayload} and the server applies the graft
 * through the same {@code GraftService} the Station uses.
 */
public final class ChimeraNeedleScreen extends Screen {
    private static final int PANEL_W = 230;
    private static final int PANEL_H = 148;

    private static final int COL_BG = 0xF0141B26;
    private static final int COL_HEADER = 0xFF192332;
    private static final int COL_CARD = 0xFF1C2636;
    private static final int COL_BORDER = 0xFF2F4562;
    private static final int COL_ACCENT = 0xFF38D9C0;
    private static final int COL_OOZE = 0xFFA855F7;
    private static final int COL_TEXT = 0xFFE6F0FA;
    private static final int COL_MUTED = 0xFF8FA3BA;
    private static final int COL_GOOD = 0xFF55E6A5;
    private static final int COL_WARN = 0xFFFFB74D;
    private static final int COL_CRIT = 0xFFFF5A5A;
    private static final int COL_NOT_OFFERED_VEIL = 0xB0141B26;

    private static final BodySlot[] ROW1_SLOTS = { BodySlot.HEAD, BodySlot.TORSO, BodySlot.TAIL };
    private static final BodySlot[] ROW2_SLOTS = { BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM, BodySlot.LEFT_LEG, BodySlot.RIGHT_LEG };

    private static final int ROW_GAP = 3;
    private static final int BTN_H = 17;
    private static final int ROW1_Y = 24;
    private static final int ROW2_Y = ROW1_Y + BTN_H + 3;
    private static final int ROW1_W = (PANEL_W - 18 - 2 * ROW_GAP) / 3;
    private static final int ROW2_W = (PANEL_W - 18 - 3 * ROW_GAP) / 4;

    private static final int CARD_Y = 66;
    private static final int CARD_H = 52;
    private static final int ACTION_Y = 123;
    private static final int ACTION_W = 74;
    private static final int ACTION_H = 18;
    private static final int INJECT_X = 36;
    private static final int CANCEL_X = PANEL_W - 36 - ACTION_W;

    private final InteractionHand hand;
    private BodySlot selectedSlot = BodySlot.HEAD;
    private int left;
    private int top;

    public ChimeraNeedleScreen(InteractionHand hand) {
        super(Component.translatable("screen.biosplice_chimera.graft_needle"));
        this.hand = hand;
    }

    @Override
    protected void init() {
        this.left = (this.width - PANEL_W) / 2;
        this.top = (this.height - PANEL_H) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private ItemStack needle() {
        Player player = Minecraft.getInstance().player;
        return player != null ? player.getItemInHand(this.hand) : ItemStack.EMPTY;
    }

    @Override
    public void tick() {
        // Needle dropped or swapped away: nothing left to inject
        if (FilledGraftNeedleItem.genomeOf(needle()) == null) {
            this.onClose();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.left;
        int y = this.top;
        Player player = Minecraft.getInstance().player;
        ChimeraState state = ChimeraRegistries.getState(player);
        boolean suppressed = ChimeraGuard.isSuppressed(player);
        ItemStack needle = needle();
        Genome genome = FilledGraftNeedleItem.genomeOf(needle);
        long gameTime = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0L;

        graphics.fill(x, y, x + PANEL_W, y + PANEL_H, COL_BG);
        graphics.outline(x, y, PANEL_W, PANEL_H, COL_BORDER);
        graphics.fill(x + 1, y + 1, x + PANEL_W - 1, y + 20, COL_HEADER);
        graphics.text(this.font, "GRAFT NEEDLE", x + 8, y + 6, COL_ACCENT);
        if (genome != null) {
            String tag = genome.displayName().toUpperCase();
            graphics.text(this.font, tag, x + PANEL_W - this.font.width(tag) - 8, y + 6, genome.color() | 0xFF000000);
        }

        drawSlotRow(graphics, x + 9, y + ROW1_Y, ROW1_W, ROW1_SLOTS, state, genome, mouseX, mouseY);
        drawSlotRow(graphics, x + 9, y + ROW2_Y, ROW2_W, ROW2_SLOTS, state, genome, mouseX, mouseY);

        int cardX = x + 9;
        int cardY = y + CARD_Y;
        int cardW = PANEL_W - 18;
        graphics.fill(cardX, cardY, cardX + cardW, cardY + CARD_H, COL_CARD);
        graphics.outline(cardX, cardY, cardW, CARD_H, suppressed ? COL_CRIT : COL_BORDER);

        if (suppressed) {
            graphics.centeredText(this.font, "MORPHED — INJECTION SUSPENDED", cardX + cardW / 2, cardY + 6, COL_CRIT);
            graphics.centeredText(this.font, "Return to human form first.", cardX + cardW / 2, cardY + 19, COL_MUTED);
        } else if (genome != null) {
            GraftEntry existing = state.get(this.selectedSlot);
            if (existing != null) {
                graphics.text(this.font, fit("Replaces: " + existing.genome().displayName() + " in "
                        + this.selectedSlot.displayName(), cardW - 12), cardX + 6, cardY + 4, COL_WARN);
            } else {
                graphics.text(this.font, this.selectedSlot.displayName() + " slot: empty", cardX + 6, cardY + 4, COL_MUTED);
            }
            int potency = FilledGraftNeedleItem.potencyOf(needle, gameTime);
            int lineY = cardY + 4 + EffectPreview.LINE_H;
            if (genome == Genome.ENDER_DRAGON || genome.scalesWithPurity()) {
                graphics.text(this.font, "Potency: " + potency + "%", cardX + 6, lineY, COL_MUTED);
                lineY += EffectPreview.LINE_H;
            }
            EffectPreview.draw(graphics, this.font, this.selectedSlot, genome, cardX + 6, lineY, COL_ACCENT);
        }

        boolean canInject = !suppressed && genome != null && ChimeraEffects.supports(this.selectedSlot, genome);
        drawActionButton(graphics, x + INJECT_X, y + ACTION_Y, "INJECT", canInject, 0xFF174B44, COL_ACCENT, mouseX, mouseY);
        drawActionButton(graphics, x + CANCEL_X, y + ACTION_Y, "CANCEL", true, 0xFF2A2F3A, COL_MUTED, mouseX, mouseY);
    }

    private void drawSlotRow(
            GuiGraphicsExtractor graphics,
            int startX, int y, int btnW,
            BodySlot[] slots,
            ChimeraState state,
            Genome loaded,
            int mouseX, int mouseY
    ) {
        for (int i = 0; i < slots.length; i++) {
            BodySlot slot = slots[i];
            int bx = startX + i * (btnW + ROW_GAP);
            boolean sel = slot == this.selectedSlot;
            GraftEntry entry = state.get(slot);
            boolean isOozeSlot = entry != null && entry.genome().isOozeGenome();
            int slotOozeCol = (entry != null && entry.genome() == Genome.WHITE_OOZE) ? OozeVariant.WHITE.uiAccent() : COL_OOZE;
            boolean hover = inRect(mouseX, mouseY, bx, y, btnW, BTN_H);
            boolean offered = loaded == null || ChimeraEffects.supports(slot, loaded);

            int fill = sel ? 0xFF213A4A : (hover ? 0xFF223044 : COL_CARD);
            int border = sel ? COL_ACCENT : (isOozeSlot ? slotOozeCol : (entry != null ? COL_GOOD : COL_BORDER));
            graphics.fill(bx, y, bx + btnW, y + BTN_H, fill);
            graphics.outline(bx, y, btnW, BTN_H, border);

            String label = entry != null
                    ? (slots.length == 3 ? slot.buttonLabel() + ":" + entry.genome().shortTag() : slot.shortCode() + ":" + entry.genome().shortTag())
                    : slot.buttonLabel();
            int txtCol = sel ? COL_TEXT : (isOozeSlot ? slotOozeCol : (entry != null ? COL_GOOD : COL_MUTED));
            graphics.centeredText(this.font, fit(label, btnW - 4), bx + btnW / 2, y + 5, txtCol);
            if (!offered) {
                // The loaded mob has no such part: still selectable to inspect or purge, but clearly not a target
                graphics.fill(bx + 1, y + 1, bx + btnW - 1, y + BTN_H - 1, COL_NOT_OFFERED_VEIL);
            }
            if (hover && entry != null) {
                EffectPreview.tooltip(graphics, this.font, slot, entry, mouseX, mouseY);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int x = this.left;
        int y = this.top;

        if (clickSlotRow(mx, my, x + 9, y + ROW1_Y, ROW1_W, ROW1_SLOTS)
                || clickSlotRow(mx, my, x + 9, y + ROW2_Y, ROW2_W, ROW2_SLOTS)) {
            return true;
        }
        if (inRect(mx, my, x + INJECT_X, y + ACTION_Y, ACTION_W, ACTION_H)) {
            Player player = Minecraft.getInstance().player;
            Genome genome = FilledGraftNeedleItem.genomeOf(needle());
            if (!ChimeraGuard.isSuppressed(player) && genome != null
                    && ChimeraEffects.supports(this.selectedSlot, genome)) {
                ClientPlayNetworking.send(new ChimeraNeedleInjectPayload(this.hand, this.selectedSlot));
                this.onClose();
            }
            return true;
        }
        if (inRect(mx, my, x + CANCEL_X, y + ACTION_Y, ACTION_W, ACTION_H)) {
            this.onClose();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private boolean clickSlotRow(double mx, double my, int startX, int y, int btnW, BodySlot[] slots) {
        for (int i = 0; i < slots.length; i++) {
            int bx = startX + i * (btnW + ROW_GAP);
            if (inRect(mx, my, bx, y, btnW, BTN_H)) {
                this.selectedSlot = slots[i];
                return true;
            }
        }
        return false;
    }

    private void drawActionButton(
            GuiGraphicsExtractor graphics,
            int bx, int by,
            String label,
            boolean enabled,
            int activeFill,
            int accentBorder,
            int mouseX, int mouseY
    ) {
        boolean hover = enabled && inRect(mouseX, mouseY, bx, by, ACTION_W, ACTION_H);
        int fill = !enabled ? 0xFF18202B : (hover ? accentBorder : activeFill);
        int border = enabled ? accentBorder : COL_BORDER;
        int textCol = !enabled ? 0xFF607082 : (hover ? 0xFF0E141D : COL_TEXT);
        graphics.fill(bx, by, bx + ACTION_W, by + ACTION_H, fill);
        graphics.outline(bx, by, ACTION_W, ACTION_H, border);
        graphics.centeredText(this.font, label, bx + ACTION_W / 2, by + 5, textCol);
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
