package dev.biosplice.chimera.network;

import dev.biosplice.chimera.ChimeraRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Server-to-client Dragon Breath cooldown sync for the HUD: the breath is ready again at level game time
 * {@code readyAtGameTime}; {@code totalTicks} is the full breath + cooldown span (for the bar's fill fraction).
 */
public record DragonBreathCooldownPayload(long readyAtGameTime, int totalTicks) implements CustomPacketPayload {
    public static final Type<DragonBreathCooldownPayload> TYPE = new Type<>(ChimeraRegistries.id("dragon_breath_cooldown"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DragonBreathCooldownPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarLong(p.readyAtGameTime());
                buf.writeVarInt(p.totalTicks());
            },
            buf -> new DragonBreathCooldownPayload(buf.readVarLong(), buf.readVarInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
