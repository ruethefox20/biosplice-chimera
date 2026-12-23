package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.item.FilledGraftNeedleItem;
import dev.biosplice.chimera.network.ChimeraInjectionFxPayload;
import dev.biosplice.chimera.state.BodySlot;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * Server side of the Graft Needle: self-injection only. Re-validates the needle in hand, then applies the graft
 * through {@link GraftService} (identical result to the Chimera Station), returns an empty needle and broadcasts
 * the injection pulse.
 */
public final class NeedleInjection {
    /** Length of the client-side injection pulse. */
    public static final int FX_TICKS = 30;

    private NeedleInjection() {
    }

    public static void handle(ServerPlayer player, InteractionHand hand, BodySlot slot) {
        if (slot == null || hand == null || !player.isAlive() || player.isSpectator()) {
            return;
        }
        ItemStack needle = player.getItemInHand(hand);
        Genome genome = FilledGraftNeedleItem.genomeOf(needle);
        if (genome == null) {
            // Needle moved or swapped out while the picker was open: nothing to inject.
            return;
        }
        if (ChimeraGuard.isSuppressed(player)) {
            player.sendOverlayMessage(
                    Component.literal("Cannot inject while morphed! Return to human form first.")
                            .withStyle(ChatFormatting.RED)
            );
            return;
        }

        if (GraftService.rejectUnsupported(player, slot, genome)) {
            return;
        }

        int potency = FilledGraftNeedleItem.potencyOf(needle, player.level().getGameTime());

        // Spend the load, hand the reusable needle back (stacks into the same hand when possible)
        needle.shrink(1);
        ItemStack empty = new ItemStack(ChimeraRegistries.GRAFT_NEEDLE);
        if (needle.isEmpty()) {
            player.setItemInHand(hand, empty);
        } else {
            player.getInventory().placeItemBackInInventory(empty, Prediction.PREDICTED);
        }

        GraftService.applyGraft(player, slot, genome, potency);
        playInjectionEffects(player, slot, genome);
    }

    private static void playInjectionEffects(ServerPlayer player, BodySlot slot, Genome genome) {
        ServerLevel level = player.level();
        double y = player.getY() + slotHeight(slot) * player.getBbHeight();
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BEE_STING, SoundSource.PLAYERS, 0.55f, 1.6f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 0.8f, 1.35f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, 1.5f);
        level.sendParticles(new DustParticleOptions(genome.color() & 0xFFFFFF, 1.1f),
                player.getX(), y, player.getZ(), 18, 0.25, 0.25, 0.25, 0.0);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), y, player.getZ(), 4, 0.3, 0.3, 0.3, 0.0);

        ChimeraInjectionFxPayload payload = new ChimeraInjectionFxPayload(player.getId(), slot, genome, FX_TICKS);
        ServerPlayNetworking.send(player, payload);
        for (ServerPlayer watcher : PlayerLookup.tracking(player)) {
            if (watcher != player) {
                ServerPlayNetworking.send(watcher, payload);
            }
        }
    }

    /** Rough vertical position of each body slot as a fraction of bounding-box height (for particles). */
    private static double slotHeight(BodySlot slot) {
        return switch (slot) {
            case HEAD -> 0.88;
            case TORSO, LEFT_ARM, RIGHT_ARM -> 0.6;
            case TAIL -> 0.42;
            case LEFT_LEG, RIGHT_LEG -> 0.22;
        };
    }
}
