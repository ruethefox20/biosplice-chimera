package dev.biosplice.chimera.network;

import dev.biosplice.chimera.ChimeraRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client-to-server sprint-jump takeoff request for Ender Dragon Torso wings (server validates and launches). */
public record DragonTakeoffPayload() implements CustomPacketPayload {
    public static final Type<DragonTakeoffPayload> TYPE = new Type<>(ChimeraRegistries.id("dragon_takeoff"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DragonTakeoffPayload> STREAM_CODEC =
            StreamCodec.unit(new DragonTakeoffPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
