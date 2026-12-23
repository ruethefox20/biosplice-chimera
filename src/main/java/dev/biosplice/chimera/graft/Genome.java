package dev.biosplice.chimera.graft;

import com.mojang.serialization.Codec;
import dev.biosplice.chimera.state.GraftEntry;
import dev.biosplice.dna.DnaVialComponent;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * Identity of a graftable genome; what it does is in {@link GenomeDefinitions}.
 * The serialized name is the entity id path and is what saves and item components store: never rename one, and append
 * new constants at the end.
 */
public enum Genome implements StringRepresentable {
    // Original 7 hand-tuned genomes
    AXOLOTL("axolotl", "Axolotl", "AXL", 0xFFFF7EC8, Category.SWIMMER, "biosplice:axolotl_gill", "Axolotl Gill Frill"),
    BAT("bat", "Bat", "BAT", 0xFFB07CFF, Category.FLIER, "biosplice:bat_wing", "Bat Wing Membrane"),
    FROG("frog", "Frog", "FRG", 0xFF8CE65A, Category.SWIMMER, "biosplice:frog_mucus", "Frog Mucus"),
    PARROT("parrot", "Parrot", "PRT", 0xFFFF5E4D, Category.FLIER, "biosplice:parrot_feather", "Parrot Feather"),
    CAT("cat", "Cat", "CAT", 0xFFFFC95C, Category.AGILE_LAND, "biosplice:cat_whisker", "Cat Whisker"),
    WOLF("wolf", "Wolf", "WLF", 0xFF7FA6E0, Category.AGILE_LAND, "biosplice:wolf_fur", "Wolf Fur Tuft"),
    GUARDIAN("guardian", "Guardian", "GRD", 0xFF3FD9C4, Category.ARMORED, "biosplice:guardian_spine", "Guardian Spine"),

    // 10 BioSplice BioMaterialItem category-driven genomes
    ALLAY("allay", "Allay", "ALY", 0xFF4DD0E1, Category.FLIER, "biosplice:allay_dust", "Allay Stardust"),
    DOLPHIN("dolphin", "Dolphin", "DLP", 0xFF5C8FB8, Category.SWIMMER, "biosplice:dolphin_scale", "Dolphin Scale"),
    DONKEY("donkey", "Donkey", "DNK", 0xFF8E857B, Category.AGILE_LAND, "biosplice:donkey_hair", "Donkey Hair Tuft"),
    CAMEL("camel", "Camel", "CML", 0xFFD4A86A, Category.AGILE_LAND, "biosplice:camel_tuft", "Camel Wool Tuft"),
    LLAMA("llama", "Llama", "LLM", 0xFFE8DEC8, Category.AGILE_LAND, "biosplice:llama_fur", "Llama Fur"),
    ELDER_GUARDIAN("elder_guardian", "Elder Guardian", "EGD", 0xFFB4C5B9, Category.ARMORED, "biosplice:elder_guardian_eye", "Elder Guardian Eye"),
    VEX("vex", "Vex", "VEX", 0xFF7A94B0, Category.AMBUSHER, "biosplice:vex_essence", "Vex Ectoplasm"),
    ENDERMITE("endermite", "Endermite", "EMT", 0xFF8E44AD, Category.AMBUSHER, "biosplice:endermite_shell", "Endermite Carapace"),
    POLAR_BEAR("polar_bear", "Polar Bear", "PBR", 0xFFEDF2F7, Category.DEFAULT_MISC, "biosplice:polar_bear_fur", "Polar Bear Fur"),
    PANDA("panda", "Panda", "PND", 0xFFDADADA, Category.DEFAULT_MISC, "biosplice:panda_fur", "Panda Fur"),

    // 12 vanilla-drop genomes (matching BioSplice MobDnaProfile item bindings)
    CHICKEN("chicken", "Chicken", "CHK", 0xFFF4F4F4, Category.FLIER, "minecraft:feather", "Feather"),
    BLAZE("blaze", "Blaze", "BLZ", 0xFFF5A623, Category.FLIER, "minecraft:blaze_rod", "Blaze Rod"),
    SQUID("squid", "Squid", "SQD", 0xFF4A6B8C, Category.SWIMMER, "minecraft:ink_sac", "Ink Sac"),
    SALMON("salmon", "Salmon", "SLM", 0xFFC85A4B, Category.SWIMMER, "minecraft:salmon", "Raw Salmon"),
    PUFFERFISH("pufferfish", "Pufferfish", "PUF", 0xFFE8B838, Category.SWIMMER, "minecraft:pufferfish", "Pufferfish"),
    HORSE("horse", "Horse", "HRS", 0xFF9E6240, Category.AGILE_LAND, "minecraft:leather", "Leather / Horse Leather"),
    RABBIT("rabbit", "Rabbit", "RBT", 0xFFBFA27A, Category.AGILE_LAND, "minecraft:rabbit_hide", "Rabbit Hide"),
    ARMADILLO("armadillo", "Armadillo", "ARM", 0xFFB57860, Category.ARMORED, "minecraft:armadillo_scute", "Armadillo Scute"),
    SPIDER("spider", "Spider", "SPD", 0xFFB83A42, Category.AMBUSHER, "minecraft:spider_eye", "Spider Eye"),
    COW("cow", "Cow", "COW", 0xFF8C6248, Category.DEFAULT_MISC, "minecraft:beef", "Raw Beef"),
    SLIME("slime", "Slime", "SLI", 0xFF6FCF57, Category.DEFAULT_MISC, "minecraft:slime_ball", "Slimeball"),
    ENDERMAN("enderman", "Enderman", "END", 0xFFB84DFF, Category.SPECIAL, "minecraft:ender_pearl", "Ender Pearl"),
    FOX("fox", "Fox", "FOX", 0xFFE87A24, Category.AGILE_LAND, "biosplice:bio_swab", "Bio-Swab (Fox)"),
    PIG("pig", "Pig", "PIG", 0xFFF2A2B0, Category.DEFAULT_MISC, "biosplice:bio_swab", "Bio-Swab (Pig)"),
    ENDER_DRAGON("ender_dragon", "Ender Dragon", "DRG", 0xFFD946EF, Category.SPECIAL, "minecraft:dragon_breath", "Dragon Egg Swab / Dragon's Breath"),

    // Secret/curse corruption overwrite genomes (not craftable via normal injection vials)
    DARK_OOZE("dark_ooze", "Dark Ooze", "OOZ", 0xFF7B2CBF, Category.SPECIAL, "biosplice_chimera:dark_ooze_vial", "Dark Ooze Vial"),
    WHITE_OOZE("white_ooze", "White Ooze", "WOZ", 0xFFE8ECF4, Category.SPECIAL, "biosplice_chimera:white_ooze_vial", "White Ooze Vial"),

    // All-mob expansion, batch 1: relatives of the original genomes. No drop carries their DNA, so Bio-Swab only.
    MULE("mule", "Mule", "MUL", 0xFFB08560, Category.AGILE_LAND, "biosplice:bio_swab", "Bio-Swab (Mule)"),
    TRADER_LLAMA("trader_llama", "Trader Llama", "TLL", 0xFF3E7CB8, Category.AGILE_LAND, "biosplice:bio_swab", "Bio-Swab (Trader Llama)"),
    OCELOT("ocelot", "Ocelot", "OCL", 0xFFF0C75A, Category.AGILE_LAND, "biosplice:bio_swab", "Bio-Swab (Ocelot)"),
    SHEEP("sheep", "Sheep", "SHP", 0xFFF1EDE4, Category.DEFAULT_MISC, "biosplice:bio_swab", "Bio-Swab (Sheep)"),
    MOOSHROOM("mooshroom", "Mooshroom", "MSH", 0xFFE0484E, Category.DEFAULT_MISC, "biosplice:bio_swab", "Bio-Swab (Mooshroom)"),
    GOAT("goat", "Goat", "GOT", 0xFFD9D2C3, Category.AGILE_LAND, "biosplice:bio_swab", "Bio-Swab (Goat)"),
    CAVE_SPIDER("cave_spider", "Cave Spider", "CSP", 0xFF35A7B5, Category.AMBUSHER, "biosplice:bio_swab", "Bio-Swab (Cave Spider)"),
    GLOW_SQUID("glow_squid", "Glow Squid", "GSQ", 0xFF39C6B0, Category.SWIMMER, "biosplice:bio_swab", "Bio-Swab (Glow Squid)"),

    // Batch 2: zombies. None of them has a tail.
    ZOMBIE("zombie", "Zombie", "ZMB", 0xFF6FA84F, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Zombie)"),
    HUSK("husk", "Husk", "HSK", 0xFFC9A96E, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Husk)"),
    DROWNED("drowned", "Drowned", "DRW", 0xFF4FB3A8, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Drowned)"),
    ZOMBIE_VILLAGER("zombie_villager", "Zombie Villager", "ZVL", 0xFF9BB57A, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Zombie Villager)"),
    ZOMBIFIED_PIGLIN("zombified_piglin", "Zombified Piglin", "ZPG", 0xFFE59A93, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Zombified Piglin)"),
    GIANT("giant", "Giant", "GNT", 0xFF58B368, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Giant)"),

    // Batch 3: skeletons and undead mounts.
    SKELETON("skeleton", "Skeleton", "SKL", 0xFFD6D6D6, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Skeleton)"),
    STRAY("stray", "Stray", "STY", 0xFF8FA9B5, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Stray)"),
    BOGGED("bogged", "Bogged", "BOG", 0xFF8A9A5B, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Bogged)"),
    PARCHED("parched", "Parched", "PRC", 0xFFD8C08A, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Parched)"),
    WITHER_SKELETON("wither_skeleton", "Wither Skeleton", "WSK", 0xFF6E6E78, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Wither Skeleton)"),
    SKELETON_HORSE("skeleton_horse", "Skeleton Horse", "SKH", 0xFFC9C9BE, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Skeleton Horse)"),
    ZOMBIE_HORSE("zombie_horse", "Zombie Horse", "ZMH", 0xFF5F9E63, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Zombie Horse)"),
    CAMEL_HUSK("camel_husk", "Camel Husk", "CMH", 0xFFB99A62, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Camel Husk)"),

    // Batch 4: villagers and illagers.
    VILLAGER("villager", "Villager", "VIL", 0xFFB98A6A, Category.HUMANOID, "biosplice:bio_swab", "Bio-Swab (Villager)"),
    WANDERING_TRADER("wandering_trader", "Wandering Trader", "WTR", 0xFF4A6FB5, Category.HUMANOID, "biosplice:bio_swab", "Bio-Swab (Wandering Trader)"),
    WITCH("witch", "Witch", "WIT", 0xFF7B4FA0, Category.HUMANOID, "biosplice:bio_swab", "Bio-Swab (Witch)"),
    PILLAGER("pillager", "Pillager", "PIL", 0xFF8C8F94, Category.HUMANOID, "biosplice:bio_swab", "Bio-Swab (Pillager)"),
    VINDICATOR("vindicator", "Vindicator", "VIN", 0xFF7C9A9E, Category.HUMANOID, "biosplice:bio_swab", "Bio-Swab (Vindicator)"),
    EVOKER("evoker", "Evoker", "EVO", 0xFFC9A94A, Category.HUMANOID, "biosplice:bio_swab", "Bio-Swab (Evoker)"),
    ILLUSIONER("illusioner", "Illusioner", "ILL", 0xFF4F74C9, Category.HUMANOID, "biosplice:bio_swab", "Bio-Swab (Illusioner)"),

    // Batch 5: aquatic.
    COD("cod", "Cod", "COD", 0xFFB59A72, Category.SWIMMER, "biosplice:bio_swab", "Bio-Swab (Cod)"),
    TROPICAL_FISH("tropical_fish", "Tropical Fish", "TRF", 0xFFF9801D, Category.SWIMMER, "biosplice:bio_swab", "Bio-Swab (Tropical Fish)"),
    TADPOLE("tadpole", "Tadpole", "TAD", 0xFF7A5B45, Category.SWIMMER, "biosplice:bio_swab", "Bio-Swab (Tadpole)"),
    TURTLE("turtle", "Turtle", "TUR", 0xFF5DA24A, Category.SWIMMER, "biosplice:bio_swab", "Bio-Swab (Turtle)"),
    NAUTILUS("nautilus", "Nautilus", "NAU", 0xFFC9705A, Category.SWIMMER, "biosplice:bio_swab", "Bio-Swab (Nautilus)"),
    ZOMBIE_NAUTILUS("zombie_nautilus", "Zombie Nautilus", "ZNA", 0xFF5F8F7A, Category.SWIMMER, "biosplice:bio_swab", "Bio-Swab (Zombie Nautilus)"),

    // Batch 6: Nether and heavy beasts.
    PIGLIN("piglin", "Piglin", "PGL", 0xFFE8A27C, Category.HUMANOID, "biosplice:bio_swab", "Bio-Swab (Piglin)"),
    PIGLIN_BRUTE("piglin_brute", "Piglin Brute", "PBT", 0xFFB5784F, Category.HUMANOID, "biosplice:bio_swab", "Bio-Swab (Piglin Brute)"),
    HOGLIN("hoglin", "Hoglin", "HOG", 0xFFC77A5C, Category.DEFAULT_MISC, "biosplice:bio_swab", "Bio-Swab (Hoglin)"),
    ZOGLIN("zoglin", "Zoglin", "ZOG", 0xFFD9857F, Category.UNDEAD, "biosplice:bio_swab", "Bio-Swab (Zoglin)"),
    STRIDER("strider", "Strider", "STR", 0xFFA8413F, Category.DEFAULT_MISC, "biosplice:bio_swab", "Bio-Swab (Strider)"),
    RAVAGER("ravager", "Ravager", "RAV", 0xFF7D8481, Category.DEFAULT_MISC, "biosplice:bio_swab", "Bio-Swab (Ravager)"),
    SNIFFER("sniffer", "Sniffer", "SNF", 0xFFA8322D, Category.DEFAULT_MISC, "biosplice:bio_swab", "Bio-Swab (Sniffer)"),

    // Batch 7: flyers.
    BEE("bee", "Bee", "BEE", 0xFFF0B93A, Category.FLIER, "biosplice:bio_swab", "Bio-Swab (Bee)"),
    PHANTOM("phantom", "Phantom", "PHA", 0xFF5668A8, Category.FLIER, "biosplice:bio_swab", "Bio-Swab (Phantom)"),
    BREEZE("breeze", "Breeze", "BRZ", 0xFF9FA8E0, Category.FLIER, "biosplice:bio_swab", "Bio-Swab (Breeze)"),
    GHAST("ghast", "Ghast", "GHA", 0xFFE8E8E8, Category.FLIER, "biosplice:bio_swab", "Bio-Swab (Ghast)"),
    HAPPY_GHAST("happy_ghast", "Happy Ghast", "HGH", 0xFFD8E4E8, Category.FLIER, "biosplice:bio_swab", "Bio-Swab (Happy Ghast)"),

    // Batch 8: constructs and cubes.
    IRON_GOLEM("iron_golem", "Iron Golem", "IGM", 0xFFDBD5CB, Category.CONSTRUCT, "biosplice:bio_swab", "Bio-Swab (Iron Golem)"),
    SNOW_GOLEM("snow_golem", "Snow Golem", "SGM", 0xFFF2FBFB, Category.CONSTRUCT, "biosplice:bio_swab", "Bio-Swab (Snow Golem)"),
    COPPER_GOLEM("copper_golem", "Copper Golem", "CGM", 0xFFD07E5C, Category.CONSTRUCT, "biosplice:bio_swab", "Bio-Swab (Copper Golem)"),
    SILVERFISH("silverfish", "Silverfish", "SVF", 0xFF8E9A9C, Category.AMBUSHER, "biosplice:bio_swab", "Bio-Swab (Silverfish)"),
    MAGMA_CUBE("magma_cube", "Magma Cube", "MGC", 0xFFD9622B, Category.DEFAULT_MISC, "biosplice:bio_swab", "Bio-Swab (Magma Cube)"),
    SULFUR_CUBE("sulfur_cube", "Sulfur Cube", "SUL", 0xFFD9CF52, Category.DEFAULT_MISC, "biosplice:bio_swab", "Bio-Swab (Sulfur Cube)"),

    // Batch 9: bosses and oddities.
    CREEPER("creeper", "Creeper", "CRP", 0xFF5FBF4F, Category.AMBUSHER, "biosplice:bio_swab", "Bio-Swab (Creeper)"),
    CREAKING("creaking", "Creaking", "CRK", 0xFF9A8F86, Category.AMBUSHER, "biosplice:bio_swab", "Bio-Swab (Creaking)"),
    SHULKER("shulker", "Shulker", "SHK", 0xFF976997, Category.ARMORED, "biosplice:bio_swab", "Bio-Swab (Shulker)"),
    WARDEN("warden", "Warden", "WRD", 0xFF1F8A94, Category.SPECIAL, "biosplice:bio_swab", "Bio-Swab (Warden)"),
    WITHER("wither", "Wither", "WTH", 0xFF5A5A5A, Category.SPECIAL, "biosplice:bio_swab", "Bio-Swab (Wither)");

    public enum Category {
        FLIER("Flier"),
        SWIMMER("Swimmer"),
        AGILE_LAND("Agile Land"),
        ARMORED("Armored"),
        AMBUSHER("Ambusher"),
        DEFAULT_MISC("Default / Misc"),
        SPECIAL("Special"),
        UNDEAD("Undead"),
        HUMANOID("Humanoid"),
        CONSTRUCT("Construct");

        private final String displayName;

        Category(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return Component.translatableWithFallback(translationKey(), this.displayName).getString();
        }

        public String translationKey() {
            return "genome_category.biosplice_chimera." + name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Codec<Genome> CODEC = StringRepresentable.fromEnum(Genome::values);

    public static final StreamCodec<RegistryFriendlyByteBuf, Genome> STREAM_CODEC = StreamCodec.of(
            (buf, genome) -> buf.writeVarInt(genome.ordinal()),
            buf -> {
                int idx = buf.readVarInt();
                Genome[] vals = values();
                return (idx >= 0 && idx < vals.length) ? vals[idx] : AXOLOTL;
            }
    );

    private final String serializedName;
    private final String displayName;
    private final String shortTag;
    private final int color;
    private final Category category;
    private final Identifier ingredientId;
    private final String ingredientLabel;

    Genome(
            String serializedName,
            String displayName,
            String shortTag,
            int color,
            Category category,
            String ingredientId,
            String ingredientLabel
    ) {
        this.serializedName = serializedName;
        this.displayName = displayName;
        this.shortTag = shortTag;
        this.color = color;
        this.category = category;
        this.ingredientId = Identifier.parse(ingredientId);
        this.ingredientLabel = ingredientLabel;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    /** Translated by whoever displays it; prefer this over {@link #displayName()} in messages sent to a client. */
    public MutableComponent label() {
        return Component.translatableWithFallback(translationKey(), this.displayName);
    }

    public String displayName() {
        return label().getString();
    }

    public String translationKey() {
        return "genome.biosplice_chimera." + this.serializedName;
    }

    public String shortTag() {
        return this.shortTag;
    }

    public int color() {
        return this.color;
    }

    public Category category() {
        return this.category;
    }

    public Identifier ingredientId() {
        return this.ingredientId;
    }

    public String ingredientLabel() {
        return this.ingredientLabel;
    }

    /** True for the secret Ooze corruption overwrite genomes (Dark Ooze & White Ooze). */
    public boolean isOozeGenome() {
        return this == DARK_OOZE || this == WHITE_OOZE;
    }

    /** True for the normal and boss genomes; false for Ooze corruption overwrites. */
    public boolean isCraftableGenome() {
        return !isOozeGenome();
    }

    /** True if this genome can be absorbed into Walkers morph history (excludes Ooze overwrites, the bosses and the Giant). */
    public boolean isWalkersMorphable() {
        return !isOozeGenome() && this != ENDER_DRAGON && this != GIANT && !scalesWithPurity();
    }

    /** Bosses of which one swab would otherwise be enough: their grafts are only as strong as the DNA is pure. */
    public boolean scalesWithPurity() {
        return this == WITHER || this == WARDEN;
    }

    /** Potency a graft of this genome gets from the vial, 25 to 100. */
    public int potencyFrom(DnaVialComponent vial, long gameTime) {
        return scalesWithPurity() && vial != null
                ? Math.clamp(vial.effectivePurity(gameTime), GraftEntry.MIN_POTENCY, GraftEntry.MAX_POTENCY) : GraftEntry.MAX_POTENCY;
    }

    public static Genome byName(String name) {
        if (name == null) {
            return null;
        }
        String norm = name.toLowerCase(Locale.ROOT);
        for (Genome g : values()) {
            if (g.serializedName.equals(norm)) {
                return g;
            }
        }
        return null;
    }

    /**
     * Resolves a BioSplice {@link DnaVialComponent} to a supported craftable {@link Genome},
     * rejecting invalid vials, human blood vials, or unsupported mob IDs.
     */
    public static Genome fromDnaVial(DnaVialComponent vial) {
        if (vial == null || !vial.isValid() || vial.isHuman()) {
            return null;
        }
        Identifier mobId = vial.mobId();
        if (mobId == null) {
            return null;
        }
        String ns = mobId.getNamespace();
        if (!"minecraft".equals(ns) && !"biosplice".equals(ns)) {
            return null;
        }
        Genome genome = byName(mobId.getPath());
        return (genome != null && genome.isCraftableGenome()) ? genome : null;
    }
}
