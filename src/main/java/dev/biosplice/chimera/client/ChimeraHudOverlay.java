package dev.biosplice.chimera.client;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.graft.ActiveAbilities;
import dev.biosplice.chimera.graft.Trait;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import dev.biosplice.chimera.state.OozeVariant;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/**
 * Compact corner HUD readout showing active Chimera injections, display-only Instability,
 * and independent Dark Ooze / White Ooze Corruption bars whenever active.
 */
public final class ChimeraHudOverlay implements HudElement {
    private static final int BG_COLOR = 0xCC141B26;
    private static final int COL_ACTIVE = 0xFF38D9C0;
    private static final int COL_PAUSED = 0xFF8FA3BA;
    /** Head ability bar (Dragon Breath, Goat Charge): magenta when ready, dimmed while recharging. */
    private static final int ABILITY_ACCENT = 0xFFD946EF;
    private static final int ABILITY_RECHARGING = 0xFF9A6AA8;
    private static final int ABILITY_BAR_BG = 0xFF2A1430;

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.gui.hud.isHidden() || player.isCreative() || player.isSpectator()) {
            return;
        }

        ChimeraState state = ChimeraRegistries.getState(player);
        int darkCorr = state.corruption();
        int whiteCorr = state.whiteCorruption();
        if (state.isEmpty() && darkCorr <= 0 && whiteCorr <= 0) {
            return;
        }

        boolean suppressed = ChimeraGuard.isSuppressed(player);

        StringBuilder slotsLine = new StringBuilder();
        for (BodySlot slot : BodySlot.values()) {
            GraftEntry entry = state.get(slot);
            if (entry != null) {
                if (!slotsLine.isEmpty()) {
                    slotsLine.append(' ');
                }
                slotsLine.append(slot.shortCode()).append(':').append(entry.genome().shortTag());
            }
        }

        String line1 = state.isEmpty()
                ? "CHIMERA [0] — INFECTED"
                : ("CHIMERA [" + state.count() + "] " + slotsLine);
        String line2 = suppressed ? "MORPHED (PAUSED)" : "Instability: " + state.instability();
        String darkLine = darkCorr > 0 ? (OozeVariant.DARK.hudLabel() + " " + darkCorr + "%") : null;
        String whiteLine = whiteCorr > 0 ? (OozeVariant.WHITE.hudLabel() + " " + whiteCorr + "%") : null;
        List<Trait> abilities = suppressed ? List.of() : ActiveAbilities.of(player);
        List<String> abilityLines = abilities.stream().map(ability -> abilityLine(mc, player, ability, abilities.size() > 1)).toList();

        OozeVariant dominant = state.dominantOozeVariant();
        int accent = suppressed ? COL_PAUSED : (state.hasAnyCorruption() ? dominant.uiAccent() : COL_ACTIVE);

        Font font = mc.font;
        int w = Math.max(font.width(line1), font.width(line2));
        int barCount = 0;
        if (darkLine != null) {
            w = Math.max(w, Math.max(font.width(darkLine), 104));
            barCount++;
        }
        if (whiteLine != null) {
            w = Math.max(w, Math.max(font.width(whiteLine), 104));
            barCount++;
        }
        for (String line : abilityLines) {
            w = Math.max(w, Math.max(font.width(line), 104));
            barCount++;
        }
        w += 10;
        int h = 24 + barCount * 18;
        int x = 8;
        int y = 8;

        graphics.fill(x, y, x + w, y + h, BG_COLOR);
        graphics.outline(x, y, w, h, accent);
        graphics.text(font, line1, x + 5, y + 4, 0xFFE6F0FA);
        graphics.text(font, line2, x + 5, y + 14, suppressed ? COL_PAUSED : COL_ACTIVE);

        int barTop = y + 25;
        if (darkLine != null) {
            drawCorruptionBar(graphics, font, x + 5, barTop, w - 10, darkLine, darkCorr, OozeVariant.DARK);
            barTop += 18;
        }
        if (whiteLine != null) {
            drawCorruptionBar(graphics, font, x + 5, barTop, w - 10, whiteLine, whiteCorr, OozeVariant.WHITE);
            barTop += 18;
        }
        for (int i = 0; i < abilities.size(); i++) {
            float fill = ClientAbilities.rechargeFraction(mc, abilities.get(i));
            drawBar(graphics, font, x + 5, barTop, w - 10, abilityLines.get(i), fill,
                    fill >= 1.0f ? ABILITY_ACCENT : ABILITY_RECHARGING, ABILITY_BAR_BG, ABILITY_ACCENT);
            barTop += 18;
        }
    }

    /** With several abilities, an arrow marks the one the key uses. */
    private static String abilityLine(Minecraft mc, Player player, Trait ability, boolean several) {
        long remaining = ClientAbilities.ticksRemaining(mc, ability);
        String line = (remaining <= 0
                ? Component.translatable("hud.biosplice_chimera.ability_ready", ability.text())
                : Component.translatable("hud.biosplice_chimera.ability_recharging", ability.text(),
                        ClientAbilities.seconds(remaining))).getString();
        return several && ability == ClientAbilities.current(player) ? "> " + line : line;
    }

    /** Same layout as the Corruption bars: label, then a 4px bar 10px below it. */
    private static void drawBar(
            GuiGraphicsExtractor graphics,
            Font font,
            int x, int y, int barW,
            String label,
            float fraction,
            int labelColor,
            int bgColor,
            int fillColor
    ) {
        graphics.text(font, label, x, y, labelColor);
        int barY = y + 10;
        int fillW = Math.round(barW * Math.max(0f, Math.min(1f, fraction)));
        graphics.fill(x, barY, x + barW, barY + 4, bgColor);
        if (fillW > 0) {
            graphics.fill(x, barY, x + fillW, barY + 4, fillColor);
        }
    }

    private static void drawCorruptionBar(
            GuiGraphicsExtractor graphics,
            Font font,
            int x, int y, int barW,
            String label,
            int value,
            OozeVariant variant
    ) {
        graphics.text(font, label, x, y, variant.uiAccent());
        int barY = y + 10;
        int fillW = (int) Math.round(barW * (value / (double) ChimeraState.MAX_CORRUPTION));
        graphics.fill(x, barY, x + barW, barY + 4, variant.hudBarBg());
        if (fillW > 0) {
            graphics.fill(x, barY, x + fillW, barY + 4, variant.hudBarFill());
        }
    }
}
