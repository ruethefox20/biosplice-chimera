package dev.biosplice.chimera.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JavaOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.biosplice.chimera.BioSpliceChimeraMod;
import dev.biosplice.chimera.graft.Genome;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable per-player Chimera state stored in a synced Fabric Data Attachment:
 * active slot grafts, permanent Dark Ooze corruption (0..100), full absorbed genome history, and the set of every
 * genome ever spliced (for the Field Manual's discovery status).
 * Every connected client receives updates via {@code AttachmentSyncPredicate.all()}.
 */
public final class ChimeraState {
    public static final ChimeraState EMPTY = new ChimeraState(
            Collections.emptyMap(), 0, 0, Collections.emptyList(), Optional.empty());

    /** Flat, display-only instability contributed by each active graft (0-7 grafts => 0..70). */
    public static final int INSTABILITY_PER_GRAFT = 10;
    public static final int MAX_CORRUPTION = 100;

    /*
     * Saves can name genomes, slots or equipment this version doesn't know (written by a newer version of the mod).
     * Those entries are skipped with a warning; a strict codec would throw away the player's whole state instead.
     */
    private static final Codec<Optional<GraftEntry>> LENIENT_ENTRY_CODEC = Codec.PASSTHROUGH.xmap(
            raw -> GraftEntry.CODEC.parse(raw)
                    .resultOrPartial(error -> BioSpliceChimeraMod.LOGGER.warn("Skipping unreadable saved graft: {}", error)),
            entry -> GraftEntry.CODEC.encodeStart(JavaOps.INSTANCE, entry.orElseThrow())
                    .map(value -> new Dynamic<>(JavaOps.INSTANCE, value)).getOrThrow());

    private static final Codec<List<Genome>> GENOME_LIST_CODEC = Codec.STRING.listOf().xmap(
            names -> {
                List<Genome> out = new ArrayList<>();
                for (String name : names) {
                    Genome genome = Genome.byName(name);
                    if (genome != null) {
                        out.add(genome);
                    } else {
                        BioSpliceChimeraMod.LOGGER.warn("Skipping unknown genome in saved history: {}", name);
                    }
                }
                return out;
            },
            genomes -> genomes.stream().map(Genome::getSerializedName).toList());

    /**
     * Legacy-aware map codec: migrates old 3-slot saves containing {@code "legs"} into both
     * {@link BodySlot#LEFT_LEG} and {@link BodySlot#RIGHT_LEG} while preserving all other slots.
     */
    private static final Codec<Map<BodySlot, GraftEntry>> GRAFTS_CODEC =
            Codec.unboundedMap(Codec.STRING, LENIENT_ENTRY_CODEC).xmap(
                    raw -> {
                        EnumMap<BodySlot, GraftEntry> out = new EnumMap<>(BodySlot.class);
                        for (Map.Entry<String, Optional<GraftEntry>> e : raw.entrySet()) {
                            String key = e.getKey();
                            GraftEntry val = e.getValue().orElse(null);
                            if (val == null) {
                                continue;
                            }
                            if ("legs".equalsIgnoreCase(key)) {
                                out.putIfAbsent(BodySlot.LEFT_LEG, val);
                                out.putIfAbsent(BodySlot.RIGHT_LEG, val);
                            } else {
                                BodySlot slot = BodySlot.byName(key);
                                if (slot != null) {
                                    out.put(slot, val);
                                }
                            }
                        }
                        return Collections.unmodifiableMap(out);
                    },
                    map -> {
                        Map<String, Optional<GraftEntry>> out = new LinkedHashMap<>();
                        for (Map.Entry<BodySlot, GraftEntry> e : map.entrySet()) {
                            out.put(e.getKey().getSerializedName(), Optional.of(e.getValue()));
                        }
                        return out;
                    }
            );

    public static final Codec<ChimeraState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GRAFTS_CODEC.optionalFieldOf("grafts", Collections.emptyMap())
                    .forGetter(ChimeraState::grafts),
            Codec.INT.optionalFieldOf("corruption", 0)
                    .forGetter(ChimeraState::corruption),
            Codec.INT.optionalFieldOf("white_corruption", 0)
                    .forGetter(ChimeraState::whiteCorruption),
            GENOME_LIST_CODEC.optionalFieldOf("absorbed_history", Collections.emptyList())
                    .forGetter(ChimeraState::absorbedHistory),
            EquipmentType.CODEC.lenientOptionalFieldOf("equipped")
                    .forGetter(ChimeraState::equipped),
            // Absent in saves from before this field existed; the constructor backfills it (see splicedHistory()).
            GENOME_LIST_CODEC.optionalFieldOf("spliced_history", Collections.emptyList())
                    .forGetter(ChimeraState::splicedHistory)
    ).apply(instance, ChimeraState::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChimeraState> STREAM_CODEC = StreamCodec.of(
            (buf, state) -> {
                buf.writeVarInt(state.grafts.size());
                for (Map.Entry<BodySlot, GraftEntry> e : state.grafts.entrySet()) {
                    BodySlot.STREAM_CODEC.encode(buf, e.getKey());
                    GraftEntry.STREAM_CODEC.encode(buf, e.getValue());
                }
                buf.writeVarInt(state.corruption);
                buf.writeVarInt(state.whiteCorruption);
                buf.writeVarInt(state.absorbedHistory.size());
                for (Genome g : state.absorbedHistory) {
                    Genome.STREAM_CODEC.encode(buf, g);
                }
                buf.writeBoolean(state.equipped.isPresent());
                state.equipped.ifPresent(eq -> EquipmentType.STREAM_CODEC.encode(buf, eq));
                buf.writeVarInt(state.splicedHistory.size());
                for (Genome g : state.splicedHistory) {
                    Genome.STREAM_CODEC.encode(buf, g);
                }
            },
            buf -> {
                int count = buf.readVarInt();
                EnumMap<BodySlot, GraftEntry> map = new EnumMap<>(BodySlot.class);
                for (int i = 0; i < count; i++) {
                    BodySlot slot = BodySlot.STREAM_CODEC.decode(buf);
                    GraftEntry entry = GraftEntry.STREAM_CODEC.decode(buf);
                    map.put(slot, entry);
                }
                int corruption = buf.readVarInt();
                int whiteCorruption = buf.readVarInt();
                int histCount = buf.readVarInt();
                List<Genome> hist = new ArrayList<>(histCount);
                for (int i = 0; i < histCount; i++) {
                    hist.add(Genome.STREAM_CODEC.decode(buf));
                }
                Optional<EquipmentType> equipped = buf.readBoolean()
                        ? Optional.of(EquipmentType.STREAM_CODEC.decode(buf))
                        : Optional.empty();
                int splicedCount = buf.readVarInt();
                List<Genome> spliced = new ArrayList<>(splicedCount);
                for (int i = 0; i < splicedCount; i++) {
                    spliced.add(Genome.STREAM_CODEC.decode(buf));
                }
                return new ChimeraState(map, corruption, whiteCorruption, hist, equipped, spliced);
            }
    );

    private final Map<BodySlot, GraftEntry> grafts;
    private final int corruption;
    private final int whiteCorruption;
    private final List<Genome> absorbedHistory;
    private final Optional<EquipmentType> equipped;
    private final List<Genome> splicedHistory;

    public ChimeraState(
            Map<BodySlot, GraftEntry> source,
            int corruption,
            int whiteCorruption,
            List<Genome> absorbedHistory,
            Optional<EquipmentType> equipped
    ) {
        this(source, corruption, whiteCorruption, absorbedHistory, equipped, Collections.emptyList());
    }

    public ChimeraState(
            Map<BodySlot, GraftEntry> source,
            int corruption,
            int whiteCorruption,
            List<Genome> absorbedHistory,
            Optional<EquipmentType> equipped,
            List<Genome> splicedHistory
    ) {
        if (source == null || source.isEmpty()) {
            this.grafts = Collections.emptyMap();
        } else {
            EnumMap<BodySlot, GraftEntry> copy = new EnumMap<>(BodySlot.class);
            copy.putAll(source);
            this.grafts = Collections.unmodifiableMap(copy);
        }
        this.corruption = Math.max(0, Math.min(MAX_CORRUPTION, corruption));
        this.whiteCorruption = Math.max(0, Math.min(MAX_CORRUPTION, whiteCorruption));
        if (absorbedHistory == null || absorbedHistory.isEmpty()) {
            this.absorbedHistory = Collections.emptyList();
        } else {
            LinkedHashSet<Genome> dedup = new LinkedHashSet<>();
            for (Genome g : absorbedHistory) {
                if (g != null && g.isWalkersMorphable()) {
                    dedup.add(g);
                }
            }
            this.absorbedHistory = List.copyOf(dedup);
        }
        this.equipped = (equipped != null) ? equipped : Optional.empty();

        // Every genome ever spliced = what was recorded + absorbed history + current grafts. Deriving it here means
        // saves from before "spliced_history" existed are backfilled on load, and any new graft records itself.
        LinkedHashSet<Genome> spliced = new LinkedHashSet<>();
        if (splicedHistory != null) {
            for (Genome g : splicedHistory) {
                if (g != null) {
                    spliced.add(g);
                }
            }
        }
        spliced.addAll(this.absorbedHistory);
        for (GraftEntry entry : this.grafts.values()) {
            if (entry != null && entry.genome() != null) {
                spliced.add(entry.genome());
            }
        }
        this.splicedHistory = spliced.isEmpty() ? Collections.emptyList() : List.copyOf(spliced);
    }

    public Map<BodySlot, GraftEntry> grafts() {
        return this.grafts;
    }

    public GraftEntry get(BodySlot slot) {
        return this.grafts.get(slot);
    }

    public boolean has(BodySlot slot) {
        return this.grafts.containsKey(slot);
    }

    public boolean isEmpty() {
        return this.grafts.isEmpty();
    }

    public int count() {
        return this.grafts.size();
    }

    public int corruption() {
        return this.corruption;
    }

    public int whiteCorruption() {
        return this.whiteCorruption;
    }

    public int corruption(OozeVariant variant) {
        return variant == OozeVariant.WHITE ? this.whiteCorruption : this.corruption;
    }

    public boolean hasAnyCorruption() {
        return this.corruption > 0 || this.whiteCorruption > 0;
    }

    /** Dominant active Ooze curse (ties favor Dark Ooze). */
    public OozeVariant dominantOozeVariant() {
        return this.whiteCorruption > this.corruption ? OozeVariant.WHITE : OozeVariant.DARK;
    }

    public int dominantCorruption() {
        return Math.max(this.corruption, this.whiteCorruption);
    }

    public List<Genome> absorbedHistory() {
        return this.absorbedHistory;
    }

    public Optional<EquipmentType> equipped() {
        return this.equipped;
    }

    /** Every genome this player has ever spliced into any slot (incl. Ender Dragon and Ooze), oldest first. */
    public List<Genome> splicedHistory() {
        return this.splicedHistory;
    }

    public boolean hasEverSpliced(Genome genome) {
        return this.splicedHistory.contains(genome);
    }

    public boolean hasAnyData() {
        return !this.grafts.isEmpty() || this.corruption > 0 || this.whiteCorruption > 0
                || !this.absorbedHistory.isEmpty() || this.equipped.isPresent() || !this.splicedHistory.isEmpty();
    }

    public ChimeraState withEquipped(Optional<EquipmentType> next) {
        Optional<EquipmentType> resolved = (next != null) ? next : Optional.empty();
        if (this.equipped.equals(resolved)) {
            return this;
        }
        return new ChimeraState(this.grafts, this.corruption, this.whiteCorruption, this.absorbedHistory, resolved, this.splicedHistory);
    }

    /**
     * Binds {@code entry} to {@code slot} and permanently appends its genome to {@link #absorbedHistory()}
     * when it is a normal craftable genome.
     */
    public ChimeraState withGraft(BodySlot slot, GraftEntry entry) {
        EnumMap<BodySlot, GraftEntry> copy = new EnumMap<>(BodySlot.class);
        copy.putAll(this.grafts);
        copy.put(slot, entry);

        List<Genome> nextHistory = this.absorbedHistory;
        if (entry != null && entry.genome().isWalkersMorphable() && !this.absorbedHistory.contains(entry.genome())) {
            nextHistory = new ArrayList<>(this.absorbedHistory);
            nextHistory.add(entry.genome());
        }
        return new ChimeraState(copy, this.corruption, this.whiteCorruption, nextHistory, this.equipped, this.splicedHistory);
    }

    /**
     * Removes the graft in {@code slot}; never reduces {@link #corruption()} or {@link #absorbedHistory()}.
     */
    public ChimeraState withoutSlot(BodySlot slot) {
        if (!this.grafts.containsKey(slot)) {
            return this;
        }
        EnumMap<BodySlot, GraftEntry> copy = new EnumMap<>(BodySlot.class);
        copy.putAll(this.grafts);
        copy.remove(slot);
        return new ChimeraState(copy, this.corruption, this.whiteCorruption, this.absorbedHistory, this.equipped, this.splicedHistory);
    }

    /**
     * Monotonically increases permanent Dark Ooze corruption (clamped to {@value #MAX_CORRUPTION}).
     */
    public ChimeraState withAddedCorruption(int delta) {
        return withAddedCorruption(OozeVariant.DARK, delta);
    }

    /**
     * Monotonically increases permanent corruption for {@code variant} (clamped to {@value #MAX_CORRUPTION}).
     */
    public ChimeraState withAddedCorruption(OozeVariant variant, int delta) {
        if (delta <= 0) {
            return this;
        }
        if (variant == OozeVariant.WHITE) {
            if (this.whiteCorruption >= MAX_CORRUPTION) {
                return this;
            }
            int next = Math.min(MAX_CORRUPTION, this.whiteCorruption + delta);
            return new ChimeraState(this.grafts, this.corruption, next, this.absorbedHistory, this.equipped, this.splicedHistory);
        }
        if (this.corruption >= MAX_CORRUPTION) {
            return this;
        }
        int next = Math.min(MAX_CORRUPTION, this.corruption + delta);
        return new ChimeraState(this.grafts, next, this.whiteCorruption, this.absorbedHistory, this.equipped, this.splicedHistory);
    }

    /**
     * Creative-only full purge: resets both Dark &amp; White Corruption to 0 and clears any Ooze slot overwrites
     * while preserving normal grafts and absorbed history.
     */
    public ChimeraState withCorruptionPurged() {
        EnumMap<BodySlot, GraftEntry> cleaned = new EnumMap<>(BodySlot.class);
        for (Map.Entry<BodySlot, GraftEntry> e : this.grafts.entrySet()) {
            if (!e.getValue().genome().isOozeGenome()) {
                cleaned.put(e.getKey(), e.getValue());
            }
        }
        return new ChimeraState(cleaned, 0, 0, this.absorbedHistory, this.equipped, this.splicedHistory);
    }

    /**
     * Simplified, display-only instability: a flat {@link #INSTABILITY_PER_GRAFT} per active graft.
     */
    public int instability() {
        return this.grafts.size() * INSTABILITY_PER_GRAFT;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ChimeraState other)) return false;
        return this.corruption == other.corruption
                && this.whiteCorruption == other.whiteCorruption
                && this.grafts.equals(other.grafts)
                && this.absorbedHistory.equals(other.absorbedHistory)
                && this.equipped.equals(other.equipped)
                && this.splicedHistory.equals(other.splicedHistory);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.grafts, this.corruption, this.whiteCorruption, this.absorbedHistory, this.equipped,
                this.splicedHistory);
    }
}
