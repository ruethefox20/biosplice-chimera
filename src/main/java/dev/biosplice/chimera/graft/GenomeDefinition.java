package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.state.BodySlot;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What one {@link Genome} does in each body row, plus its accent colour for fallback shapes. Rows that are not defined
 * are not offered: the mob has no such part, so Station and Graft Needle refuse that slot.
 *
 * <p>Arm and leg values are <b>per limb</b>; grafting both sides doubles them.
 */
public final class GenomeDefinition {
    public enum Row {
        HEAD, TORSO, ARM, LEG, TAIL;

        public static Row of(BodySlot slot) {
            return switch (slot) {
                case HEAD -> HEAD;
                case TORSO -> TORSO;
                case LEFT_ARM, RIGHT_ARM -> ARM;
                case LEFT_LEG, RIGHT_LEG -> LEG;
                case TAIL -> TAIL;
            };
        }
    }

    /** @param text hand-written effect text, or {@code null} to build it from {@code effects} */
    private record Part(String text, List<GraftEffect> effects, List<ChimeraEffects.Mod> mods, List<Trait> traits) {
        static Part of(String text, GraftEffect... effects) {
            List<GraftEffect> all = List.of(effects);
            return new Part(text, all,
                    all.stream().filter(ChimeraEffects.Mod.class::isInstance).map(ChimeraEffects.Mod.class::cast).toList(),
                    all.stream().filter(Trait.class::isInstance).map(Trait.class::cast).toList());
        }
    }

    private final int accent;
    private final Map<Row, Part> parts;

    private GenomeDefinition(int accent, Map<Row, Part> parts) {
        this.accent = accent;
        this.parts = Collections.unmodifiableMap(parts);
    }

    public int accent() {
        return this.accent;
    }

    public boolean supports(BodySlot slot) {
        return this.parts.containsKey(Row.of(slot));
    }

    public List<ChimeraEffects.Mod> mods(BodySlot slot) {
        Part part = this.parts.get(Row.of(slot));
        return part != null ? part.mods : List.of();
    }

    public List<Trait> traits(BodySlot slot) {
        Part part = this.parts.get(Row.of(slot));
        return part != null ? part.traits : List.of();
    }

    public Component text(BodySlot slot) {
        Row row = Row.of(slot);
        Part part = this.parts.get(row);
        if (part == null) {
            return Component.translatableWithFallback("effect.biosplice_chimera.no_such_part", "No such body part");
        }
        if (part.text != null) {
            return Component.literal(part.text);
        }
        MutableComponent joined = Component.empty();
        for (int i = 0; i < part.effects.size(); i++) {
            joined.append(i > 0 ? ", " : "").append(part.effects.get(i).text());
        }
        return switch (row) {
            case ARM -> Component.translatableWithFallback("effect.biosplice_chimera.per_arm", "%s (per arm)", joined);
            case LEG -> Component.translatableWithFallback("effect.biosplice_chimera.per_leg", "%s (per leg)", joined);
            default -> joined;
        };
    }

    static Builder builder(int accent) {
        return new Builder(accent);
    }

    /** Each row takes its effects in display order. Pass text only to override the generated wording. */
    static final class Builder {
        private final int accent;
        private final Map<Row, Part> parts = new EnumMap<>(Row.class);

        private Builder(int accent) {
            this.accent = accent;
        }

        Builder head(String text, GraftEffect... effects) {
            return row(Row.HEAD, text, effects);
        }

        Builder torso(String text, GraftEffect... effects) {
            return row(Row.TORSO, text, effects);
        }

        Builder arm(String text, GraftEffect... effects) {
            return row(Row.ARM, text, effects);
        }

        Builder leg(String text, GraftEffect... effects) {
            return row(Row.LEG, text, effects);
        }

        Builder tail(String text, GraftEffect... effects) {
            return row(Row.TAIL, text, effects);
        }

        Builder row(Row row, String text, GraftEffect... effects) {
            this.parts.put(row, Part.of(text, effects));
            return this;
        }

        Builder row(Row row, GraftEffect... effects) {
            return row(row, null, effects);
        }

        GenomeDefinition build() {
            return new GenomeDefinition(this.accent, this.parts);
        }
    }
}
