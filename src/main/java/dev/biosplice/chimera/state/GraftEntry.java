package dev.biosplice.chimera.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.biosplice.chimera.graft.Genome;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * One grafted genome bound to a {@link BodySlot}, with optional potency percentage (25..100, default 100).
 * Normal genomes always use 100; decaying {@code dragon_egg_vial} grafts lock their potency at graft time.
 */
public record GraftEntry(Genome genome, long graftedAtTick, int potency) {
    public static final int MIN_POTENCY = 25;
    public static final int MAX_POTENCY = 100;

    public static final Codec<GraftEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Genome.CODEC.fieldOf("genome").forGetter(GraftEntry::genome),
            Codec.LONG.optionalFieldOf("grafted_at_tick", 0L).forGetter(GraftEntry::graftedAtTick),
            Codec.INT.optionalFieldOf("potency", MAX_POTENCY).forGetter(GraftEntry::potency)
    ).apply(instance, GraftEntry::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, GraftEntry> STREAM_CODEC = StreamCodec.of(
            (buf, entry) -> {
                Genome.STREAM_CODEC.encode(buf, entry.genome());
                buf.writeVarLong(entry.graftedAtTick());
                buf.writeVarInt(entry.potency());
            },
            buf -> new GraftEntry(Genome.STREAM_CODEC.decode(buf), buf.readVarLong(), buf.readVarInt())
    );

    public GraftEntry {
        potency = Math.max(MIN_POTENCY, Math.min(MAX_POTENCY, potency));
    }

    public GraftEntry(Genome genome, long graftedAtTick) {
        this(genome, graftedAtTick, MAX_POTENCY);
    }

    public double potencyMultiplier() {
        return this.potency / 100.0;
    }
}
