package dev.biosplice.chimera.client;

import dev.biosplice.chimera.item.BioBagItem;
import dev.biosplice.chimera.item.BioBagLogic;
import dev.biosplice.chimera.menu.BioBagMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Portable Bio Bag screen: 2x5 vial grid, coolant slot with a frost gauge, player inventory.
 * Same dark-slate lab palette as {@link ChimeraStationScreen}.
 */
public final class BioBagScreen extends AbstractContainerScreen<BioBagMenu> {
    private static final int PANEL_W = 176;
    private static final int PANEL_H = 166;

    private static final int COL_BG = 0xF0141B26;
    private static final int COL_HEADER = 0xFF192332;
    private static final int COL_BORDER = 0xFF2F4562;
    private static final int COL_ACCENT = 0xFF38D9C0;
    private static final int COL_SLOT_BG = 0xFF0E141D;
    private static final int COL_MUTED = 0xFF8FA3BA;
    private static final int COL_FROST = 0xFF7FD3FF;
    private static final int COL_FROST_DIM = 0xFF1B3346;

    private static final int GAUGE_X = 156;
    private static final int GAUGE_Y = 20;
    private static final int GAUGE_W = 8;
    private static final int GAUGE_H = 38;

    public BioBagScreen(BioBagMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title, PANEL_W, PANEL_H);
        this.titleLabelY = -1000;
        this.inventoryLabelY = -1000;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;

        graphics.fill(x, y, x + PANEL_W, y + PANEL_H, COL_BG);
        graphics.outline(x, y, PANEL_W, PANEL_H, COL_BORDER);
        graphics.fill(x + 1, y + 1, x + PANEL_W - 1, y + 15, COL_HEADER);
        graphics.text(this.font, "PORTABLE BIO BAG", x + 8, y + 4, COL_ACCENT);

        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 5; col++) {
                drawSlotBox(graphics, x + BioBagMenu.VIAL_X + col * 18 - 1, y + BioBagMenu.VIAL_Y + row * 18 - 1, COL_BORDER);
            }
        }

        int seconds = this.menu.coolantSeconds();
        boolean chilled = seconds > 0;
        drawSlotBox(graphics, x + BioBagMenu.COOLANT_X - 1, y + BioBagMenu.COOLANT_Y - 1, chilled ? COL_FROST : COL_BORDER);
        graphics.centeredText(this.font, "ICE", x + BioBagMenu.COOLANT_X + 8, y + BioBagMenu.COOLANT_Y - 11, COL_MUTED);

        // Frost gauge (fills bottom-up with remaining coolant)
        int gx = x + GAUGE_X;
        int gy = y + GAUGE_Y;
        graphics.fill(gx, gy, gx + GAUGE_W, gy + GAUGE_H, COL_FROST_DIM);
        graphics.outline(gx - 1, gy - 1, GAUGE_W + 2, GAUGE_H + 2, COL_BORDER);
        int maxSeconds = BioBagLogic.MAX_COOLANT / 20;
        int filled = Math.min(GAUGE_H, (int) Math.ceil(GAUGE_H * (seconds / (double) maxSeconds)));
        if (filled > 0) {
            graphics.fill(gx, gy + GAUGE_H - filled, gx + GAUGE_W, gy + GAUGE_H, COL_FROST);
        }

        String status = chilled
                ? "Chilled " + BioBagItem.formatTicks(seconds * 20) + "  -" + BioBagLogic.SLOWDOWN_PERCENT + "% decay"
                : "No coolant: normal decay";
        graphics.text(this.font, status, x + 8, y + 62, chilled ? COL_FROST : COL_MUTED);
        graphics.text(this.font, "Inventory", x + BioBagMenu.INV_X, y + BioBagMenu.INV_Y - 10, COL_MUTED);

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotBox(graphics, x + BioBagMenu.INV_X + col * 18 - 1, y + BioBagMenu.INV_Y + row * 18 - 1, COL_BORDER);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawSlotBox(graphics, x + BioBagMenu.INV_X + col * 18 - 1, y + BioBagMenu.HOTBAR_Y - 1, COL_BORDER);
        }
    }

    private static void drawSlotBox(GuiGraphicsExtractor graphics, int sx, int sy, int border) {
        graphics.fill(sx, sy, sx + 18, sy + 18, COL_SLOT_BG);
        graphics.outline(sx, sy, 18, 18, border);
    }
}
