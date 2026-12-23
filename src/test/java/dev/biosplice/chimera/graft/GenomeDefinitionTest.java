package dev.biosplice.chimera.graft;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.biosplice.chimera.client.ChimeraAttachmentGeometry;
import dev.biosplice.chimera.state.BodySlot;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rules every genome definition must follow, generated effect text, and lang coverage. */
class GenomeDefinitionTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void textIsBuiltFromTheEffects() {
        GenomeDefinition d = GenomeDefinition.builder(0)
                .row(GenomeDefinition.Row.HEAD, Trait.NIGHT_VISION, Stat.MAX_HEALTH.of(-2.0))
                .row(GenomeDefinition.Row.TORSO, Stat.MAX_HEALTH.of(5.0), Stat.MOVE_SPEED.of(-0.075), Stat.ATTACK_DAMAGE_PERCENT.of(-0.05))
                .row(GenomeDefinition.Row.ARM, Stat.ATTACK_DAMAGE.of(0.75), Stat.ATTACK_SPEED.of(-0.04))
                .row(GenomeDefinition.Row.LEG, Stat.JUMP.of(0.06), Stat.STEP_HEIGHT.of(0.2))
                .build();
        assertEquals("Night Vision, -1 heart", d.text(BodySlot.HEAD).getString());
        assertEquals("+2.5 hearts, -7.5% speed, -5% melee dmg", d.text(BodySlot.TORSO).getString());
        assertEquals("+0.75 melee dmg, -4% atk speed (per arm)", d.text(BodySlot.LEFT_ARM).getString());
        assertEquals("+14% jump power, +0.2 step height (per leg)", d.text(BodySlot.RIGHT_LEG).getString());
    }

    @Test
    void undefinedRowIsUnsupportedAndEmpty() {
        GenomeDefinition d = GenomeDefinition.builder(0).row(GenomeDefinition.Row.HEAD, Stat.ARMOR.of(1.0)).build();
        assertTrue(d.supports(BodySlot.HEAD));
        assertFalse(d.supports(BodySlot.TAIL));
        assertTrue(d.mods(BodySlot.TAIL).isEmpty());
        assertTrue(d.traits(BodySlot.TAIL).isEmpty());
        assertEquals("No such body part", d.text(BodySlot.TAIL).getString());
    }

    @Test
    void originalGenomesSupportEverySlot() {
        for (Genome g : List.of(Genome.values()).subList(0, 34)) {
            for (BodySlot slot : BodySlot.values()) {
                assertTrue(ChimeraEffects.supports(slot, g), g + " " + slot);
            }
        }
    }

    @Test
    void everyDefinitionIsComplete() {
        for (Genome g : Genome.values()) {
            GenomeDefinition d = GenomeDefinitions.get(g);
            assertNotNull(d, g.name());
            for (BodySlot slot : BodySlot.values()) {
                assertFalse(d.text(slot).getString().isBlank(), g + " " + slot);
                // Two mods with one key in one slot would share a modifier id and overwrite each other
                List<String> keys = d.mods(slot).stream().map(ChimeraEffects.Mod::key).toList();
                assertEquals(keys.size(), new HashSet<>(keys).size(), "duplicate stat on " + g + " " + slot);
                assertFalse(ChimeraAttachmentGeometry.boxesFor(slot, g).isEmpty(), "no fallback shape: " + g + " " + slot);
            }
        }
    }

    @Test
    void humanoidsHaveNoTail() {
        for (Genome g : List.of(Genome.ZOMBIE, Genome.HUSK, Genome.DROWNED, Genome.ZOMBIE_VILLAGER, Genome.ZOMBIFIED_PIGLIN, Genome.GIANT,
                Genome.SKELETON, Genome.STRAY, Genome.BOGGED, Genome.PARCHED, Genome.WITHER_SKELETON,
                Genome.VILLAGER, Genome.WANDERING_TRADER, Genome.WITCH, Genome.PILLAGER, Genome.VINDICATOR, Genome.EVOKER, Genome.ILLUSIONER,
                Genome.PIGLIN, Genome.PIGLIN_BRUTE, Genome.HOGLIN, Genome.ZOGLIN, Genome.RAVAGER, Genome.SNIFFER,
                Genome.IRON_GOLEM, Genome.COPPER_GOLEM, Genome.CREEPER, Genome.CREAKING, Genome.WARDEN)) {
            for (BodySlot slot : BodySlot.values()) {
                assertEquals(slot != BodySlot.TAIL, ChimeraEffects.supports(slot, g), g + " " + slot);
            }
        }
        assertFalse(Genome.GIANT.isWalkersMorphable());
        assertTrue(Genome.ZOMBIE.isWalkersMorphable());
        assertFalse(Genome.WITHER.isWalkersMorphable());
        assertFalse(Genome.WARDEN.isWalkersMorphable());
    }

    @Test
    void newGenomesHaveABenefitAndADrawbackInEverySlot() {
        for (Genome g : List.of(Genome.values()).subList(34, Genome.values().length)) {
            for (BodySlot slot : BodySlot.values()) {
                if (!ChimeraEffects.supports(slot, g)) {
                    continue;
                }
                List<ChimeraEffects.Mod> mods = ChimeraEffects.modifiers(slot, g);
                List<Trait> traits = GenomeDefinitions.get(g).traits(slot);
                boolean drawback = traits.stream().anyMatch(Trait::isDrawback) || mods.stream().anyMatch(m -> isHarmful(m));
                boolean benefit = traits.stream().anyMatch(t -> !t.isDrawback()) || mods.stream().anyMatch(m -> !isHarmful(m));
                assertTrue(benefit, "no benefit: " + g + " " + slot);
                assertTrue(drawback, "no drawback: " + g + " " + slot);
                // Penalties on these do nothing: the player already has the minimum
                assertFalse(mods.stream().anyMatch(m -> m.amount() < 0 && List.of(Stat.ARMOR, Stat.TOUGHNESS, Stat.OXYGEN, Stat.SWIM)
                        .contains(m.stat())), "drawback without effect: " + g + " " + slot);
            }
        }
    }

    /** For fall damage, burn time, gravity and damage taken a higher value is worse for the player. */
    private static boolean isHarmful(ChimeraEffects.Mod mod) {
        boolean lowerIsBetter = List.of(Stat.FALL_DAMAGE, Stat.BURN_TIME, Stat.GRAVITY, Stat.PROJECTILE_DAMAGE, Stat.MAGIC_DAMAGE, Stat.BODY_SIZE, Stat.EXPLOSION_DAMAGE, Stat.STILL_DAMAGE).contains(mod.stat());
        return lowerIsBetter == mod.amount() > 0;
    }

    @Test
    void newGenomesUseOnlyTranslatableText() {
        for (Genome g : List.of(Genome.values()).subList(34, Genome.values().length)) {
            for (BodySlot slot : BodySlot.values()) {
                assertNoLiteralWords(ChimeraEffects.effectText(slot, g), g + " " + slot);
            }
        }
        assertEquals("poison on hit, -0.25 melee dmg (per arm)", ChimeraEffects.describe(BodySlot.LEFT_ARM, Genome.CAVE_SPIDER));
        assertEquals("wall climb with both legs, -0.5 heart (per leg)", ChimeraEffects.describe(BodySlot.LEFT_LEG, Genome.CAVE_SPIDER));
        assertEquals("undead ignore you, burns in sunlight without a helmet", ChimeraEffects.describe(BodySlot.HEAD, Genome.ZOMBIE));
        assertEquals("ink burst when hurt, -4% speed on land", ChimeraEffects.describe(BodySlot.TORSO, Genome.GLOW_SQUID));
    }

    /** Vanilla ignores a melee hit without damage, so on-hit effects would silently stop working with bare hands. */
    @Test
    void noPairOfArmsTakesAwayAllUnarmedDamage() {
        for (Genome left : Genome.values()) {
            for (Genome right : Genome.values()) {
                double damage = 1.0;
                for (Genome g : List.of(left, right)) {
                    damage += ChimeraEffects.modifiers(BodySlot.LEFT_ARM, g).stream().filter(m -> m.stat() == Stat.ATTACK_DAMAGE)
                            .mapToDouble(ChimeraEffects.Mod::amount).sum();
                }
                assertTrue(damage > 0.0, left + " + " + right + " arms leave no unarmed damage");
            }
        }
    }

    private static void assertNoLiteralWords(Component c, String where) {
        if (c.getContents() instanceof PlainTextContents literal) {
            assertFalse(literal.text().chars().anyMatch(Character::isLetter), where + ": " + literal.text());
        } else if (c.getContents() instanceof TranslatableContents t) {
            for (Object arg : t.getArgs()) {
                if (arg instanceof Component inner) {
                    assertNoLiteralWords(inner, where);
                }
            }
        }
        c.getSiblings().forEach(s -> assertNoLiteralWords(s, where));
    }

    @Test
    void shortTagsAreUnique() {
        assertEquals(Genome.values().length, java.util.Arrays.stream(Genome.values()).map(Genome::shortTag).distinct().count());
    }

    @Test
    void langFileMatchesTheEnglishFallbacks() throws Exception {
        JsonObject lang;
        try (InputStreamReader in = new InputStreamReader(Objects.requireNonNull(
                Genome.class.getResourceAsStream("/assets/biosplice_chimera/lang/en_us.json")), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        List<Component> texts = new ArrayList<>();
        for (Genome g : Genome.values()) {
            texts.add(g.label());
        }
        for (Trait t : Trait.values()) {
            texts.add(t.text());
        }
        for (Stat s : Stat.values()) {
            texts.add(s.text(5.0));
        }
        texts.add(Stat.MAX_HEALTH.text(1.0));
        GenomeDefinition d = GenomeDefinition.builder(0)
                .row(GenomeDefinition.Row.ARM, Stat.ARMOR.of(1)).row(GenomeDefinition.Row.LEG, Stat.ARMOR.of(1)).build();
        texts.add(d.text(BodySlot.LEFT_ARM));
        texts.add(d.text(BodySlot.LEFT_LEG));
        texts.add(d.text(BodySlot.TAIL));
        for (Component c : texts) {
            TranslatableContents t = (TranslatableContents) c.getContents();
            assertTrue(lang.has(t.getKey()), "missing lang key " + t.getKey());
            assertEquals(t.getFallback(), lang.get(t.getKey()).getAsString(), t.getKey());
        }
        for (Genome.Category cat : Genome.Category.values()) {
            assertTrue(lang.has(cat.translationKey()), "missing lang key " + cat.translationKey());
            assertEquals(cat.displayName(), lang.get(cat.translationKey()).getAsString());
        }
        assertTrue(lang.has("message.biosplice_chimera.no_such_part"));
    }
}
