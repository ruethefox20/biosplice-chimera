package dev.biosplice.chimera.network;

import dev.biosplice.chimera.ChimeraRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client-to-server Dragon Breath request (B key; server validates Head graft, empty hand and cooldown). */
public record DragonBreathPayload() implements CustomPacketPayload {
    public static final Type<DragonBreathPayload> TYPE = new Type<>(ChimeraRegistries.id("dragon_breath"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DragonBreathPayload> STREAM_CODEC =
            StreamCodec.unit(new DragonBreathPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
