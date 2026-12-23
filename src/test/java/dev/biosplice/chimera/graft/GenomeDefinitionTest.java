package dev.biosplice.chimera.graft;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.biosplice.chimera.client.ChimeraAttachmentGeometry;
import dev.biosplice.chimera.state.BodySlot;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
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
