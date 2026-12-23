package dev.biosplice.chimera.network;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.Trait;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server-to-client cooldown of an active ability, for the HUD: it is ready again at level game time
 * {@code readyAtGameTime}; {@code totalTicks} is the full span (for the bar's fill fraction).
 */
public record AbilityCooldownPayload(Trait ability, long readyAtGameTime, int totalTicks) implements CustomPacketPayload {
    public static final Type<AbilityCooldownPayload> TYPE = new Type<>(ChimeraRegistries.id("ability_cooldown"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AbilityCooldownPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeEnum(p.ability());
                buf.writeVarLong(p.readyAtGameTime());
                buf.writeVarInt(p.totalTicks());
            },
            buf -> new AbilityCooldownPayload(buf.readEnum(Trait.class), buf.readVarLong(), buf.readVarInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
