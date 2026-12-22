package dev.biosplice.chimera.item;

import dev.biosplice.chimera.state.OozeVariant;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * Rare, irreversible Ooze Vial (Dark Ooze or White Ooze). Infusing one or more vials at the
 * Chimera Grafting Station permanently raises that variant's Corruption meter (0..100).
 */
public final class DarkOozeVialItem extends Item {
    private final OozeVariant variant;

    public DarkOozeVialItem(Properties properties) {
        this(properties, OozeVariant.DARK);
    }

    public DarkOozeVialItem(Properties properties, OozeVariant variant) {
        super(properties);
        this.variant = variant;
    }

    public OozeVariant variant() {
        return this.variant;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {
        String flavor = (this.variant == OozeVariant.WHITE)
                ? "Pale, luminous End-born ooze."
                : "Viscous, whispering dark ooze.";
        tooltip.accept(Component.literal(flavor).withStyle(this.variant.chatPrimary()));
        tooltip.accept(Component.literal("Infuse at a Chimera Grafting Station (+20% "
                + this.variant.displayName() + " Corruption)").withStyle(this.variant.chatSecondary()));
        tooltip.accept(Component.literal("Warning: Corruption cannot be purged.").withStyle(ChatFormatting.DARK_RED));
    }
}
