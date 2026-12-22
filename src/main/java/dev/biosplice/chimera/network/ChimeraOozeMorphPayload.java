package dev.biosplice.chimera.network;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.graft.Genome;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.Optional;

/**
 * C2S payload sent when the player selects an absorbed genome (or Human/unmorph via {@code Optional.empty()})
 * from {@code ChimeraOozeMorphScreen}.
 */
public record ChimeraOozeMorphPayload(Optional<Genome> target) implements CustomPacketPayload {
    public static final Type<ChimeraOozeMorphPayload> TYPE = new Type<>(ChimeraRegistries.id("chimera_ooze_morph"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChimeraOozeMorphPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeBoolean(p.target().isPresent());
                        p.target().ifPresent(g -> Genome.STREAM_CODEC.encode(buf, g));
                    },
                    buf -> {
                        boolean present = buf.readBoolean();
                        return new ChimeraOozeMorphPayload(present
                                ? Optional.of(Genome.STREAM_CODEC.decode(buf))
                                : Optional.empty());
                    }
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
