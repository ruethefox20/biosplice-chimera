package dev.biosplice.chimera.client.mixin;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.client.ClientOozeTransition;
import dev.biosplice.chimera.client.VanillaMobPartCache;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1. Hides individual vanilla player limbs (+ their 2nd-layer overlays) when replaced by a true
 *    vanilla mob limb in {@link VanillaMobPartCache} (restoring visibility first so shared
 *    {@code PlayerModel} instances never leak hidden limbs across players).
 * 2. Applies a subtle BioSplice-style body hunch and organic limb shudder while a player is actively
 *    undergoing a Dark Ooze morph transition.
 */
// priority > 1000 (default): BioSplice's own PlayerModelMixin also injects at TAIL of setupAnim and unconditionally
// sets head/body/arms/legs visible again (biosplice$resetModelPartTransforms). Same-priority TAIL callbacks run in
// mixin-application order, which isn't fixed across launches, so our limb hiding was intermittently undone.
// A higher priority applies this mixin later, so its TAIL callback runs after BioSplice's reset.
@Mixin(value = PlayerModel.class, priority = 1500)
public abstract class ChimeraPlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void biospliceChimera$applyLimbReplacementAndOozePose(AvatarRenderState state, CallbackInfo ci) {
        PlayerModel self = (PlayerModel) (Object) this;

        // Always restore vanilla visibility first (respecting PlayerSkin outer-layer flags)
        self.head.visible = true;
        self.hat.visible = state.showHat;
        self.body.visible = true;
        self.jacket.visible = state.showJacket;
        self.leftArm.visible = true;
        self.leftSleeve.visible = state.showLeftSleeve;
        self.rightArm.visible = true;
        self.rightSleeve.visible = state.showRightSleeve;
        self.leftLeg.visible = true;
        self.leftPants.visible = state.showLeftPants;
        self.rightLeg.visible = true;
        self.rightPants.visible = state.showRightPants;

        // 1. Per-slot vanilla limb hiding for true mob limb replacements
        Level level = Minecraft.getInstance().level;
        if (level != null) {
            Entity entity = level.getEntity(state.id);
            if (entity instanceof Player player && !ChimeraGuard.isSuppressed(player)) {
                ChimeraState chimeraState = ChimeraRegistries.getState(player);
                if (!chimeraState.isEmpty()) {
                    for (BodySlot slot : BodySlot.values()) {
                        GraftEntry entry = chimeraState.get(slot);
                        if (entry != null && VanillaMobPartCache.shouldHidePlayerPart(slot, entry.genome())) {
                            hideVanillaSlot(self, slot);
                        }
                    }
                }
            }
        }

        // 2. Dark Ooze morph transition pose & shudder
        ClientOozeTransition.Sample sample = ClientOozeTransition.sample(state.id, 0);
        if (!sample.active()) {
            return;
        }

        float intensity = sample.poseIntensity();
        if (intensity <= 0.01f) {
            return;
        }

        float t = state.ageInTicks;
        float shudder = (float) Math.sin(t * 1.35f) * 0.12f * intensity;
        float slowPulse = (float) Math.sin(t * 0.65f) * 0.06f * intensity;

        self.body.xRot += 0.30f * intensity + slowPulse;
        self.head.xRot += 0.22f * intensity - shudder * 0.5f;
        self.head.zRot += shudder * 0.6f;

        self.leftArm.xRot += -0.45f * intensity + shudder;
        self.rightArm.xRot += -0.45f * intensity - shudder;
        self.leftArm.zRot += -0.18f * intensity - slowPulse;
        self.rightArm.zRot += 0.18f * intensity + slowPulse;

        self.leftLeg.xRot += 0.12f * intensity;
        self.rightLeg.xRot += -0.08f * intensity;
    }

    private static void hideVanillaSlot(PlayerModel model, BodySlot slot) {
        switch (slot) {
            case HEAD -> {
                model.head.visible = false;
                model.hat.visible = false;
            }
            case TORSO -> {
                model.body.visible = false;
                model.jacket.visible = false;
            }
            case LEFT_ARM -> {
                model.leftArm.visible = false;
                model.leftSleeve.visible = false;
            }
            case RIGHT_ARM -> {
                model.rightArm.visible = false;
                model.rightSleeve.visible = false;
            }
            case LEFT_LEG -> {
                model.leftLeg.visible = false;
                model.leftPants.visible = false;
            }
            case RIGHT_LEG -> {
                model.rightLeg.visible = false;
                model.rightPants.visible = false;
            }
            case TAIL -> {
                // Tail is always additive; nothing hidden on vanilla player model.
            }
        }
    }
}
