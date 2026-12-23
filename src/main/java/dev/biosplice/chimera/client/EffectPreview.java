package dev.biosplice.chimera.client;

import dev.biosplice.chimera.graft.ChimeraEffects;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.GraftEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;

/** Wrapped effect text shared by the Station and the Graft Needle, whose cards leave room for {@link #MAX_LINES}. */
public final class EffectPreview {
    public static final int LINE_H = 9;
    public static final int MAX_LINES = 3;
    /** Text width inside the info card of both screens. */
    public static final int TEXT_W = 200;

    private EffectPreview() {
    }

    /** What the genome does in this slot, wrapped to the card. */
    public static List<String> lines(Font font, BodySlot slot, Genome genome) {
        return font.getSplitter().splitLines(ChimeraEffects.describe(slot, genome), TEXT_W, Style.EMPTY)
                .stream().map(FormattedText::getString).toList();
    }

    /** Draws the wrapped effect and returns the y of the next line. */
    static int draw(GuiGraphicsExtractor graphics, Font font, BodySlot slot, Genome genome, int x, int y, int color) {
        for (String line : lines(font, slot, genome)) {
            graphics.text(font, line, x, y, color);
            y += LINE_H;
        }
        return y;
    }

    /** Tooltip of a slot button: the graft that is in it now. */
    static void tooltip(GuiGraphicsExtractor graphics, Font font, BodySlot slot, GraftEntry entry, int mouseX, int mouseY) {
        List<Component> text = new ArrayList<>();
        String potency = entry.potency() < GraftEntry.MAX_POTENCY ? " [" + entry.potency() + "%]" : "";
        text.add(Component.literal(slot.displayName() + ": " + entry.genome().displayName() + potency));
        lines(font, slot, entry.genome()).forEach(line -> text.add(Component.literal(line).withStyle(ChatFormatting.GRAY)));
        graphics.setComponentTooltipForNextFrame(font, text, mouseX, mouseY);
    }
}
