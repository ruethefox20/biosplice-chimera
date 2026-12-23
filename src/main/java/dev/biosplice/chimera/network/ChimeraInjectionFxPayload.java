package dev.biosplice.chimera.network;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C: play the Graft Needle injection pulse on {@code entityId} (sent to the player and everyone tracking them).
 * Purely visual, in the spirit of {@link ChimeraOozeTransitionPayload}: never touches {@code ChimeraState}.
 */
public record ChimeraInjectionFxPayload(int entityId, BodySlot slot, Genome genome, int durationTicks)
        implements CustomPacketPayload {
    public static final Type<ChimeraInjectionFxPayload> TYPE = new Type<>(ChimeraRegistries.id("injection_fx"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChimeraInjectionFxPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.entityId());
                BodySlot.STREAM_CODEC.encode(buf, p.slot());
                Genome.STREAM_CODEC.encode(buf, p.genome());
                buf.writeVarInt(p.durationTicks());
            },
            buf -> new ChimeraInjectionFxPayload(
                    buf.readVarInt(),
                    BodySlot.STREAM_CODEC.decode(buf),
                    Genome.STREAM_CODEC.decode(buf),
                    buf.readVarInt()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
