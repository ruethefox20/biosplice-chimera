package dev.biosplice.chimera.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.OozeVariant;
import dev.tocraft.walkers.api.PlayerShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Renders a form-fitting translucent Dark Ooze slime shell over any Walkers-morphed mob
 * belonging to a player with {@code ChimeraState.corruption() > 0}.
 * Registered on all non-Avatar {@code LivingEntityRenderer}s (mirrors BioSplice's {@code MobMorphRigLayer}).
 */
public final class ChimeraMobOozeLayer<S extends LivingEntityRenderState, M extends EntityModel<? super S>>
        extends RenderLayer<S, M> {
    private static final Identifier WHITE_TEXTURE = ChimeraRegistries.id("textures/entity/chimera_attachment.png");

    public ChimeraMobOozeLayer(RenderLayerParent<S, M> parent) {
        super(parent);
    }

    @Override
    public void submit(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int packedLight,
            S state,
            float yRot,
            float xRot
    ) {
        if (state.isInvisible) {
            return;
        }
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }

        Player owner = findMorphedOwner(level, state);
        if (owner == null) {
            return;
        }

        ChimeraState chimeraState = ChimeraRegistries.getState(owner);
        int realCorruption = chimeraState.dominantCorruption();
        OozeVariant dominant = chimeraState.dominantOozeVariant();
        ClientOozeTransition.Sample sample = ClientOozeTransition.sample(owner.getId(), realCorruption, dominant);
        int visualCorruption = sample.visualCorruption();
        if (visualCorruption <= 0) {
            return;
        }

        // Smooth alpha ramp (~35% at 1% corruption -> ~80% at 100%, peaking higher during transition)
        int alpha = Math.max(85, Math.min(230, 82 + (int) Math.round(visualCorruption * 1.18) + sample.bonusAlpha()));
        int argbTint = (alpha << 24) | sample.variant().mobShellRgb();

        // Slightly inflate the mob model around its approximate center so the ooze shell hugs it cleanly
        float inflate = 1.045f;
        float halfH = Math.max(0.25f, state.boundingBoxHeight * 0.5f);

        poseStack.pushPose();
        poseStack.translate(0.0f, 1.5f - halfH, 0.0f);
        poseStack.scale(inflate, inflate, inflate);
        poseStack.translate(0.0f, -(1.5f - halfH), 0.0f);

        collector.submitModel(
                this.getParentModel(),
                state,
                poseStack,
                RenderTypes.entityTranslucent(WHITE_TEXTURE),
                packedLight,
                OverlayTexture.NO_OVERLAY,
                argbTint,
                null,
                0
        );
        poseStack.popPose();
    }

    /**
     * Walkers copies (x, y, z) from the morphed player onto the shape's {@code LivingEntityRenderState}.
     * Match against any morphed player in the client level within a tiny tolerance.
     */
    private static Player findMorphedOwner(Level level, LivingEntityRenderState state) {
        double sx = state.x;
        double sy = state.y;
        double sz = state.z;
        for (Player player : level.players()) {
            if (PlayerShape.getCurrentShape(player) == null) {
                continue;
            }
            double dx = player.getX() - sx;
            double dy = player.getY() - sy;
            double dz = player.getZ() - sz;
            if ((dx * dx + dy * dy + dz * dz) <= 0.16) {
                return player;
            }
        }
        return null;
    }
}
