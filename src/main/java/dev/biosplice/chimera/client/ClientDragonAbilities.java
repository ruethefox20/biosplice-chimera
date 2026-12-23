package dev.biosplice.chimera.client;

import dev.biosplice.chimera.graft.DragonAbilities;
import dev.biosplice.chimera.graft.DragonWings;
import dev.biosplice.chimera.network.DragonTakeoffPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;

/**
 * Client half of the Ender Dragon wing takeoff: detects the sprint-jump, then deploys the glide through vanilla's
 * START_FALL_FLYING path. Dragon Breath is on the Head ability key, see {@link ClientHeadAbilities}.
 */
public final class ClientDragonAbilities {
    /** Ticks between the takeoff request and deploying the wings (lets the launch velocity arrive first). */
    private static final int GLIDE_DEPLOY_DELAY_TICKS = 5;

    private static boolean wasOnGround = true;
    private static int glideDeployIn = -1;
    private static int takeoffCooldown = 0;

    private ClientDragonAbilities() {
    }

    public static void reset() {
        wasOnGround = true;
        glideDeployIn = -1;
        takeoffCooldown = 0;
    }

    public static void tick(Minecraft mc) {
        if (mc.player != null) {
            tickTakeoff(mc, mc.player);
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
}
