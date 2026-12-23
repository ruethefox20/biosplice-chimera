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
     * Tells the player and returns {@code true} if the mob has no such body part. Callers check this before they
     * consume anything.
     */
    public static boolean rejectUnsupported(ServerPlayer player, BodySlot slot, Genome genome) {
        if (ChimeraEffects.supports(slot, genome)) {
            return false;
        }
        player.sendOverlayMessage(Component.translatableWithFallback("message.biosplice_chimera.no_such_part",
                "%s has no %s to graft.", genome.label(), slot.displayName()).withStyle(ChatFormatting.RED));
        return true;
    }

    /**
     * Grafts {@code genome} into {@code slot} (replacing any existing graft there), re-validates Torso equipment,
     * reconciles traits and sends the standard overlay message. Callers handle item consumption and gating
     * (morph suppression, vial validity, {@link #rejectUnsupported}) beforehand.
     *
     * @param potency 25..100; less than 100 only for the Ender Dragon (decaying Dragon Egg) and bosses from impure DNA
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
                    Component.literal(verb).append(genome.label()).append(potency < GraftEntry.MAX_POTENCY ? " (" + potency + "% potency)" : "").append(" into " + slot.displayName() + ": ")
                            .append(ChimeraEffects.effectText(slot, genome))
                            .withStyle(ChatFormatting.AQUA)
            );
        }
    }
}
