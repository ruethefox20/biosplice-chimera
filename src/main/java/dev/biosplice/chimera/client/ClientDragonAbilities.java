package dev.biosplice.chimera.client;

import dev.biosplice.chimera.graft.DragonAbilities;
import dev.biosplice.chimera.graft.DragonWings;
import dev.biosplice.chimera.network.DragonBreathPayload;
import dev.biosplice.chimera.network.DragonTakeoffPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;

import java.util.Locale;

/**
 * Client half of the Ender Dragon abilities: Dragon Breath key handling + HUD cooldown state, and sprint-jump wing
 * takeoff detection followed by deploying the glide through vanilla's START_FALL_FLYING path.
 */
public final class ClientDragonAbilities {
    /** Ticks between the takeoff request and deploying the wings (lets the launch velocity arrive first). */
    private static final int GLIDE_DEPLOY_DELAY_TICKS = 5;

    private static boolean wasOnGround = true;
    private static int glideDeployIn = -1;
    private static int takeoffCooldown = 0;

    private static long breathReadyAt = 0L;
    private static int breathTotalTicks = 1;

    private ClientDragonAbilities() {
    }

    public static void onCooldownSync(long readyAtGameTime, int totalTicks) {
        breathReadyAt = readyAtGameTime;
        breathTotalTicks = Math.max(1, totalTicks);
    }

    public static void reset() {
        wasOnGround = true;
        glideDeployIn = -1;
        takeoffCooldown = 0;
        breathReadyAt = 0L;
        breathTotalTicks = 1;
    }

    /** Remaining breath cooldown in ticks (0 = ready). */
    public static long breathTicksRemaining(Minecraft mc) {
        return mc.level == null ? 0L : Math.max(0L, breathReadyAt - mc.level.getGameTime());
    }

    public static float breathRechargeFraction(Minecraft mc) {
        return 1.0f - Math.min(1.0f, breathTicksRemaining(mc) / (float) breathTotalTicks);
    }

    public static void tick(Minecraft mc, KeyMapping breathKey) {
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        tickTakeoff(mc, player);
        while (breathKey.consumeClick()) {
            tryBreath(mc, player);
        }
    }

    private static void tickTakeoff(Minecraft mc, LocalPlayer player) {
        if (takeoffCooldown > 0) {
            takeoffCooldown--;
        }
        boolean onGround = player.onGround();
        // A sprint-jump just happened: left the ground this tick, moving up, sprinting, jump held.
        if (wasOnGround && !onGround && player.getDeltaMovement().y > 0.2 && player.isSprinting()
                && mc.options.keyJump.isDown() && takeoffCooldown == 0
                && !player.isFallFlying() && !player.isInWater() && !player.getAbilities().flying
                && DragonWings.hasDragonWings(player)) {
            ClientPlayNetworking.send(new DragonTakeoffPayload());
            takeoffCooldown = DragonAbilities.TAKEOFF_COOLDOWN_TICKS;
            glideDeployIn = GLIDE_DEPLOY_DELAY_TICKS;
        }
        wasOnGround = onGround;

        if (glideDeployIn > 0) {
            glideDeployIn--;
        } else if (glideDeployIn == 0) {
            glideDeployIn = -1;
            // Same path vanilla uses when jump is pressed in mid-air with an elytra
            if (!player.onGround() && !player.isFallFlying() && player.tryToStartFallFlying()) {
                player.connection.send(new ServerboundPlayerCommandPacket(
                        player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
            }
        }
    }

    private static void tryBreath(Minecraft mc, LocalPlayer player) {
        if (DragonAbilities.dragonHead(player) == null) {
            player.sendOverlayMessage(Component.literal("Dragon Breath needs an Ender Dragon Head graft.")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!player.getMainHandItem().isEmpty()) {
            player.sendOverlayMessage(Component.literal("Empty your main hand to use Dragon Breath.")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        long remaining = breathTicksRemaining(mc);
        if (remaining > 0) {
            player.sendOverlayMessage(Component.literal(
                    String.format(Locale.ROOT, "Dragon Breath recharging (%.1fs)", remaining / 20.0))
                    .withStyle(ChatFormatting.DARK_PURPLE));
            return;
        }
        ClientPlayNetworking.send(new DragonBreathPayload());
    }
}
