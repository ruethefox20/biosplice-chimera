package dev.biosplice.chimera;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.EquipmentType;
import dev.biosplice.chimera.state.GraftEntry;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Saved-data compatibility of {@link ChimeraState}. JSON literals are the on-disk shape, so don't "fix" them. */
class ChimeraStateCodecTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static ChimeraState parse(String json) {
        return ChimeraState.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @Test
    void unknownNamesAreSkippedAndEverythingElseIsKept() {
        ChimeraState s = parse("""
                {"grafts": {"head": {"genome": "from_the_future", "grafted_at_tick": 5},
                            "torso": {"genome": "horse", "grafted_at_tick": 7},
                            "third_arm": {"genome": "cat"},
                            "tail": {"genome": "ender_dragon", "grafted_at_tick": 9, "potency": 60}},
                 "corruption": 40, "white_corruption": 15,
                 "absorbed_history": ["wolf", "from_the_future", "horse"],
                 "equipped": "saddle",
                 "spliced_history": ["from_the_future", "bat", "ender_dragon"]}""");
        assertEquals(Set.of(BodySlot.TORSO, BodySlot.TAIL), s.grafts().keySet());
        assertEquals(new GraftEntry(Genome.HORSE, 7L), s.get(BodySlot.TORSO));
        assertEquals(new GraftEntry(Genome.ENDER_DRAGON, 9L, 60), s.get(BodySlot.TAIL));
        assertEquals(40, s.corruption());
        assertEquals(15, s.whiteCorruption());
        assertEquals(List.of(Genome.WOLF, Genome.HORSE), s.absorbedHistory());
        assertEquals(Optional.of(EquipmentType.SADDLE), s.equipped());
        assertEquals(List.of(Genome.BAT, Genome.ENDER_DRAGON, Genome.WOLF, Genome.HORSE), s.splicedHistory());
    }

    @Test
    void unknownEquipmentDoesNotLoseTheRest() {
        ChimeraState s = parse("""
                {"grafts": {"torso": {"genome": "horse"}}, "corruption": 3, "equipped": "jetpack"}""");
        assertEquals(Genome.HORSE, s.get(BodySlot.TORSO).genome());
        assertEquals(3, s.corruption());
        assertTrue(s.equipped().isEmpty());
    }

    @Test
    void oldThreeSlotSaveStillMigrates() {
        ChimeraState s = parse("""
                {"grafts": {"legs": {"genome": "frog", "grafted_at_tick": 3}, "head": {"genome": "bat"}},
                 "absorbed_history": ["cat"]}""");
        assertEquals(new GraftEntry(Genome.FROG, 3L), s.get(BodySlot.LEFT_LEG));
        assertEquals(new GraftEntry(Genome.FROG, 3L), s.get(BodySlot.RIGHT_LEG));
        assertEquals(new GraftEntry(Genome.BAT, 0L), s.get(BodySlot.HEAD));
        assertTrue(s.splicedHistory().containsAll(List.of(Genome.CAT, Genome.FROG, Genome.BAT)));
    }

    @Test
    void everyGenomeRoundTripsInTheSameOnDiskShape() {
        for (Genome g : Genome.values()) {
            Map<BodySlot, GraftEntry> grafts = new EnumMap<>(BodySlot.class);
            for (BodySlot slot : BodySlot.values()) {
                grafts.put(slot, new GraftEntry(g, 12L, 75));
            }
            ChimeraState before = new ChimeraState(grafts, 1, 2, List.of(g), Optional.of(EquipmentType.SADDLE));
            JsonObject json = ChimeraState.CODEC.encodeStart(JsonOps.INSTANCE, before).getOrThrow().getAsJsonObject();
            assertEquals("{\"genome\":\"" + g.getSerializedName() + "\",\"grafted_at_tick\":12,\"potency\":75}",
                    json.getAsJsonObject("grafts").getAsJsonObject("left_arm").toString());
            assertEquals("[\"" + g.getSerializedName() + "\"]", json.get("spliced_history").toString());
            assertEquals("\"saddle\"", json.get("equipped").toString());
            assertEquals(before, ChimeraState.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        }
    }
}
