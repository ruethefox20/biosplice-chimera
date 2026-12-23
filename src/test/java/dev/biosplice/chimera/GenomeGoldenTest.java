package dev.biosplice.chimera;

import dev.biosplice.chimera.client.ChimeraAttachmentGeometry;
import dev.biosplice.chimera.graft.ChimeraEffects;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.EquipmentType;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Pins identity, stats, effect text, saddle support and fallback shapes of the 32 original genomes (plus the two Ooze
 * overwrites) to {@code golden/genomes.txt}, recorded from the code before genomes became data-driven.
 * New genomes are not covered here; re-record only for an intended balance change ({@code -PwriteGolden}).
 */
class GenomeGoldenTest {
    /** Pig .. White Ooze: the genomes that existed when the snapshot was recorded. */
    private static final int ORIGINAL_COUNT = 34;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void originalGenomesAreUnchanged() throws IOException {
        List<String> actual = snapshot();
        String write = System.getProperty("chimera.golden.write");
        if (write != null) {
            Files.writeString(Path.of(write, "genomes.txt"), String.join("\n", actual) + "\n");
            return;
        }
        try (InputStream in = GenomeGoldenTest.class.getResourceAsStream("/golden/genomes.txt")) {
            assertNotNull(in, "golden/genomes.txt missing");
            List<String> expected = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
            for (int i = 0; i < Math.min(expected.size(), actual.size()); i++) {
                assertEquals(expected.get(i), actual.get(i), "snapshot line " + (i + 1));
            }
            assertEquals(expected.size(), actual.size(), "snapshot length");
        }
    }

    private static List<String> snapshot() {
        List<String> out = new ArrayList<>();
        for (Genome g : List.of(Genome.values()).subList(0, ORIGINAL_COUNT)) {
            out.add("GENOME " + g.getSerializedName() + "|" + g.displayName() + "|" + g.shortTag()
                    + "|" + Integer.toHexString(g.color()) + "|" + g.category() + "|" + g.category().displayName()
                    + "|" + g.ingredientId() + "|" + g.ingredientLabel()
                    + "|ooze=" + g.isOozeGenome() + "|craftable=" + g.isCraftableGenome()
                    + "|morphable=" + g.isWalkersMorphable()
                    + "|saddle=" + EquipmentType.SADDLE.isCompatibleWith(g));
            for (BodySlot slot : BodySlot.values()) {
                String at = g.getSerializedName() + "/" + slot.getSerializedName() + " ";
                out.add("TEXT " + at + ChimeraEffects.describe(slot, g));
                for (ChimeraEffects.Mod m : ChimeraEffects.modifiers(slot, g)) {
                    out.add("STAT " + at + m.attribute().getRegisteredName() + " " + m.key() + " " + m.amount()
                            + " " + m.operation());
                }
                for (ChimeraAttachmentGeometry.Box b : ChimeraAttachmentGeometry.boxesFor(slot, g)) {
                    out.add("BOX " + at + b);
                }
            }
        }
        return out;
    }
}
