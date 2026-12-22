package dev.biosplice.chimera.network;

import dev.biosplice.chimera.ChimeraRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client-to-server request to unequip the active Chimera Equipment slot (triggered by Shift+Right-Click
 * with an empty main hand).
 */
public record ChimeraUnequipPayload() implements CustomPacketPayload {
    public static final Type<ChimeraUnequipPayload> TYPE =
            new Type<>(ChimeraRegistries.id("unequip_equipment"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChimeraUnequipPayload> STREAM_CODEC =
            StreamCodec.unit(new ChimeraUnequipPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
