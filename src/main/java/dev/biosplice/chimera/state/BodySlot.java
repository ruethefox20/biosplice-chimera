package dev.biosplice.chimera.state;

import com.mojang.serialization.Codec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * The 7 anatomical body slots for the Chimera grafting system.
 */
public enum BodySlot implements StringRepresentable {
    HEAD("head", "Head", "Head", "H"),
    TORSO("torso", "Torso", "Torso", "TR"),
    LEFT_ARM("left_arm", "Left Arm", "L.Arm", "LA"),
    RIGHT_ARM("right_arm", "Right Arm", "R.Arm", "RA"),
    LEFT_LEG("left_leg", "Left Leg", "L.Leg", "LL"),
    RIGHT_LEG("right_leg", "Right Leg", "R.Leg", "RL"),
    TAIL("tail", "Tail", "Tail", "T");

    public static final Codec<BodySlot> CODEC = StringRepresentable.fromEnum(BodySlot::values);

    public static final StreamCodec<RegistryFriendlyByteBuf, BodySlot> STREAM_CODEC = StreamCodec.of(
            (buf, slot) -> buf.writeVarInt(slot.ordinal()),
            buf -> {
                int idx = buf.readVarInt();
                BodySlot[] vals = values();
                return (idx >= 0 && idx < vals.length) ? vals[idx] : HEAD;
            }
    );

    private final String serializedName;
    private final String displayName;
    private final String buttonLabel;
    private final String shortCode;

    BodySlot(String serializedName, String displayName, String buttonLabel, String shortCode) {
        this.serializedName = serializedName;
        this.displayName = displayName;
        this.buttonLabel = buttonLabel;
        this.shortCode = shortCode;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public String displayName() {
        return this.displayName;
    }

    public String buttonLabel() {
        return this.buttonLabel;
    }

    public String shortCode() {
        return this.shortCode;
    }

    public boolean isArm() {
        return this == LEFT_ARM || this == RIGHT_ARM;
    }

    public boolean isLeg() {
        return this == LEFT_LEG || this == RIGHT_LEG;
    }

    public static BodySlot byName(String name) {
        if (name == null) {
            return null;
        }
        String norm = name.toLowerCase(Locale.ROOT);
        for (BodySlot slot : values()) {
            if (slot.serializedName.equals(norm)) {
                return slot;
            }
        }
        return null;
    }
}
