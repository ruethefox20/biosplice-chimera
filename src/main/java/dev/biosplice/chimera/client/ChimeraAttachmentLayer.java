package dev.biosplice.chimera.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.EquipmentType;
import dev.biosplice.chimera.state.GraftEntry;
import dev.biosplice.chimera.state.OozeVariant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Renders static cosmetic Chimera graft attachments and the progressive translucent Dark Ooze
 * corruption overlay onto any rendered player (local or remote) from the server-synced {@link ChimeraState}.
 */
public final class ChimeraAttachmentLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier WHITE_TEXTURE = ChimeraRegistries.id("textures/entity/chimera_attachment.png");
    private static final float PX = 1.0f / 16.0f;
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    /** Single-threaded render-thread scratch matrix to avoid per-frame allocations. */
    private static final Matrix4f WORK_MAT = new Matrix4f();

    public ChimeraAttachmentLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override
    public void submit(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            AvatarRenderState state,
            float yRot,
            float xRot
    ) {
        if (state.isInvisible || state.isSpectator) {
            return;
        }
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Entity entity = level.getEntity(state.id);
        if (!(entity instanceof Player player)) {
            return;
        }
        if (ChimeraGuard.isSuppressed(player)) {
            return;
        }

        ChimeraState chimeraState = ChimeraRegistries.getState(player);
        OozeVariant dominantVariant = chimeraState.dominantOozeVariant();
        ClientOozeTransition.Sample transition =
                ClientOozeTransition.sample(player.getId(), chimeraState.dominantCorruption(), dominantVariant);
        int visualCorruption = transition.visualCorruption();
        OozeVariant visualVariant = transition.variant();
        if (chimeraState.isEmpty() && visualCorruption <= 0 && ClientNeedleInjection.sample(player.getId()) == null) {
            return;
        }

        PlayerModel model = this.getParentModel();
        float ageInTicks = state.ageInTicks;
        float walkSpeed = Math.max(0.0f, Math.min(1.0f, state.walkAnimationSpeed));
        boolean inWater = state.isInWater;
        boolean airborne = !player.onGround() && !inWater;
        boolean gliding = player.isFallFlying();
        // A worn mob head / Dragon Head covers the head, so the additive Dragon horns would poke through it
        boolean headCovered = isWearingMobHead(player);
        boolean hurt = state.hasRedOverlay;
        // A Figura avatar that hides the vanilla head brings its own, so nothing of ours is drawn on the head
        boolean figuraHidesHead = FiguraCompat.isHeadHiddenByFigura(player);

        // 1. True vanilla mob limb replacements (when cached) + fallback static/animated attachments
        if (!chimeraState.isEmpty()) {
            Map<ChimeraAttachmentGeometry.Anchor, List<ChimeraAttachmentGeometry.Box>> opaqueByAnchor =
                    new EnumMap<>(ChimeraAttachmentGeometry.Anchor.class);
            Map<ChimeraAttachmentGeometry.Anchor, List<ChimeraAttachmentGeometry.Box>> translucentByAnchor =
                    new EnumMap<>(ChimeraAttachmentGeometry.Anchor.class);
            for (BodySlot slot : BodySlot.values()) {
                GraftEntry entry = chimeraState.get(slot);
                if (entry == null) {
                    continue;
                }
                if (slot == BodySlot.HEAD && figuraHidesHead) {
                    continue;
                }
                List<VanillaMobPartCache.ResolvedLimb> mobLimbs = VanillaMobPartCache.getAll(slot, entry.genome());
                if (!mobLimbs.isEmpty()) {
                    for (VanillaMobPartCache.ResolvedLimb mobLimb : mobLimbs) {
                        submitVanillaMobLimb(poseStack, collector, model, slot, entry.genome(), mobLimb,
                                ageInTicks, walkSpeed, inWater, airborne, gliding, hurt, packedLight);
                    }
                } else if (slot == BodySlot.TAIL) {
                    // Fallback tails (Cow, Pig, Llama, Polar Bear, Panda, Frog, Enderman, Dark Ooze, Chicken back fan)
                    List<ChimeraAttachmentGeometry.Box> tailBoxes = ChimeraAttachmentGeometry.boxesFor(slot, entry.genome());
                    if (!tailBoxes.isEmpty()) {
                        submitAnimatedFallbackTail(poseStack, collector, model, entry.genome(), tailBoxes,
                                ageInTicks, walkSpeed, inWater, airborne, packedLight);
                    }
                } else if (slot == BodySlot.HEAD && entry.genome() == Genome.ENDER_DRAGON && headCovered) {
                    // Dragon horns hidden under a worn Dragon Head / mob head
                } else {
                    for (ChimeraAttachmentGeometry.Box box : ChimeraAttachmentGeometry.boxesFor(slot, entry.genome())) {
                        boolean isTranslucent = ((box.argb() >>> 24) & 0xFF) < 0xFF;
                        Map<ChimeraAttachmentGeometry.Anchor, List<ChimeraAttachmentGeometry.Box>> targetMap =
                                isTranslucent ? translucentByAnchor : opaqueByAnchor;
                        targetMap.computeIfAbsent(box.anchor(), k -> new ArrayList<>()).add(box);
                    }
                }
            }
            if (!opaqueByAnchor.isEmpty()) {
                submitBoxMap(poseStack, collector, model, opaqueByAnchor, RenderTypes.entityCutout(WHITE_TEXTURE), packedLight);
            }
            if (!translucentByAnchor.isEmpty()) {
                submitBoxMap(poseStack, collector, model, translucentByAnchor, RenderTypes.entityTranslucent(WHITE_TEXTURE), packedLight);
            }

            // 1b. Dedicated Equipment slot visual (e.g., Saddle over Horse/Donkey/Camel/Pig Torso)
            if (chimeraState.equipped().isPresent() && chimeraState.equipped().get() == EquipmentType.SADDLE) {
                GraftEntry torso = chimeraState.get(BodySlot.TORSO);
                if (torso != null && EquipmentType.SADDLE.isCompatibleWith(torso.genome())) {
                    VanillaMobPartCache.ResolvedLimb saddleLimb = VanillaMobPartCache.getSaddleFor(torso.genome());
                    if (saddleLimb != null) {
                        submitVanillaMobLimb(poseStack, collector, model, BodySlot.TORSO, torso.genome(),
                                saddleLimb, ageInTicks, walkSpeed, inWater, airborne, gliding, false, packedLight);
                    }
                }
            }
        }

        // 2. Progressive translucent Ooze corruption shell (3 stages: 1-30%, 31-65%, 66-100%)
        if (visualCorruption > 0) {
            submitCorruptionShell(poseStack, collector, model, visualCorruption, transition.bonusAlpha(), visualVariant, figuraHidesHead, packedLight);
        }

        // 3. Stage 2-3 ooze-forming target anatomy preview (grows Head + Tail silhouettes out of ooze)
        if (transition.anatomyScale() > 0.02f && transition.targetGenome() != null) {
            submitOozeTargetAnatomy(poseStack, collector, model, transition.targetGenome(),
                    transition.anatomyScale(), visualVariant, figuraHidesHead, packedLight);
        }

        // 4. Graft Needle injection pulse: genome-coloured glow on the injected limb, rippling into the torso
        ClientNeedleInjection.Sample injection = ClientNeedleInjection.sample(player.getId());
        if (injection != null) {
            RenderType glow = RenderTypes.entityTranslucent(WHITE_TEXTURE);
            ModelPart limb = partForSlot(model, injection.slot());
            if (limb != model.head || !figuraHidesHead) {
                submitOozeWavePart(poseStack, collector, glow, limb, injection.slotGlow(), 0, injection.rgb(), packedLight);
            }
            if (limb != model.body) {
                submitOozeWavePart(poseStack, collector, glow, model.body, injection.torsoGlow(), 0, injection.rgb(), packedLight);
            }
        }
    }

    private static ModelPart partForSlot(PlayerModel model, BodySlot slot) {
        return switch (slot) {
            case HEAD -> model.head;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_ARM -> model.rightArm;
            case LEFT_LEG -> model.leftLeg;
            case RIGHT_LEG -> model.rightLeg;
            case TORSO, TAIL -> model.body;
        };
    }

    private static void submitOozeTargetAnatomy(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            PlayerModel model,
            Genome target,
            float scale,
            OozeVariant variant,
            boolean figuraHidesHead,
            int packedLight
    ) {
        RenderType translucent = RenderTypes.entityTranslucent(WHITE_TEXTURE);
        int alpha = Math.max(90, Math.min(235, (int) Math.round(90 + 145 * scale)));
        int oozeAnatomyColor = (alpha << 24) | variant.anatomyRgb();

        Map<ChimeraAttachmentGeometry.Anchor, List<ChimeraAttachmentGeometry.Box>> byAnchor =
                new EnumMap<>(ChimeraAttachmentGeometry.Anchor.class);
        for (BodySlot previewSlot : new BodySlot[]{ BodySlot.HEAD, BodySlot.TAIL }) {
            if (previewSlot == BodySlot.HEAD && figuraHidesHead) {
                continue;
            }
            for (ChimeraAttachmentGeometry.Box box : ChimeraAttachmentGeometry.boxesFor(previewSlot, target)) {
                byAnchor.computeIfAbsent(box.anchor(), k -> new ArrayList<>()).add(box);
            }
        }
        for (Map.Entry<ChimeraAttachmentGeometry.Anchor, List<ChimeraAttachmentGeometry.Box>> e : byAnchor.entrySet()) {
            ModelPart part = resolvePart(model, e.getKey());
            List<ChimeraAttachmentGeometry.Box> boxes = e.getValue();
            poseStack.pushPose();
            part.translateAndRotate(poseStack);
            poseStack.scale(scale, scale, scale);
            collector.submitCustomGeometry(poseStack, translucent, (pose, consumer) -> {
                for (ChimeraAttachmentGeometry.Box box : boxes) {
                    drawBoxPx(pose, consumer, box.minX(), box.minY(), box.minZ(),
                            box.maxX(), box.maxY(), box.maxZ(), oozeAnatomyColor, packedLight);
                }
            });
            poseStack.popPose();
        }
    }

    /**
     * Per-body-part BioSplice-style sweeping ooze wave using {@code submitModelPart} directly on the
     * vanilla {@code PlayerModel} parts (automatically hugs classic &amp; slim skins + limb animations),
     * plus static dripping tendrils at high corruption.
     */
    private static void submitCorruptionShell(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            PlayerModel model,
            int corruption,
            int bonusAlpha,
            OozeVariant variant,
            boolean figuraHidesHead,
            int packedLight
    ) {
        RenderType translucent = RenderTypes.entityTranslucent(WHITE_TEXTURE);
        float p = corruption / 100.0f;
        int shellRgb = variant.shellRgb();

        // Sequential wave progress per body part: legs (0.00..0.35), torso (0.25..0.65), arms (0.35..0.78), head (0.62..1.00)
        submitOozeWavePart(poseStack, collector, translucent, model.leftLeg, waveProgress(p, 0.00f, 0.35f), bonusAlpha, shellRgb, packedLight);
        submitOozeWavePart(poseStack, collector, translucent, model.rightLeg, waveProgress(p, 0.00f, 0.35f), bonusAlpha, shellRgb, packedLight);
        submitOozeWavePart(poseStack, collector, translucent, model.body, waveProgress(p, 0.25f, 0.65f), bonusAlpha, shellRgb, packedLight);
        submitOozeWavePart(poseStack, collector, translucent, model.leftArm, waveProgress(p, 0.35f, 0.78f), bonusAlpha, shellRgb, packedLight);
        submitOozeWavePart(poseStack, collector, translucent, model.rightArm, waveProgress(p, 0.35f, 0.78f), bonusAlpha, shellRgb, packedLight);
        if (!figuraHidesHead) {
            submitOozeWavePart(poseStack, collector, translucent, model.head, waveProgress(p, 0.62f, 1.00f), bonusAlpha, shellRgb, packedLight);
        }

        // Static dripping ooze tendrils once corruption reaches Stage 3 (>= 66%)
        if (corruption >= 66) {
            int dripAlpha = Math.max(120, Math.min(245, 115 + (int) Math.round(corruption * 1.15) + bonusAlpha));
            int oozeDrip = (dripAlpha << 24) | variant.dripRgb();

            if (!figuraHidesHead) {
                poseStack.pushPose();
                model.head.translateAndRotate(poseStack);
                collector.submitCustomGeometry(poseStack, translucent, (pose, consumer) -> {
                    drawBoxPx(pose, consumer, 3.6f, -3.0f, -1.8f, 4.6f, 1.8f, -0.8f, oozeDrip, packedLight);
                    drawBoxPx(pose, consumer, -4.6f, -2.4f, 0.8f, -3.6f, 2.2f, 1.8f, oozeDrip, packedLight);
                });
                poseStack.popPose();
            }

            poseStack.pushPose();
            model.body.translateAndRotate(poseStack);
            collector.submitCustomGeometry(poseStack, translucent, (pose, consumer) -> {
                drawBoxPx(pose, consumer, -2.8f, 1.5f, 2.0f, -1.6f, 9.5f, 3.2f, oozeDrip, packedLight);
                drawBoxPx(pose, consumer, 1.6f, 2.5f, 2.0f, 2.8f, 10.5f, 3.2f, oozeDrip, packedLight);
            });
            poseStack.popPose();
        }
    }

    private static float waveProgress(float overall, float start, float end) {
        if (overall <= start) return 0f;
        if (overall >= end) return 1f;
        return (overall - start) / (end - start);
    }

    private static void submitOozeWavePart(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            RenderType renderType,
            ModelPart part,
            float partProgress,
            int bonusAlpha,
            int shellRgb,
            int packedLight
    ) {
        if (!part.visible || partProgress <= 0.02f) {
            return;
        }
        int alpha = Math.max(45, Math.min(245, (int) Math.round(45 + 165 * partProgress) + bonusAlpha));
        int argbTint = (alpha << 24) | shellRgb;
        float inflate = 1.045f + 0.02f * partProgress;

        poseStack.pushPose();
        // Inflate slightly around the ModelPart's own pivot so the translucent ooze shell hugs the limb cleanly
        float px = part.x * PX;
        float py = part.y * PX;
        float pz = part.z * PX;
        poseStack.translate(px, py, pz);
        poseStack.scale(inflate, inflate, inflate);
        poseStack.translate(-px, -py, -pz);

        collector.submitModelPart(part, poseStack, renderType, packedLight, OverlayTexture.NO_OVERLAY, null, argbTint);
        poseStack.popPose();
    }

    private static void submitBoxMap(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            PlayerModel model,
            Map<ChimeraAttachmentGeometry.Anchor, List<ChimeraAttachmentGeometry.Box>> byAnchor,
            RenderType renderType,
            int packedLight
    ) {
        for (Map.Entry<ChimeraAttachmentGeometry.Anchor, List<ChimeraAttachmentGeometry.Box>> e : byAnchor.entrySet()) {
            ModelPart part = resolvePart(model, e.getKey());
            List<ChimeraAttachmentGeometry.Box> boxes = e.getValue();
            poseStack.pushPose();
            part.translateAndRotate(poseStack);
            collector.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> {
                for (ChimeraAttachmentGeometry.Box box : boxes) {
                    drawBoxPx(pose, consumer, box.minX(), box.minY(), box.minZ(),
                            box.maxX(), box.maxY(), box.maxZ(), box.argb(), packedLight);
                }
            });
            poseStack.popPose();
        }
    }

    private static void submitAnimatedFallbackTail(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            PlayerModel model,
            Genome genome,
            List<ChimeraAttachmentGeometry.Box> boxes,
            float ageInTicks,
            float walkSpeed,
            boolean inWater,
            boolean airborne,
            int packedLight
    ) {
        boolean isTranslucent = ((boxes.get(0).argb() >>> 24) & 0xFF) < 0xFF;
        RenderType renderType = isTranslucent
                ? RenderTypes.entityTranslucent(WHITE_TEXTURE)
                : RenderTypes.entityCutout(WHITE_TEXTURE);
        poseStack.pushPose();
        model.body.translateAndRotate(poseStack);

        // Chicken fallback back-wing fan flaps slightly on jump; all others sway side-to-side from the tail base
        if (genome == Genome.CHICKEN) {
            float freq = airborne ? 0.36f : 0.07f;
            float ampRad = (airborne ? 18.0f : 4.5f) * DEG_TO_RAD;
            float flap = (float) Math.sin(ageInTicks * freq) * ampRad;
            rotateAroundPivotX(poseStack, 0f, 5.0f * PX, 2.0f * PX, flap);
        } else {
            boolean aquaticSwim = inWater && isAquaticTail(genome);
            float freq = aquaticSwim ? 0.30f : (0.08f + 0.16f * walkSpeed);
            float ampRad = (aquaticSwim ? 24.0f : (7.0f + 13.0f * walkSpeed)) * DEG_TO_RAD;
            float yaw = (float) Math.sin(ageInTicks * freq) * ampRad;
            rotateAroundPivotY(poseStack, 0f, 10.0f * PX, 2.0f * PX, yaw);
        }

        collector.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> {
            for (ChimeraAttachmentGeometry.Box box : boxes) {
                drawBoxPx(pose, consumer, box.minX(), box.minY(), box.minZ(),
                        box.maxX(), box.maxY(), box.maxZ(), box.argb(), packedLight);
            }
        });
        poseStack.popPose();
    }

    private static void submitVanillaMobLimb(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            PlayerModel model,
            BodySlot slot,
            Genome genome,
            VanillaMobPartCache.ResolvedLimb limb,
            float ageInTicks,
            float walkSpeed,
            boolean inWater,
            boolean airborne,
            boolean gliding,
            boolean hurt,
            int packedLight
    ) {
        ModelPart anchor = switch (slot) {
            case HEAD -> model.head;
            case TORSO, TAIL -> model.body;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_ARM -> model.rightArm;
            case LEFT_LEG -> model.leftLeg;
            case RIGHT_LEG -> model.rightLeg;
        };
        boolean isSlime = (genome == Genome.SLIME);
        RenderType renderType = isSlime || limb.isTranslucent()
                ? RenderTypes.entityTranslucent(limb.texture())
                : RenderTypes.entityCutout(limb.texture());
        // Slime inner core (Head/Torso) stays slightly denser (~83% alpha) so eyes/mouth read clearly inside the ~59% outer jelly
        int tint = isSlime ? (limb.hidePlayerPart() ? 0xD4FFFFFF : 0x96FFFFFF) : limb.tint();

        int light = genome == Genome.GLOW_SQUID ? LightCoordsUtil.FULL_BRIGHT : packedLight;

        poseStack.pushPose();
        anchor.translateAndRotate(poseStack);

        if (isSlime) {
            // Subtle volume-preserving jelly wobble centered on the attachment's target point
            float phase = ageInTicks * 0.14f + slot.ordinal() * 1.15f;
            float wobble = (float) Math.sin(phase) * 0.045f;
            float tx = limb.targetX() * PX;
            float ty = limb.targetY() * PX;
            float tz = limb.targetZ() * PX;
            poseStack.translate(tx, ty, tz);
            poseStack.scale(1.0f + wobble, 1.0f - wobble, 1.0f + wobble);
            poseStack.translate(-tx, -ty, -tz);
        } else {
            applySecondaryPoseAnim(poseStack, genome, limb, ageInTicks, walkSpeed, inWater, airborne, gliding);
        }

        limb.applyTransform(poseStack);

        // Ear-child rigs (Fox, Rabbit, Horse, Donkey, Camel, Bat, Armadillo): twitch ears independently & restore
        if (limb.animKind() == VanillaMobPartCache.AnimKind.EAR_HEAD) {
            ModelPart le = limb.leftEar();
            ModelPart re = limb.rightEar();
            float lZ = (le != null) ? le.zRot : 0f;
            float lX = (le != null) ? le.xRot : 0f;
            float rZ = (re != null) ? re.zRot : 0f;
            float rX = (re != null) ? re.xRot : 0f;
            float leftTwitch = earTwitchWave(ageInTicks, 0.0f);
            float rightTwitch = earTwitchWave(ageInTicks, 37.0f);
            float perkX = hurt ? -0.30f : 0.0f;
            float perkZ = hurt ? 0.14f : 0.0f;
            if (le != null) {
                le.zRot = lZ + leftTwitch + perkZ;
                le.xRot = lX + perkX;
            }
            if (re != null) {
                re.zRot = rZ - rightTwitch - perkZ;
                re.xRot = rX + perkX;
            }
            try {
                collector.submitModelPart(
                        limb.part(), poseStack, renderType, light, OverlayTexture.NO_OVERLAY, null, tint);
            } finally {
                if (le != null) {
                    le.zRot = lZ;
                    le.xRot = lX;
                }
                if (re != null) {
                    re.zRot = rZ;
                    re.xRot = rX;
                }
            }
        } else {
            collector.submitModelPart(
                    limb.part(), poseStack, renderType, light, OverlayTexture.NO_OVERLAY, null, tint);
        }
        poseStack.popPose();
    }

    private static void applySecondaryPoseAnim(
            PoseStack poseStack,
            Genome genome,
            VanillaMobPartCache.ResolvedLimb limb,
            float ageInTicks,
            float walkSpeed,
            boolean inWater,
            boolean airborne,
            boolean gliding
    ) {
        switch (limb.animKind()) {
            case TAIL -> {
                boolean aquaticSwim = inWater && isAquaticTail(genome);
                float freq = aquaticSwim ? 0.30f : (0.08f + 0.16f * walkSpeed);
                float ampRad = (aquaticSwim ? 24.0f : (7.0f + 13.0f * walkSpeed)) * DEG_TO_RAD;
                float yaw = (float) Math.sin(ageInTicks * freq) * ampRad;
                rotateAroundPivotY(poseStack, 0f, limb.targetY() * PX, 2.0f * PX, yaw);
            }
            case TAIL_CHAIN -> {
                // Dragon 4-segment whip wave: each segment lags behind the previous by 0.75 rad
                int idx = limb.chainIndex();
                float freq = 0.09f + 0.14f * walkSpeed;
                float wave = (float) Math.sin(ageInTicks * freq - idx * 0.75f);
                float lateralPx = wave * (0.45f * idx);
                float yawRad = wave * (5.0f + 4.0f * idx) * DEG_TO_RAD;
                poseStack.translate(lateralPx * PX, 0f, 0f);
                rotateAroundPivotY(poseStack, 0f, limb.targetY() * PX, Math.max(2.0f, limb.targetZ() - 1.5f) * PX, yawRad);
            }
            case WING_LEFT, WING_RIGHT -> {
                float dir = (limb.animKind() == VanillaMobPartCache.AnimKind.WING_LEFT) ? 1.0f : -1.0f;
                if (gliding) {
                    // Dragon-wing glide: wings locked fully spread (un-swept ~30 deg) with a slow, small soar ripple
                    float spread = (30.0f + (float) Math.sin(ageInTicks * 0.12f) * 2.5f) * DEG_TO_RAD * dir;
                    rotateAroundPivotY(poseStack, dir * 2.5f * PX, limb.targetY() * PX, 2.0f * PX, spread);
                    return;
                }
                float freq = airborne ? 0.38f : 0.07f;
                float ampRad = (airborne ? 26.0f : 6.0f) * DEG_TO_RAD;
                float flap = (float) Math.sin(ageInTicks * freq) * ampRad * dir;
                rotateAroundPivotY(poseStack, dir * 2.5f * PX, limb.targetY() * PX, 2.0f * PX, flap);
            }
            default -> {
                // NONE / EAR_HEAD (handled directly on child ModelParts)
            }
        }
    }

    private static boolean isWearingMobHead(Player player) {
        ItemStack worn = player.getItemBySlot(EquipmentSlot.HEAD);
        return !worn.isEmpty() && worn.getItem() instanceof BlockItem blockItem
                && blockItem.getBlock() instanceof AbstractSkullBlock;
    }

    /** Crisp ~0.4s periodic ear flick every ~3.75s (75 ticks), zero allocations. */
    private static float earTwitchWave(float ageInTicks, float offsetTicks) {
        float cycle = (ageInTicks + offsetTicks) % 75.0f;
        if (cycle < 0f || cycle >= 8.0f) {
            return 0f;
        }
        return (float) Math.sin((cycle / 8.0f) * Math.PI) * 0.16f;
    }

    private static boolean isAquaticTail(Genome genome) {
        return genome.category() == Genome.Category.SWIMMER
                || genome == Genome.GUARDIAN
                || genome == Genome.ELDER_GUARDIAN;
    }

    private static void rotateAroundPivotY(PoseStack poseStack, float px, float py, float pz, float radY) {
        poseStack.translate(px, py, pz);
        WORK_MAT.identity().rotateY(radY);
        poseStack.mulPose(WORK_MAT);
        poseStack.translate(-px, -py, -pz);
    }

    private static void rotateAroundPivotX(PoseStack poseStack, float px, float py, float pz, float radX) {
        poseStack.translate(px, py, pz);
        WORK_MAT.identity().rotateX(radX);
        poseStack.mulPose(WORK_MAT);
        poseStack.translate(-px, -py, -pz);
    }

    private static ModelPart resolvePart(PlayerModel model, ChimeraAttachmentGeometry.Anchor anchor) {
        return switch (anchor) {
            case HEAD -> model.head;
            case BODY -> model.body;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_ARM -> model.rightArm;
            case LEFT_LEG -> model.leftLeg;
            case RIGHT_LEG -> model.rightLeg;
        };
    }

    private static void drawBoxPx(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ,
            int argb,
            int packedLight
    ) {
        float x0 = minX * PX;
        float y0 = minY * PX;
        float z0 = minZ * PX;
        float x1 = maxX * PX;
        float y1 = maxY * PX;
        float z1 = maxZ * PX;

        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;

        // +Z (back)
        quad(pose, consumer, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a, packedLight, 0, 0, 1);
        // -Z (front)
        quad(pose, consumer, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, a, packedLight, 0, 0, -1);
        // +X (left)
        quad(pose, consumer, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, a, packedLight, 1, 0, 0);
        // -X (right)
        quad(pose, consumer, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a, packedLight, -1, 0, 0);
        // -Y (top)
        quad(pose, consumer, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, a, packedLight, 0, -1, 0);
        // +Y (bottom)
        quad(pose, consumer, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, a, packedLight, 0, 1, 0);
    }

    private static void quad(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            int r, int g, int b, int a,
            int light,
            float nx, float ny, float nz
    ) {
        vertex(pose, consumer, x0, y0, z0, r, g, b, a, 0f, 0f, light, nx, ny, nz);
        vertex(pose, consumer, x1, y1, z1, r, g, b, a, 1f, 0f, light, nx, ny, nz);
        vertex(pose, consumer, x2, y2, z2, r, g, b, a, 1f, 1f, light, nx, ny, nz);
        vertex(pose, consumer, x3, y3, z3, r, g, b, a, 0f, 1f, light, nx, ny, nz);
    }

    private static void vertex(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            float x, float y, float z,
            int r, int g, int b, int a,
            float u, float v,
            int light,
            float nx, float ny, float nz
    ) {
        consumer.addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
