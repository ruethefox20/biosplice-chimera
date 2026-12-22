package dev.biosplice.chimera.network;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.OozeVariant;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.Optional;

/**
 * S2C payload notifying nearby clients to play the 3-stage Ooze transition pulse
 * (engulfing + growing ooze target anatomy before morph, or receding back to actual Corruption % after unmorph).
 */
public record ChimeraOozeTransitionPayload(
        int entityId,
        boolean receding,
        int durationTicks,
        Optional<Genome> target,
        OozeVariant variant
) implements CustomPacketPayload {
    public static final Type<ChimeraOozeTransitionPayload> TYPE =
            new Type<>(ChimeraRegistries.id("chimera_ooze_transition"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChimeraOozeTransitionPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeVarInt(p.entityId());
                        buf.writeBoolean(p.receding());
                        buf.writeVarInt(p.durationTicks());
                        buf.writeBoolean(p.target().isPresent());
                        p.target().ifPresent(g -> Genome.STREAM_CODEC.encode(buf, g));
                        OozeVariant.STREAM_CODEC.encode(buf, p.variant());
                    },
                    buf -> {
                        int entityId = buf.readVarInt();
                        boolean receding = buf.readBoolean();
                        int durationTicks = buf.readVarInt();
                        boolean hasTarget = buf.readBoolean();
                        Optional<Genome> target = hasTarget
                                ? Optional.of(Genome.STREAM_CODEC.decode(buf))
                                : Optional.empty();
                        OozeVariant variant = OozeVariant.STREAM_CODEC.decode(buf);
                        return new ChimeraOozeTransitionPayload(entityId, receding, durationTicks, target, variant);
                    }
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
