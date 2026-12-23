package dev.biosplice.chimera.network;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.state.BodySlot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionHand;

/**
 * C2S: the player confirmed a slot in the Graft Needle picker. The server re-validates the needle in {@code hand}.
 * Self-injection only: there is deliberately no target-entity field.
 */
public record ChimeraNeedleInjectPayload(InteractionHand hand, BodySlot slot) implements CustomPacketPayload {
    public static final Type<ChimeraNeedleInjectPayload> TYPE = new Type<>(ChimeraRegistries.id("needle_inject"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChimeraNeedleInjectPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeBoolean(payload.hand() == InteractionHand.OFF_HAND);
                BodySlot.STREAM_CODEC.encode(buf, payload.slot());
            },
            buf -> new ChimeraNeedleInjectPayload(
                    buf.readBoolean() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND,
                    BodySlot.STREAM_CODEC.decode(buf)
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
