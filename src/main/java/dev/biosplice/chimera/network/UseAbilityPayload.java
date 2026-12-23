package dev.biosplice.chimera.network;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.Trait;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client-to-server request to use an active ability (ability key). The server decides whether the player has it. */
public record UseAbilityPayload(Trait ability) implements CustomPacketPayload {
    public static final Type<UseAbilityPayload> TYPE = new Type<>(ChimeraRegistries.id("use_ability"));

    public static final StreamCodec<RegistryFriendlyByteBuf, UseAbilityPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> buf.writeEnum(p.ability()),
            buf -> new UseAbilityPayload(buf.readEnum(Trait.class))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
