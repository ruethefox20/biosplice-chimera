package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Read access to the (genome x 7-slot) effect table in {@link GenomeDefinitions}.
 *
 * <p>Arms and legs are defined per limb, so matching both sides stacks to full strength while mixing two genomes
 * creates a hybrid.
 */
public final class ChimeraEffects {
    public record Mod(Stat stat, double amount) implements GraftEffect {
        public Holder<Attribute> attribute() {
            return this.stat.attribute();
        }

        public String key() {
            return this.stat.key();
        }

        public AttributeModifier.Operation operation() {
            return this.stat.operation();
        }

        @Override
        public MutableComponent text() {
            return this.stat.text(this.amount);
        }
    }

    private ChimeraEffects() {
    }

    /** False when the mob has no such body part; the slot is then not offered for this genome. */
    public static boolean supports(BodySlot slot, Genome genome) {
        return GenomeDefinitions.get(genome).supports(slot);
    }

    public static List<Mod> modifiers(BodySlot slot, Genome genome) {
        return GenomeDefinitions.get(genome).mods(slot);
    }

    public static boolean has(BodySlot slot, Genome genome, Trait trait) {
        return GenomeDefinitions.get(genome).traits(slot).contains(trait);
    }

    /** Every trait granted by the current grafts. */
    public static Set<Trait> traits(ChimeraState state) {
        EnumSet<Trait> out = EnumSet.noneOf(Trait.class);
        for (Map.Entry<BodySlot, GraftEntry> e : state.grafts().entrySet()) {
            out.addAll(GenomeDefinitions.get(e.getValue().genome()).traits(e.getKey()));
        }
        return out;
    }

    public static Component effectText(BodySlot slot, Genome genome) {
        return GenomeDefinitions.get(genome).text(slot);
    }

    /** Short plain-language description for the station screen and Chimera Field Manual. */
    public static String describe(BodySlot slot, Genome genome) {
        return effectText(slot, genome).getString();
    }
}
