package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * The one place a genome graft is written into a player's {@link ChimeraState}. The Chimera Grafting Station and
 * the Graft Needle both call this, so the two paths can never drift apart in stats or side effects.
 */
public final class GraftService {
    private GraftService() {
    }

    /**
     * Grafts {@code genome} into {@code slot} (replacing any existing graft there), re-validates Torso equipment,
     * reconciles traits and sends the standard overlay message. Callers handle item consumption and gating
     * (morph suppression, vial validity) beforehand.
     *
     * @param potency 25..100; only Ender Dragon grafts from a decaying Dragon Egg source use less than 100
     */
    public static void applyGraft(ServerPlayer player, BodySlot slot, Genome genome, int potency) {
        long gameTime = player.level().getGameTime();
        ChimeraState current = ChimeraRegistries.getState(player);
        boolean replaced = current.has(slot);
        ChimeraState updated = current.withGraft(slot, new GraftEntry(genome, gameTime, potency));
        player.setAttached(ChimeraRegistries.CHIMERA_STATE, updated);
        ChimeraEffectHandler.validateEquipmentForTorso(player, updated);
        ChimeraEffectHandler.reconcilePlayerState(player, false);

        String verb = replaced ? "Re-grafted " : "Grafted ";
        if (genome == Genome.ENDER_DRAGON) {
            player.sendOverlayMessage(
                    Component.literal(verb + "Ender Dragon (" + potency + "% potency) into " + slot.displayName() + "!")
                            .withStyle(ChatFormatting.LIGHT_PURPLE)
            );
        } else {
            player.sendOverlayMessage(
                    Component.literal(verb + genome.displayName() + " into " + slot.displayName() + ": "
                                    + ChimeraEffects.describe(slot, genome))
                            .withStyle(ChatFormatting.AQUA)
            );
        }
    }
}
