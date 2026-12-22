package dev.biosplice.chimera.state;

import com.mojang.serialization.Codec;
import dev.biosplice.chimera.graft.Genome;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Custom equipment items attachable to the dedicated Chimera Equipment slot when a compatible
 * Torso genome is active.
 */
public enum EquipmentType implements StringRepresentable {
    SADDLE("saddle", "Saddle", Items.SADDLE);

    public static final Codec<EquipmentType> CODEC = StringRepresentable.fromEnum(EquipmentType::values);

    public static final StreamCodec<RegistryFriendlyByteBuf, EquipmentType> STREAM_CODEC = StreamCodec.of(
            (buf, type) -> buf.writeVarInt(type.ordinal()),
            buf -> {
                int idx = buf.readVarInt();
                EquipmentType[] vals = values();
                return (idx >= 0 && idx < vals.length) ? vals[idx] : SADDLE;
            }
    );

    private final String serializedName;
    private final String displayName;
    private final Item item;

    EquipmentType(String serializedName, String displayName, Item item) {
        this.serializedName = serializedName;
        this.displayName = displayName;
        this.item = item;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public String displayName() {
        return this.displayName;
    }

    public Item item() {
        return this.item;
    }

    /** True if the active Torso genome satisfies this equipment's prerequisite. */
    public boolean isCompatibleWith(Genome torsoGenome) {
        if (torsoGenome == null) {
            return false;
        }
        return switch (this) {
            case SADDLE -> torsoGenome == Genome.HORSE
                    || torsoGenome == Genome.DONKEY
                    || torsoGenome == Genome.CAMEL
                    || torsoGenome == Genome.PIG;
        };
    }
}
