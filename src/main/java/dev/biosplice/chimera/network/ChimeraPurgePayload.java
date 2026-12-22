package dev.biosplice.chimera.network;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.state.BodySlot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * C2S payload sent when the player clicks the Purge button in the Chimera Grafting Station.
 */
public record ChimeraPurgePayload(int containerId, BodySlot slot) implements CustomPacketPayload {
    public static final Type<ChimeraPurgePayload> TYPE = new Type<>(ChimeraRegistries.id("chimera_purge"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChimeraPurgePayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.containerId());
                BodySlot.STREAM_CODEC.encode(buf, payload.slot());
            },
            buf -> new ChimeraPurgePayload(
                    buf.readVarInt(),
                    BodySlot.STREAM_CODEC.decode(buf)
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
