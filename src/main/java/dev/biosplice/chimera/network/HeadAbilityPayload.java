package dev.biosplice.chimera.network;

import dev.biosplice.chimera.ChimeraRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client-to-server request to use the Head graft's active ability (B key). Carries nothing: which ability it is and
 * whether it may be used now is decided by the server.
 */
public record HeadAbilityPayload() implements CustomPacketPayload {
    public static final Type<HeadAbilityPayload> TYPE = new Type<>(ChimeraRegistries.id("head_ability"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HeadAbilityPayload> STREAM_CODEC =
            StreamCodec.unit(new HeadAbilityPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
