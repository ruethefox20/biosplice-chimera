package dev.biosplice.chimera.client;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.graft.ChimeraEffects;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.item.DragonVialItem;
import dev.biosplice.chimera.menu.ChimeraStationMenu;
import dev.biosplice.chimera.network.ChimeraGraftPayload;
import dev.biosplice.chimera.network.ChimeraPurgePayload;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import dev.biosplice.chimera.state.OozeVariant;
import dev.biosplice.dna.DnaVialComponent;
import dev.biosplice.registry.BioSpliceRegistries;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Static sci-fi GUI for the 7-slot Chimera Grafting Station:
 * 2-row anatomical slot selector (Row 1: Head/Torso/Tail; Row 2: L.Arm/R.Arm/L.Leg/R.Leg),
 * accepts BioSplice {@code dna_vial}s (-> INJECT, leaves {@code dirty_vial}) or Dark Ooze vials (-> INFUSE).
 */
public final class ChimeraStationScreen extends AbstractContainerScreen<ChimeraStationMenu> {
    private static final int PANEL_W = 230;
    private static final int PANEL_H = 242;

    // BioSplice dark-slate lab color palette
    private static final int COL_BG = 0xF0141B26;
    private static final int COL_CARD = 0xFF1C2636;
    private static final int COL_BORDER = 0xFF2F4562;
    private static final int COL_ACCENT = 0xFF38D9C0;
    private static final int COL_OOZE = 0xFFA855F7;
    private static final int COL_OOZE_FILL = 0xFF3B1557;
    private static final int COL_SLOT_BG = 0xFF0E141D;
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

    private static final int GRAFT_BTN_X = 66;
    private static final int GRAFT_BTN_Y = 124;
    private static final int GRAFT_BTN_W = 74;
    private static final int GRAFT_BTN_H = 18;

    private static final int PURGE_BTN_X = 146;
    private static final int PURGE_BTN_Y = 124;
    private static final int PURGE_BTN_W = 74;
    private static final int PURGE_BTN_H = 18;

    private BodySlot selectedSlot = BodySlot.HEAD;

    public ChimeraStationScreen(ChimeraStationMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title, PANEL_W, PANEL_H);
        this.titleLabelY = -1000;
        this.inventoryLabelX = ChimeraStationMenu.INV_START_X;
        this.inventoryLabelY = 149;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;

        Player player = Minecraft.getInstance().player;
        ChimeraState state = ChimeraRegistries.getState(player);
        boolean suppressed = ChimeraGuard.isSuppressed(player);
        int instability = state.instability();
        int dominantCorr = state.dominantCorruption();
        OozeVariant dominantVar = state.dominantOozeVariant();

        // Main panel frame
        graphics.fill(x, y, x + PANEL_W, y + PANEL_H, COL_BG);
        graphics.outline(x, y, PANEL_W, PANEL_H, COL_BORDER);
        graphics.fill(x + 1, y + 1, x + PANEL_W - 1, y + 20, 0xFF192332);

        // Header title + Instability / Corruption readout
        graphics.text(this.font, "CHIMERA GRAFTING STATION", x + 8, y + 6, COL_ACCENT);
        String badge = dominantCorr > 0 ? ("CORR " + dominantCorr + "%") : ("INSTAB " + instability);
        int badgeCol = dominantCorr > 0 ? dominantVar.uiAccent() : COL_MUTED;
        graphics.text(this.font, badge, x + PANEL_W - this.font.width(badge) - 8, y + 6, badgeCol);

        // Inspect Slot 0
        ItemStack vialStack = this.menu.getVialStack();
        OozeVariant vialOoze = ChimeraStationMenu.getOozeVialVariant(vialStack);
        boolean isOozeVial = (vialOoze != null);
        boolean isDragonVial = ChimeraStationMenu.isDragonVial(vialStack);
        DnaVialComponent dnaVial = ChimeraStationMenu.isDnaVial(vialStack)
                ? vialStack.get(BioSpliceRegistries.DNA_VIAL_COMPONENT)
                : null;
        Genome vialGenome = isDragonVial ? Genome.ENDER_DRAGON : Genome.fromDnaVial(dnaVial);
        long gameTime = (Minecraft.getInstance().level != null) ? Minecraft.getInstance().level.getGameTime() : 0L;
        int dragonPotency = isDragonVial ? DragonVialItem.computePotency(vialStack, gameTime) : 100;

        // 2-row 7-slot selector grid
        drawSlotRow(graphics, x + 9, y + ROW1_Y, ROW1_W, ROW1_SLOTS, state, vialGenome, mouseX, mouseY);
        drawSlotRow(graphics, x + 9, y + ROW2_Y, ROW2_W, ROW2_SLOTS, state, vialGenome, mouseX, mouseY);

        // Info card
        int cardX = x + 9;
        int cardY = y + 66;
        int cardW = PANEL_W - 18;
        int cardH = 52;
        int oozeAccent = isOozeVial ? vialOoze.uiAccent() : COL_OOZE;
        int oozeFill = isOozeVial ? vialOoze.uiButtonFill() : COL_OOZE_FILL;
        graphics.fill(cardX, cardY, cardX + cardW, cardY + cardH, COL_CARD);
        graphics.outline(cardX, cardY, cardW, cardH, suppressed ? COL_CRIT : (isOozeVial ? oozeAccent : COL_BORDER));

        int lineY = cardY + 4;
        if (suppressed) {
            graphics.fill(cardX + 1, cardY + 1, cardX + cardW - 1, cardY + 13, 0xCC6B1818);
            graphics.centeredText(this.font, "MORPHED — GRAFTING & TRAITS SUSPENDED", cardX + cardW / 2, cardY + 3, 0xFFFFD0D0);
            lineY = cardY + 15;
        }

        GraftEntry activeEntry = state.get(this.selectedSlot);

        if (isOozeVial) {
            int count = vialStack.getCount();
            int currentVarCorr = state.corruption(vialOoze);
            int gain = ChimeraStationMenu.computeOozeCorruptionGain(count);
            int projected = Math.min(ChimeraState.MAX_CORRUPTION, currentVarCorr + gain);
            graphics.text(this.font, fit(vialOoze.displayName().toUpperCase() + " INFUSION (" + count + "x vial)", cardW - 12),
                    cardX + 6, lineY, oozeAccent);
            graphics.text(this.font, fit("Corruption: " + currentVarCorr + "% -> " + projected + "% (+" + gain + "%)", cardW - 12),
                    cardX + 6, lineY + 12, COL_TEXT);
            graphics.text(this.font, fit("Permanent curse — cannot be purged!", cardW - 12),
                    cardX + 6, lineY + 23, COL_CRIT);
        } else {
            // The effect needs up to three lines, so while morphed the banner takes the place of the first one
            boolean showsVial = vialGenome != null || (dnaVial != null && (dnaVial.isHuman() || dnaVial.isValid()));
            if (suppressed && showsVial) {
                lineY -= EffectPreview.LINE_H;
            } else if (activeEntry != null) {
                int col = activeEntry.genome() == Genome.WHITE_OOZE
                        ? OozeVariant.WHITE.uiAccent()
                        : (activeEntry.genome() == Genome.DARK_OOZE ? COL_OOZE : COL_GOOD);
                String potTag = activeEntry.potency() < 100 ? (" [" + activeEntry.potency() + "%]") : "";
                graphics.text(this.font, fit("Active: " + activeEntry.genome().displayName() + potTag, cardW - 12),
                        cardX + 6, lineY, col);
                if (!showsVial) {
                    lineY = EffectPreview.draw(graphics, this.font, this.selectedSlot, activeEntry.genome(),
                            cardX + 6, lineY + EffectPreview.LINE_H, COL_TEXT) - EffectPreview.LINE_H;
                }
            } else {
                graphics.text(this.font, this.selectedSlot.displayName() + " slot: empty", cardX + 6, lineY, COL_MUTED);
            }

            lineY += EffectPreview.LINE_H;
            if (vialGenome != null) {
                String vial = isDragonVial
                        ? "Dragon Vial: " + dragonPotency + "% potency (leaves Dirty Vial)"
                        : vialGenome.scalesWithPurity()
                        ? vialGenome.displayName() + " Vial: " + vialGenome.potencyFrom(dnaVial, gameTime) + "% potency (leaves Dirty Vial)"
                        : "DNA Vial: " + vialGenome.displayName() + " (leaves Dirty Vial)";
                graphics.text(this.font, fit(vial, cardW - 12), cardX + 6, lineY, vialGenome.color());
                EffectPreview.draw(graphics, this.font, this.selectedSlot, vialGenome,
                        cardX + 6, lineY + EffectPreview.LINE_H, COL_ACCENT);
            } else if (dnaVial != null && dnaVial.isHuman()) {
                graphics.text(this.font, "Human blood vials cannot be grafted.", cardX + 6, lineY, COL_WARN);
            } else if (dnaVial != null && dnaVial.isValid()) {
                graphics.text(this.font, fit("Unsupported DNA: " + dnaVial.displayLabel(), cardW - 12),
                        cardX + 6, lineY, COL_WARN);
            } else if (!suppressed) {
                graphics.text(this.font, "Insert a BioSplice DNA Vial or Dark Ooze.", cardX + 6, lineY, COL_MUTED);
            }
        }

        // Input slot frame
        drawSlotBox(graphics, x + ChimeraStationMenu.VIAL_SLOT_X - 1, y + ChimeraStationMenu.INPUT_SLOT_Y - 1);

        // Inject / Infuse & Purge action buttons
        boolean canGraft = !suppressed && (isOozeVial
                || (vialGenome != null && ChimeraEffects.supports(this.selectedSlot, vialGenome)));
        boolean canPurge = activeEntry != null;
        drawActionButton(graphics, x + GRAFT_BTN_X, y + GRAFT_BTN_Y, GRAFT_BTN_W, GRAFT_BTN_H,
                isOozeVial ? "INFUSE" : "INJECT",
                canGraft,
                isOozeVial ? oozeFill : 0xFF174B44,
                isOozeVial ? oozeAccent : COL_ACCENT,
                mouseX, mouseY);
        drawActionButton(graphics, x + PURGE_BTN_X, y + PURGE_BTN_Y, PURGE_BTN_W, PURGE_BTN_H,
                "PURGE", canPurge, 0xFF4D1E24, COL_CRIT, mouseX, mouseY);

        // Player inventory + hotbar slot frames
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotBox(graphics, x + ChimeraStationMenu.INV_START_X + col * 18 - 1,
                        y + ChimeraStationMenu.INV_START_Y + row * 18 - 1);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawSlotBox(graphics, x + ChimeraStationMenu.INV_START_X + col * 18 - 1,
                    y + ChimeraStationMenu.HOTBAR_Y - 1);
        }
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
            boolean sel = (slot == this.selectedSlot);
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
        int x = this.leftPos;
        int y = this.topPos;

        if (clickSlotRow(mx, my, x + 9, y + ROW1_Y, ROW1_W, ROW1_SLOTS)) {
            return true;
        }
        if (clickSlotRow(mx, my, x + 9, y + ROW2_Y, ROW2_W, ROW2_SLOTS)) {
            return true;
        }

        if (inRect(mx, my, x + GRAFT_BTN_X, y + GRAFT_BTN_Y, GRAFT_BTN_W, GRAFT_BTN_H)) {
            ClientPlayNetworking.send(new ChimeraGraftPayload(this.menu.containerId, this.selectedSlot));
            return true;
        }

        if (inRect(mx, my, x + PURGE_BTN_X, y + PURGE_BTN_Y, PURGE_BTN_W, PURGE_BTN_H)) {
            ClientPlayNetworking.send(new ChimeraPurgePayload(this.menu.containerId, this.selectedSlot));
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
            int bx, int by, int bw, int bh,
            String label,
            boolean enabled,
            int activeFill,
            int accentBorder,
            int mouseX, int mouseY
    ) {
        boolean hover = enabled && inRect(mouseX, mouseY, bx, by, bw, bh);
        int fill = !enabled ? 0xFF18202B : (hover ? accentBorder : activeFill);
        int border = enabled ? accentBorder : COL_BORDER;
        int textCol = !enabled ? 0xFF607082 : (hover ? 0xFF0E141D : COL_TEXT);
        graphics.fill(bx, by, bx + bw, by + bh, fill);
        graphics.outline(bx, by, bw, bh, border);
        graphics.centeredText(this.font, label, bx + bw / 2, by + 5, textCol);
    }

    private static void drawSlotBox(GuiGraphicsExtractor graphics, int sx, int sy) {
        graphics.fill(sx, sy, sx + 18, sy + 18, COL_SLOT_BG);
        graphics.outline(sx, sy, 18, 18, COL_BORDER);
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
