package dev.biosplice.chimera.state;

import com.mojang.serialization.Codec;
import dev.biosplice.chimera.graft.Genome;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.StringRepresentable;

/**
 * Visual, audio, and metadata theme for each permanent Ooze corruption curse variant.
 * Mechanically identical; tracked independently on {@link ChimeraState}.
 */
public enum OozeVariant implements StringRepresentable {
    DARK(
            "dark",
            "Dark Ooze",
            "CORRUPTION",
            0x240C38,
            0x260C3D,
            0x4E167A,
            0x3D1266,
            0xFFA855F7,
            0xFF1F102E,
            0xFF7B2CBF,
            0xFF3B1557,
            ChatFormatting.DARK_PURPLE,
            ChatFormatting.LIGHT_PURPLE,
            ParticleTypes.PORTAL,
            ParticleTypes.SQUID_INK,
            ParticleTypes.ITEM_SLIME
    ),
    WHITE(
            "white",
            "White Ooze",
            "WHITE CORR",
            0xE8ECF4,
            0xE4E9F2,
            0xD5DCE8,
            0xF2F5FA,
            0xFFE8F0FF,
            0xFF282E3A,
            0xFFDCE6F7,
            0xFF343D4D,
            ChatFormatting.WHITE,
            ChatFormatting.AQUA,
            ParticleTypes.END_ROD,
            ParticleTypes.CLOUD,
            ParticleTypes.SNOWFLAKE
    );

    public static final Codec<OozeVariant> CODEC = StringRepresentable.fromEnum(OozeVariant::values);

    public static final StreamCodec<RegistryFriendlyByteBuf, OozeVariant> STREAM_CODEC = StreamCodec.of(
            (buf, v) -> buf.writeVarInt(v.ordinal()),
            buf -> {
                int idx = buf.readVarInt();
                OozeVariant[] vals = values();
                return (idx >= 0 && idx < vals.length) ? vals[idx] : DARK;
            }
    );

    private final String serializedName;
    private final String displayName;
    private final String hudLabel;
    private final int shellRgb;
    private final int mobShellRgb;
    private final int dripRgb;
    private final int anatomyRgb;
    private final int uiAccent;
    private final int hudBarBg;
    private final int hudBarFill;
    private final int uiButtonFill;
    private final ChatFormatting chatPrimary;
    private final ChatFormatting chatSecondary;
    private final SimpleParticleType primaryParticle;
    private final SimpleParticleType secondaryParticle;
    private final SimpleParticleType stage2Particle;

    OozeVariant(
            String serializedName,
            String displayName,
            String hudLabel,
            int shellRgb,
            int mobShellRgb,
            int dripRgb,
            int anatomyRgb,
            int uiAccent,
            int hudBarBg,
            int hudBarFill,
            int uiButtonFill,
            ChatFormatting chatPrimary,
            ChatFormatting chatSecondary,
            SimpleParticleType primaryParticle,
            SimpleParticleType secondaryParticle,
            SimpleParticleType stage2Particle
    ) {
        this.serializedName = serializedName;
        this.displayName = displayName;
        this.hudLabel = hudLabel;
        this.shellRgb = shellRgb;
        this.mobShellRgb = mobShellRgb;
        this.dripRgb = dripRgb;
        this.anatomyRgb = anatomyRgb;
        this.uiAccent = uiAccent;
        this.hudBarBg = hudBarBg;
        this.hudBarFill = hudBarFill;
        this.uiButtonFill = uiButtonFill;
        this.chatPrimary = chatPrimary;
        this.chatSecondary = chatSecondary;
        this.primaryParticle = primaryParticle;
        this.secondaryParticle = secondaryParticle;
        this.stage2Particle = stage2Particle;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public String displayName() {
        return this.displayName;
    }

    public String hudLabel() {
        return this.hudLabel;
    }

    public int shellRgb() {
        return this.shellRgb;
    }

    public int mobShellRgb() {
        return this.mobShellRgb;
    }

    public int dripRgb() {
        return this.dripRgb;
    }

    public int anatomyRgb() {
        return this.anatomyRgb;
    }

    public int uiAccent() {
        return this.uiAccent;
    }

    public int hudBarBg() {
        return this.hudBarBg;
    }

    public int hudBarFill() {
        return this.hudBarFill;
    }

    public int uiButtonFill() {
        return this.uiButtonFill;
    }

    public ChatFormatting chatPrimary() {
        return this.chatPrimary;
    }

    public ChatFormatting chatSecondary() {
        return this.chatSecondary;
    }

    public SimpleParticleType primaryParticle() {
        return this.primaryParticle;
    }

    public SimpleParticleType secondaryParticle() {
        return this.secondaryParticle;
    }

    public SimpleParticleType stage2Particle() {
        return this.stage2Particle;
    }

    public Genome overwriteGenome() {
        return this == WHITE ? Genome.WHITE_OOZE : Genome.DARK_OOZE;
    }

    public float squishPitch(boolean receding) {
        if (this == WHITE) {
            return receding ? 1.25f : 1.05f;
        }
        return receding ? 0.90f : 0.65f;
    }

    public SoundEvent secondarySound() {
        return this == WHITE ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.HONEY_BLOCK_SLIDE;
    }

    public float secondarySoundPitch(boolean receding) {
        if (this == WHITE) {
            return receding ? 0.90f : 0.70f;
        }
        return receding ? 0.85f : 0.60f;
    }
}
