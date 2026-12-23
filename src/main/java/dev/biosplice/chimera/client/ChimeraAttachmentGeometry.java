package dev.biosplice.chimera.client;

import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.graft.GenomeDefinitions;
import dev.biosplice.chimera.state.BodySlot;

import java.util.List;

/**
 * Static cosmetic cuboid definitions per {@code (BodySlot, Genome)} in Minecraft pixel coordinates
 * (16 px = 1 block, +Y down, -Z forward, +X player-left) relative to each vanilla {@code PlayerModel} part pivot:
 * <ul>
 *   <li>{@link Anchor#HEAD}: head box is x[-4,4], y[-8,0], z[-4,4]</li>
 *   <li>{@link Anchor#BODY}: torso box is x[-4,4], y[0,12], z[-2,2]</li>
 *   <li>{@link Anchor#LEFT_ARM}: left arm box is x[-1,3] (classic) / x[-1,2] (slim), y[-2,10], z[-2,2] (+X outer)</li>
 *   <li>{@link Anchor#RIGHT_ARM}: right arm box is x[-3,1] (classic) / x[-2,1] (slim), y[-2,10], z[-2,2] (-X outer)</li>
 *   <li>{@link Anchor#LEFT_LEG}: left leg box is x[-2,2], y[0,12], z[-2,2] (+X outer)</li>
 *   <li>{@link Anchor#RIGHT_LEG}: right leg box is x[-2,2], y[0,12], z[-2,2] (-X outer)</li>
 * </ul>
 */
public final class ChimeraAttachmentGeometry {
    public enum Anchor {
        HEAD,
        BODY,
        LEFT_ARM,
        RIGHT_ARM,
        LEFT_LEG,
        RIGHT_LEG
    }

    /** Axis-aligned cuboid in pixel units relative to {@code anchor}'s pivot, tinted with {@code argb}. */
    public record Box(Anchor anchor, float minX, float minY, float minZ, float maxX, float maxY, float maxZ, int argb) {
    }

    private ChimeraAttachmentGeometry() {
    }

    public static List<Box> boxesFor(BodySlot slot, Genome genome) {
        if (slot == BodySlot.TORSO) {
            return torsoFor(genome);
        }
        if (slot.isArm()) {
            return armFor(genome, slot == BodySlot.LEFT_ARM);
        }
        if (slot.isLeg()) {
            Anchor target = (slot == BodySlot.LEFT_LEG) ? Anchor.LEFT_LEG : Anchor.RIGHT_LEG;
            return allLegBoxes(genome).stream().filter(b -> b.anchor() == target).toList();
        }
        return headOrTailFor(slot, genome);
    }

    // -------------------------------------------------------------------------
    // Torso & Arm templates (cleanly anchored to front chest / outer forearms)
    // -------------------------------------------------------------------------

    private static List<Box> torsoFor(Genome genome) {
        int primary = genome.color();
        int accent = accentFor(genome);
        if (genome == Genome.DARK_OOZE) {
            return torsoPlates(0xFF210B33, 0xFF7B2CBF);
        }
        if (genome == Genome.WHITE_OOZE) {
            return torsoPlates(0xFFE8ECF4, 0xFFB8C4D8);
        }
        return switch (genome.category()) {
            case ARMORED, CONSTRUCT -> torsoPlates(primary, accent);
            case SWIMMER -> torsoFins(primary, accent);
            case FLIER, AGILE_LAND, AMBUSHER, DEFAULT_MISC, SPECIAL, UNDEAD, HUMANOID -> torsoChestCrest(primary, accent);
        };
    }

    private static List<Box> armFor(Genome genome, boolean left) {
        int primary = genome.color();
        int accent = accentFor(genome);
        if (genome == Genome.DARK_OOZE) {
            return armPlates(0xFF210B33, 0xFF7B2CBF, left);
        }
        if (genome == Genome.WHITE_OOZE) {
            return armPlates(0xFFE8ECF4, 0xFFB8C4D8, left);
        }
        return switch (genome.category()) {
            case ARMORED, CONSTRUCT -> armPlates(primary, accent, left);
            case SWIMMER, FLIER, SPECIAL -> armFins(primary, accent, left);
            case AGILE_LAND, AMBUSHER, DEFAULT_MISC, UNDEAD, HUMANOID -> armTufts(primary, accent, left);
        };
    }

    /** Chest armor breastplate + shoulder ridge on front of torso (never collides with back wings/tails). */
    private static List<Box> torsoPlates(int primary, int accent) {
        return List.of(
                new Box(Anchor.BODY, -3.4f, 1.4f, -2.85f, 3.4f, 7.6f, -1.9f, primary),
                new Box(Anchor.BODY, -2.2f, 2.2f, -3.2f, 2.2f, 5.4f, -2.75f, accent),
                new Box(Anchor.BODY, -3.6f, 0.2f, -1.4f, -1.8f, 1.6f, 1.4f, accent),
                new Box(Anchor.BODY, 1.8f, 0.2f, -1.4f, 3.6f, 1.6f, 1.4f, accent)
        );
    }

    /** Aquatic chest gill/fin ridges along front-side ribs of torso. */
    private static List<Box> torsoFins(int primary, int accent) {
        return List.of(
                new Box(Anchor.BODY, -3.2f, 2.0f, -2.75f, 3.2f, 7.2f, -1.9f, primary),
                new Box(Anchor.BODY, -0.6f, 1.2f, -3.1f, 0.6f, 8.2f, -2.65f, accent)
        );
    }

    /** Fur ruff / feather chest crest across upper front chest of torso. */
    private static List<Box> torsoChestCrest(int primary, int accent) {
        return List.of(
                new Box(Anchor.BODY, -3.4f, 0.8f, -2.8f, 3.4f, 5.0f, -1.9f, primary),
                new Box(Anchor.BODY, -2.0f, 4.6f, -2.7f, 2.0f, 7.4f, -1.9f, accent)
        );
    }

    /** Outer forearm fin/wing-feather ridge anchored cleanly for both classic (4px) and slim (3px) arms. */
    private static List<Box> armFins(int primary, int accent, boolean left) {
        Anchor a = left ? Anchor.LEFT_ARM : Anchor.RIGHT_ARM;
        if (left) {
            return List.of(
                    new Box(a, 1.9f, 2.4f, -0.6f, 3.8f, 8.2f, 1.6f, primary),
                    new Box(a, 2.2f, 3.6f, 1.4f, 3.3f, 8.8f, 2.6f, accent)
            );
        }
        return List.of(
                new Box(a, -3.8f, 2.4f, -0.6f, -1.9f, 8.2f, 1.6f, primary),
                new Box(a, -3.3f, 3.6f, 1.4f, -2.2f, 8.8f, 2.6f, accent)
        );
    }

    /** Outer forearm fur cuff + wrist guard. */
    private static List<Box> armTufts(int primary, int accent, boolean left) {
        Anchor a = left ? Anchor.LEFT_ARM : Anchor.RIGHT_ARM;
        if (left) {
            return List.of(
                    new Box(a, 1.9f, 4.2f, -1.4f, 3.4f, 8.6f, 1.6f, primary),
                    new Box(a, -0.8f, 7.6f, -2.4f, 2.6f, 9.4f, -1.8f, accent)
            );
        }
        return List.of(
                new Box(a, -3.4f, 4.2f, -1.4f, -1.9f, 8.6f, 1.6f, primary),
                new Box(a, -2.6f, 7.6f, -2.4f, 0.8f, 9.4f, -1.8f, accent)
        );
    }

    /** Armored forearm bracer + outer spikes. */
    private static List<Box> armPlates(int primary, int accent, boolean left) {
        Anchor a = left ? Anchor.LEFT_ARM : Anchor.RIGHT_ARM;
        if (left) {
            return List.of(
                    new Box(a, 1.8f, 2.6f, -2.2f, 3.4f, 8.6f, 2.0f, primary),
                    new Box(a, 3.2f, 3.8f, -0.5f, 4.4f, 4.9f, 0.5f, accent),
                    new Box(a, 3.2f, 6.4f, -0.5f, 4.4f, 7.5f, 0.5f, accent)
            );
        }
        return List.of(
                new Box(a, -3.4f, 2.6f, -2.2f, -1.8f, 8.6f, 2.0f, primary),
                new Box(a, -4.4f, 3.8f, -0.5f, -3.2f, 4.9f, 0.5f, accent),
                new Box(a, -4.4f, 6.4f, -0.5f, -3.2f, 7.5f, 0.5f, accent)
        );
    }

    private static int accentFor(Genome genome) {
        return GenomeDefinitions.get(genome).accent();
    }

    // -------------------------------------------------------------------------
    // Head, Tail & Bilateral Leg geometry (reusing verified shapes)
    // -------------------------------------------------------------------------

    private static List<Box> allLegBoxes(Genome genome) {
        return switch (genome) {
            case AXOLOTL -> List.of(
                    new Box(Anchor.LEFT_LEG, 1.9f, 5.0f, -0.6f, 3.5f, 10.5f, 1.8f, 0xFFF48FB1),
                    new Box(Anchor.LEFT_LEG, 2.0f, 6.2f, 1.6f, 2.9f, 11.2f, 3.0f, 0xFFD81B60),
                    new Box(Anchor.RIGHT_LEG, -3.5f, 5.0f, -0.6f, -1.9f, 10.5f, 1.8f, 0xFFF48FB1),
                    new Box(Anchor.RIGHT_LEG, -2.9f, 6.2f, 1.6f, -2.0f, 11.2f, 3.0f, 0xFFD81B60));
            case BAT -> List.of(
                    new Box(Anchor.LEFT_LEG, 1.9f, 5.8f, -0.2f, 3.4f, 10.8f, 2.6f, 0xFF281B3A),
                    new Box(Anchor.LEFT_LEG, 2.0f, 5.4f, 1.8f, 3.1f, 7.2f, 3.2f, 0xFF5C3E82),
                    new Box(Anchor.RIGHT_LEG, -3.4f, 5.8f, -0.2f, -1.9f, 10.8f, 2.6f, 0xFF281B3A),
                    new Box(Anchor.RIGHT_LEG, -3.1f, 5.4f, 1.8f, -2.0f, 7.2f, 3.2f, 0xFF5C3E82));
            case FROG -> List.of(
                    new Box(Anchor.LEFT_LEG, -1.8f, 10.6f, -4.0f, 2.8f, 12.0f, 2.2f, 0xFF5FA838),
                    new Box(Anchor.LEFT_LEG, 1.8f, 9.6f, -1.6f, 2.8f, 12.0f, 1.6f, 0xFF3D7522),
                    new Box(Anchor.RIGHT_LEG, -2.8f, 10.6f, -4.0f, 1.8f, 12.0f, 2.2f, 0xFF5FA838),
                    new Box(Anchor.RIGHT_LEG, -2.8f, 9.6f, -1.6f, -1.8f, 12.0f, 1.6f, 0xFF3D7522));
            case PARROT -> List.of(
                    new Box(Anchor.LEFT_LEG, 1.9f, 6.4f, -1.4f, 3.0f, 9.0f, 1.8f, 0xFFE53935),
                    new Box(Anchor.LEFT_LEG, 1.9f, 8.4f, -1.0f, 2.8f, 10.6f, 2.2f, 0xFFFFCA28),
                    new Box(Anchor.LEFT_LEG, -1.6f, 7.6f, 1.9f, 2.0f, 10.4f, 2.8f, 0xFF1E88E5),
                    new Box(Anchor.RIGHT_LEG, -3.0f, 6.4f, -1.4f, -1.9f, 9.0f, 1.8f, 0xFFE53935),
                    new Box(Anchor.RIGHT_LEG, -2.8f, 8.4f, -1.0f, -1.9f, 10.6f, 2.2f, 0xFFFFCA28),
                    new Box(Anchor.RIGHT_LEG, -2.0f, 7.6f, 1.9f, 1.6f, 10.4f, 2.8f, 0xFF1E88E5));
            case CAT -> List.of(
                    new Box(Anchor.LEFT_LEG, -1.6f, 10.2f, -3.0f, 1.8f, 12.0f, -1.8f, 0xFFFFE4B5),
                    new Box(Anchor.LEFT_LEG, 1.9f, 8.2f, -1.0f, 2.7f, 11.4f, 1.6f, 0xFFE6A23C),
                    new Box(Anchor.RIGHT_LEG, -1.8f, 10.2f, -3.0f, 1.6f, 12.0f, -1.8f, 0xFFFFE4B5),
                    new Box(Anchor.RIGHT_LEG, -2.7f, 8.2f, -1.0f, -1.9f, 11.4f, 1.6f, 0xFFE6A23C));
            case WOLF -> List.of(
                    new Box(Anchor.LEFT_LEG, 1.9f, 6.6f, -0.8f, 3.0f, 10.8f, 2.2f, 0xFF8C99A8),
                    new Box(Anchor.LEFT_LEG, -1.6f, 10.2f, -3.0f, 1.8f, 12.0f, -1.8f, 0xFFD0D8E2),
                    new Box(Anchor.RIGHT_LEG, -3.0f, 6.6f, -0.8f, -1.9f, 10.8f, 2.2f, 0xFF8C99A8),
                    new Box(Anchor.RIGHT_LEG, -1.8f, 10.2f, -3.0f, 1.6f, 12.0f, -1.8f, 0xFFD0D8E2));
            case GUARDIAN -> List.of(
                    new Box(Anchor.LEFT_LEG, -1.8f, 4.2f, -2.6f, 2.5f, 10.8f, 1.8f, 0xFF256B65),
                    new Box(Anchor.LEFT_LEG, 2.4f, 5.6f, -0.6f, 3.8f, 6.8f, 0.6f, 0xFFE87A38),
                    new Box(Anchor.LEFT_LEG, 2.4f, 8.4f, -0.6f, 3.8f, 9.6f, 0.6f, 0xFFE87A38),
                    new Box(Anchor.RIGHT_LEG, -2.5f, 4.2f, -2.6f, 1.8f, 10.8f, 1.8f, 0xFF256B65),
                    new Box(Anchor.RIGHT_LEG, -3.8f, 5.6f, -0.6f, -2.4f, 6.8f, 0.6f, 0xFFE87A38),
                    new Box(Anchor.RIGHT_LEG, -3.8f, 8.4f, -0.6f, -2.4f, 9.6f, 0.6f, 0xFFE87A38));
            case ALLAY -> legFins(0xFF4DD0E1, 0xFFCCF7FF, 0.85f);
            case DOLPHIN -> legFins(0xFF5C8FB8, 0xFFC8DCEB, 1.00f);
            case DONKEY -> legTufts(0xFF8E857B, 0xFF4A433D, 1.00f);
            case CAMEL -> legTufts(0xFFD4A86A, 0xFF8C6239, 1.05f);
            case LLAMA -> legTufts(0xFFE8DEC8, 0xFF7D5A44, 1.00f);
            case ELDER_GUARDIAN -> armorPlates(0xFFB4C5B9, 0xFF467378, 1.15f);
            case VEX -> legFins(0xFF7A94B0, 0xFFA8D8F0, 0.85f);
            case ENDERMITE -> armorPlates(0xFF5B3770, 0xFFA84AC9, 0.85f);
            case POLAR_BEAR -> legTufts(0xFFEDF2F7, 0xFFB8C7D6, 1.15f);
            case PANDA -> legTufts(0xFF242629, 0xFFF2F2F2, 1.10f);
            case CHICKEN -> legTufts(0xFFF4F4F4, 0xFFD93838, 0.80f);
            case SPIDER -> armorPlates(0xFF2B2830, 0xFFB81D24, 0.85f);
            case ENDERMAN -> legFins(0xFF1B1624, 0xFFB84DFF, 0.90f);
            case HORSE -> legTufts(0xFF8C5332, 0xFF3B2314, 1.05f);
            case SLIME -> legTufts(0xA66FCF57, 0x90A8F08A, 1.10f);
            case COW -> legTufts(0xFF6B4A32, 0xFFE6DEC8, 1.05f);
            case SQUID -> legFins(0xFF283D5C, 0xFF6B8BA8, 1.00f);
            case SALMON -> legFins(0xFFC85A4B, 0xFF8FA39E, 0.95f);
            case PUFFERFISH -> armorPlates(0xFFE8B838, 0xFFFFF3C4, 0.90f);
            case RABBIT -> legTufts(0xFFBFA27A, 0xFFF5F2EB, 1.05f);
            case ARMADILLO -> armorPlates(0xFFB57860, 0xFFD9A78B, 1.10f);
            case BLAZE -> legFins(0xFFF5A623, 0xFFE84A1C, 0.95f);
            case FOX -> legTufts(0xFFE87A24, 0xFF2B2420, 0.95f);
            case PIG -> legTufts(0xFFF2A2B0, 0xFFD9788A, 0.95f);
            case ENDER_DRAGON -> armorPlates(0xFF1A1622, 0xFFD946EF, 1.15f);
            case DARK_OOZE -> legTufts(0xFF210B33, 0xFF7B2CBF, 1.00f);
            case WHITE_OOZE -> legTufts(0xFFE8ECF4, 0xFFB8C4D8, 1.00f);
            // Genomes without hand-tuned shapes: by category, in the genome's own colours
            default -> switch (genome.category()) {
                case ARMORED, CONSTRUCT -> armorPlates(genome.color(), accentFor(genome), 1.0f);
                case SWIMMER, FLIER, SPECIAL -> legFins(genome.color(), accentFor(genome), 1.0f);
                case AGILE_LAND, AMBUSHER, DEFAULT_MISC, UNDEAD, HUMANOID -> legTufts(genome.color(), accentFor(genome), 1.0f);
            };
        };
    }

    private static List<Box> headOrTailFor(BodySlot slot, Genome genome) {
        boolean head = (slot == BodySlot.HEAD);
        return switch (genome) {
            case AXOLOTL -> head ? List.of(
                    new Box(Anchor.HEAD, 3.8f, -4.5f, -0.8f, 4.8f, -1.2f, 0.8f, 0xFFD81B60),
                    new Box(Anchor.HEAD, 4.6f, -5.8f, -0.5f, 7.2f, -4.4f, 0.5f, 0xFFF48FB1),
                    new Box(Anchor.HEAD, 4.6f, -3.7f, -0.5f, 7.6f, -2.3f, 0.5f, 0xFFF48FB1),
                    new Box(Anchor.HEAD, 4.6f, -1.6f, -0.5f, 7.0f, -0.3f, 0.5f, 0xFFF48FB1),
                    new Box(Anchor.HEAD, -4.8f, -4.5f, -0.8f, -3.8f, -1.2f, 0.8f, 0xFFD81B60),
                    new Box(Anchor.HEAD, -7.2f, -5.8f, -0.5f, -4.6f, -4.4f, 0.5f, 0xFFF48FB1),
                    new Box(Anchor.HEAD, -7.6f, -3.7f, -0.5f, -4.6f, -2.3f, 0.5f, 0xFFF48FB1),
                    new Box(Anchor.HEAD, -7.0f, -1.6f, -0.5f, -4.6f, -0.3f, 0.5f, 0xFFF48FB1))
                    : List.of(
                    new Box(Anchor.BODY, -1.2f, 9.0f, 1.8f, 1.2f, 11.4f, 6.0f, 0xFFFCE4EC),
                    new Box(Anchor.BODY, -0.8f, 9.4f, 5.8f, 0.8f, 11.2f, 10.5f, 0xFFFCE4EC),
                    new Box(Anchor.BODY, -0.35f, 7.6f, 2.6f, 0.35f, 12.2f, 12.4f, 0xFFF48FB1),
                    new Box(Anchor.BODY, -0.3f, 8.4f, 12.2f, 0.3f, 11.4f, 14.0f, 0xFFD81B60));
            case BAT -> head ? List.of(
                    new Box(Anchor.HEAD, 1.4f, -11.2f, -1.0f, 3.6f, -7.8f, 0.8f, 0xFF3B2854),
                    new Box(Anchor.HEAD, 1.8f, -12.6f, -0.7f, 3.2f, -11.0f, 0.5f, 0xFF5C3E82),
                    new Box(Anchor.HEAD, 1.9f, -10.6f, -1.15f, 3.1f, -8.2f, -0.8f, 0xFFA678D4),
                    new Box(Anchor.HEAD, -3.6f, -11.2f, -1.0f, -1.4f, -7.8f, 0.8f, 0xFF3B2854),
                    new Box(Anchor.HEAD, -3.2f, -12.6f, -0.7f, -1.8f, -11.0f, 0.5f, 0xFF5C3E82),
                    new Box(Anchor.HEAD, -3.1f, -10.6f, -1.15f, -1.9f, -8.2f, -0.8f, 0xFFA678D4))
                    : List.of(
                    new Box(Anchor.BODY, 1.0f, 2.2f, 1.8f, 5.5f, 3.5f, 3.2f, 0xFF5C3E82),
                    new Box(Anchor.BODY, 5.2f, 1.4f, 2.4f, 9.2f, 2.8f, 3.8f, 0xFF3B2854),
                    new Box(Anchor.BODY, 1.4f, 3.3f, 2.2f, 8.6f, 8.6f, 3.0f, 0xFF281B3A),
                    new Box(Anchor.BODY, 4.6f, 8.2f, 2.4f, 7.4f, 10.0f, 3.0f, 0xFF3B2854),
                    new Box(Anchor.BODY, -5.5f, 2.2f, 1.8f, -1.0f, 3.5f, 3.2f, 0xFF5C3E82),
                    new Box(Anchor.BODY, -9.2f, 1.4f, 2.4f, -5.2f, 2.8f, 3.8f, 0xFF3B2854),
                    new Box(Anchor.BODY, -8.6f, 3.3f, 2.2f, -1.4f, 8.6f, 3.0f, 0xFF281B3A),
                    new Box(Anchor.BODY, -7.4f, 8.2f, 2.4f, -4.6f, 10.0f, 3.0f, 0xFF3B2854));
            case FROG -> head ? List.of(
                    new Box(Anchor.HEAD, 1.2f, -10.2f, -3.8f, 3.8f, -7.8f, -1.2f, 0xFF5FA838),
                    new Box(Anchor.HEAD, 1.6f, -9.8f, -4.05f, 3.4f, -8.2f, -3.7f, 0xFFE8C84A),
                    new Box(Anchor.HEAD, 2.1f, -9.4f, -4.2f, 2.9f, -8.6f, -3.95f, 0xFF1A1F1A),
                    new Box(Anchor.HEAD, -3.8f, -10.2f, -3.8f, -1.2f, -7.8f, -1.2f, 0xFF5FA838),
                    new Box(Anchor.HEAD, -3.4f, -9.8f, -4.05f, -1.6f, -8.2f, -3.7f, 0xFFE8C84A),
                    new Box(Anchor.HEAD, -2.9f, -9.4f, -4.2f, -2.1f, -8.6f, -3.95f, 0xFF1A1F1A))
                    : List.of(
                    new Box(Anchor.BODY, -1.2f, 9.2f, 1.8f, 1.2f, 11.4f, 5.4f, 0xFF5FA838),
                    new Box(Anchor.BODY, -0.45f, 8.4f, 3.6f, 0.45f, 11.8f, 8.2f, 0xFF3D7522));
            case PARROT -> head ? List.of(
                    new Box(Anchor.HEAD, -0.55f, -11.6f, -2.2f, 0.55f, -7.8f, 0.2f, 0xFFE53935),
                    new Box(Anchor.HEAD, -0.5f, -10.8f, 0.0f, 0.5f, -7.8f, 2.2f, 0xFFFFCA28),
                    new Box(Anchor.HEAD, -0.45f, -9.8f, 2.0f, 0.45f, -7.8f, 4.0f, 0xFF1E88E5))
                    : List.of(
                    new Box(Anchor.BODY, -1.4f, 9.2f, 1.8f, 1.4f, 11.0f, 5.2f, 0xFFB71C1C),
                    new Box(Anchor.BODY, -0.8f, 9.8f, 4.8f, 0.8f, 11.4f, 11.8f, 0xFFE53935),
                    new Box(Anchor.BODY, 0.8f, 10.2f, 4.4f, 2.4f, 11.6f, 10.6f, 0xFFFFCA28),
                    new Box(Anchor.BODY, -2.4f, 10.2f, 4.4f, -0.8f, 11.6f, 10.6f, 0xFF1E88E5));
            case CAT -> head ? List.of(
                    new Box(Anchor.HEAD, 1.4f, -10.6f, -1.2f, 3.6f, -7.8f, 0.8f, 0xFFE6A23C),
                    new Box(Anchor.HEAD, 1.9f, -10.0f, -1.35f, 3.1f, -8.2f, -1.0f, 0xFFFFE4B5),
                    new Box(Anchor.HEAD, -3.6f, -10.6f, -1.2f, -1.4f, -7.8f, 0.8f, 0xFFE6A23C),
                    new Box(Anchor.HEAD, -3.1f, -10.0f, -1.35f, -1.9f, -8.2f, -1.0f, 0xFFFFE4B5),
                    new Box(Anchor.HEAD, 3.8f, -2.8f, -3.2f, 6.4f, -2.3f, -2.7f, 0xFFF2F2F2),
                    new Box(Anchor.HEAD, 3.8f, -1.7f, -3.2f, 6.2f, -1.2f, -2.7f, 0xFFF2F2F2),
                    new Box(Anchor.HEAD, -6.4f, -2.8f, -3.2f, -3.8f, -2.3f, -2.7f, 0xFFF2F2F2),
                    new Box(Anchor.HEAD, -6.2f, -1.7f, -3.2f, -3.8f, -1.2f, -2.7f, 0xFFF2F2F2))
                    : List.of(
                    new Box(Anchor.BODY, -0.7f, 9.6f, 1.8f, 0.7f, 11.0f, 6.2f, 0xFFE6A23C),
                    new Box(Anchor.BODY, -0.65f, 8.0f, 5.8f, 0.65f, 10.4f, 8.4f, 0xFFB8731E),
                    new Box(Anchor.BODY, -0.6f, 5.6f, 7.8f, 0.6f, 8.4f, 10.0f, 0xFFE6A23C),
                    new Box(Anchor.BODY, -0.55f, 4.4f, 9.4f, 0.55f, 6.2f, 11.0f, 0xFFFFE4B5));
            case WOLF -> head ? List.of(
                    new Box(Anchor.HEAD, 1.4f, -11.0f, -1.0f, 3.6f, -7.8f, 1.0f, 0xFF8C99A8),
                    new Box(Anchor.HEAD, 1.9f, -10.4f, -1.15f, 3.1f, -8.2f, -0.8f, 0xFFD0D8E2),
                    new Box(Anchor.HEAD, -3.6f, -11.0f, -1.0f, -1.4f, -7.8f, 1.0f, 0xFF8C99A8),
                    new Box(Anchor.HEAD, -3.1f, -10.4f, -1.15f, -1.9f, -8.2f, -0.8f, 0xFFD0D8E2),
                    new Box(Anchor.HEAD, -1.5f, -3.0f, -5.6f, 1.5f, -0.8f, -3.8f, 0xFFD0D8E2),
                    new Box(Anchor.HEAD, -0.8f, -2.8f, -6.0f, 0.8f, -1.8f, -5.4f, 0xFF2B3038))
                    : List.of(
                    new Box(Anchor.BODY, -1.3f, 8.8f, 1.8f, 1.3f, 11.4f, 6.4f, 0xFF56606B),
                    new Box(Anchor.BODY, -1.5f, 9.6f, 6.0f, 1.5f, 12.4f, 10.6f, 0xFF8C99A8),
                    new Box(Anchor.BODY, -1.1f, 10.2f, 10.2f, 1.1f, 12.4f, 12.6f, 0xFFD0D8E2));
            case GUARDIAN -> head ? List.of(
                    new Box(Anchor.HEAD, -1.0f, -9.2f, -2.0f, 1.0f, -7.8f, 2.6f, 0xFF3FA69B),
                    new Box(Anchor.HEAD, -0.55f, -11.4f, -1.2f, 0.55f, -9.0f, 0.0f, 0xFFE87A38),
                    new Box(Anchor.HEAD, -0.55f, -11.0f, 1.0f, 0.55f, -9.0f, 2.2f, 0xFFE87A38),
                    new Box(Anchor.HEAD, 3.8f, -5.2f, -0.6f, 5.8f, -4.0f, 0.6f, 0xFFE87A38),
                    new Box(Anchor.HEAD, -5.8f, -5.2f, -0.6f, -3.8f, -4.0f, 0.6f, 0xFFE87A38))
                    : List.of(
                    new Box(Anchor.BODY, -1.4f, 8.8f, 1.8f, 1.4f, 11.4f, 6.0f, 0xFF3FA69B),
                    new Box(Anchor.BODY, -1.0f, 9.2f, 5.8f, 1.0f, 11.2f, 10.0f, 0xFF256B65),
                    new Box(Anchor.BODY, -0.4f, 7.4f, 9.8f, 0.4f, 12.8f, 13.8f, 0xFFE87A38));
            case ALLAY -> head ? crestSpikes(0xFF4DD0E1, 0xFFCCF7FF, 0.85f) : wingPair(0xFF4DD0E1, 0xFFCCF7FF, 0.85f);
            case DOLPHIN -> head ? crestSpikes(0xFF5C8FB8, 0xFFC8DCEB, 0.80f) : paddleTail(0xFF5C8FB8, 0xFFC8DCEB, 1.05f);
            case DONKEY -> head ? ears(0xFF8E857B, 0xFF4A433D, 1.35f) : mammalTail(0xFF8E857B, 0xFF4A433D, 1.10f);
            case CAMEL -> head ? ears(0xFFD4A86A, 0xFF8C6239, 0.85f) : mammalTail(0xFFD4A86A, 0xFF8C6239, 1.00f);
            case LLAMA -> head ? ears(0xFFE8DEC8, 0xFF7D5A44, 1.20f) : mammalTail(0xFFE8DEC8, 0xFF7D5A44, 0.65f);
            case ELDER_GUARDIAN -> head ? crestSpikes(0xFFB4C5B9, 0xFF467378, 1.20f) : paddleTail(0xFFB4C5B9, 0xFF467378, 1.15f);
            case VEX -> head ? crestSpikes(0xFF7A94B0, 0xFFA8D8F0, 0.85f) : wingPair(0xFF7A94B0, 0xFFA8D8F0, 0.95f);
            case ENDERMITE -> head ? crestSpikes(0xFF5B3770, 0xFFA84AC9, 0.80f) : paddleTail(0xFF5B3770, 0xFFA84AC9, 0.85f);
            case POLAR_BEAR -> head ? ears(0xFFEDF2F7, 0xFFB8C7D6, 0.65f) : mammalTail(0xFFEDF2F7, 0xFFB8C7D6, 0.55f);
            case PANDA -> head ? ears(0xFF242629, 0xFFF2F2F2, 0.65f) : mammalTail(0xFFF2F2F2, 0xFF242629, 0.55f);
            case CHICKEN -> head ? crestSpikes(0xFFF4F4F4, 0xFFD93838, 0.75f) : wingPair(0xFFF4F4F4, 0xFFE2E2E2, 0.75f);
            case SPIDER -> head ? crestSpikes(0xFF2B2830, 0xFFB81D24, 0.85f) : mammalTail(0xFF2B2830, 0xFF453D4F, 0.90f);
            case ENDERMAN -> head ? crestSpikes(0xFF1B1624, 0xFFB84DFF, 0.95f) : paddleTail(0xFF1B1624, 0xFFB84DFF, 0.90f);
            case HORSE -> head ? ears(0xFF8C5332, 0xFF3B2314, 1.10f) : mammalTail(0xFF8C5332, 0xFF3B2314, 1.20f);
            case SLIME -> head ? crestSpikes(0xA66FCF57, 0x90A8F08A, 0.75f) : mammalTail(0xA66FCF57, 0x90A8F08A, 0.65f);
            case COW -> head ? ears(0xFF6B4A32, 0xFFE6DEC8, 0.85f) : mammalTail(0xFF6B4A32, 0xFFE6DEC8, 1.05f);
            case SQUID -> head ? crestSpikes(0xFF283D5C, 0xFF6B8BA8, 0.85f) : paddleTail(0xFF283D5C, 0xFF6B8BA8, 1.00f);
            case SALMON -> head ? crestSpikes(0xFFC85A4B, 0xFF8FA39E, 0.75f) : paddleTail(0xFFC85A4B, 0xFF8FA39E, 1.00f);
            case PUFFERFISH -> head ? crestSpikes(0xFFE8B838, 0xFFFFF3C4, 1.05f) : paddleTail(0xFFE8B838, 0xFFFFF3C4, 0.85f);
            case RABBIT -> head ? ears(0xFFBFA27A, 0xFFF5F2EB, 1.45f) : mammalTail(0xFFF5F2EB, 0xFFBFA27A, 0.45f);
            case ARMADILLO -> head ? ears(0xFFB57860, 0xFFD9A78B, 0.75f) : mammalTail(0xFFB57860, 0xFFD9A78B, 0.80f);
            case BLAZE -> head ? crestSpikes(0xFFF5A623, 0xFFE84A1C, 1.10f) : wingPair(0xFFF5A623, 0xFFE84A1C, 0.95f);
            case FOX -> head ? ears(0xFFE87A24, 0xFFF5F2EB, 0.95f) : mammalTail(0xFFE87A24, 0xFFF5F2EB, 1.15f);
            case PIG -> head ? ears(0xFFF2A2B0, 0xFFD9788A, 0.70f) : mammalTail(0xFFF2A2B0, 0xFFD9788A, 0.50f);
            case ENDER_DRAGON -> head ? List.of(
                    // Option (A): Additive swept-back Ender Dragon horns on top of head (keeps player face visible)
                    new Box(Anchor.HEAD, 1.6f, -10.4f, -0.6f, 3.6f, -7.8f, 1.4f, 0xFF1A1622),
                    new Box(Anchor.HEAD, 2.0f, -12.6f, 0.6f, 3.6f, -10.0f, 2.8f, 0xFF2E263B),
                    new Box(Anchor.HEAD, 2.4f, -13.8f, 2.4f, 3.5f, -11.8f, 4.4f, 0xFFD946EF),
                    new Box(Anchor.HEAD, -3.6f, -10.4f, -0.6f, -1.6f, -7.8f, 1.4f, 0xFF1A1622),
                    new Box(Anchor.HEAD, -3.6f, -12.6f, 0.6f, -2.0f, -10.0f, 2.8f, 0xFF2E263B),
                    new Box(Anchor.HEAD, -3.5f, -13.8f, 2.4f, -2.4f, -11.8f, 4.4f, 0xFFD946EF))
                    : paddleTail(0xFF1A1622, 0xFFD946EF, 1.25f);
            // The vanilla models of these have no tail, so this shape is what players see
            case TRADER_LLAMA -> head ? ears(0xFFE8DEC8, 0xFF7D5A44, 1.20f) : mammalTail(0xFFE8DEC8, 0xFF7D5A44, 0.65f);
            case SHEEP -> head ? ears(0xFFF1EDE4, 0xFFD8B8A6, 0.70f) : mammalTail(0xFFF1EDE4, 0xFFFFFFFF, 0.60f);
            case MOOSHROOM -> head ? ears(0xFFB3262B, 0xFFF2EDE6, 0.85f) : mammalTail(0xFFB3262B, 0xFFF2EDE6, 1.05f);
            case GOAT -> head ? ears(0xFFD9D2C3, 0xFF8A7B68, 1.00f) : mammalTail(0xFFD9D2C3, 0xFFF4F0E8, 0.55f);
            case DARK_OOZE -> head ? crestSpikes(0xFF210B33, 0xFF7B2CBF, 0.85f) : mammalTail(0xFF210B33, 0xFF7B2CBF, 0.80f);
            case WHITE_OOZE -> head ? crestSpikes(0xFFE8ECF4, 0xFFB8C4D8, 0.85f) : mammalTail(0xFFE8ECF4, 0xFFB8C4D8, 0.80f);
            default -> {
                int primary = genome.color();
                int accent = accentFor(genome);
                yield switch (genome.category()) {
                    case FLIER -> head ? crestSpikes(primary, accent, 0.85f) : wingPair(primary, accent, 0.9f);
                    case SWIMMER, ARMORED, CONSTRUCT, SPECIAL ->
                            head ? crestSpikes(primary, accent, 0.85f) : paddleTail(primary, accent, 1.0f);
                    case AGILE_LAND, AMBUSHER, DEFAULT_MISC, UNDEAD, HUMANOID ->
                            head ? ears(primary, accent, 0.9f) : mammalTail(primary, accent, 0.8f);
                };
            }
        };
    }

    // -------------------------------------------------------------------------
    // Reusable 8-template shape vocabulary (Head, Legs, Tail)
    // -------------------------------------------------------------------------

    private static List<Box> ears(int primary, int accent, float heightScale) {
        float h = 3.2f * heightScale;
        float topY = -7.8f - h;
        float innerTopY = -7.8f - (h * 0.72f);
        return List.of(
                new Box(Anchor.HEAD, 1.4f, topY, -1.0f, 3.6f, -7.8f, 0.9f, primary),
                new Box(Anchor.HEAD, 1.9f, innerTopY, -1.15f, 3.1f, -8.1f, -0.8f, accent),
                new Box(Anchor.HEAD, -3.6f, topY, -1.0f, -1.4f, -7.8f, 0.9f, primary),
                new Box(Anchor.HEAD, -3.1f, innerTopY, -1.15f, -1.9f, -8.1f, -0.8f, accent)
        );
    }

    private static List<Box> crestSpikes(int primary, int accent, float scale) {
        float crestH = 1.4f * scale;
        float spikeH = 2.2f * scale;
        float sideW = 1.8f * scale;
        return List.of(
                new Box(Anchor.HEAD, -0.9f, -7.8f - crestH, -2.0f, 0.9f, -7.8f, 2.4f, primary),
                new Box(Anchor.HEAD, -0.5f, -7.8f - crestH - spikeH, -1.1f, 0.5f, -7.8f - crestH + 0.2f, 0.0f, accent),
                new Box(Anchor.HEAD, -0.5f, -7.8f - crestH - spikeH * 0.85f, 0.9f, 0.5f, -7.8f - crestH + 0.2f, 2.0f, accent),
                new Box(Anchor.HEAD, 3.8f, -5.2f, -0.6f, 3.8f + sideW, -4.0f, 0.6f, accent),
                new Box(Anchor.HEAD, -3.8f - sideW, -5.2f, -0.6f, -3.8f, -4.0f, 0.6f, accent)
        );
    }

    private static List<Box> legFins(int primary, int accent, float scale) {
        float out = 1.5f * scale;
        float back = 1.2f * scale;
        return List.of(
                new Box(Anchor.LEFT_LEG, 1.9f, 5.4f, -0.5f, 1.9f + out, 10.6f, 1.7f, primary),
                new Box(Anchor.LEFT_LEG, 2.0f, 6.4f, 1.5f, 2.0f + out * 0.65f, 11.2f, 1.7f + back, accent),
                new Box(Anchor.RIGHT_LEG, -1.9f - out, 5.4f, -0.5f, -1.9f, 10.6f, 1.7f, primary),
                new Box(Anchor.RIGHT_LEG, -2.0f - out * 0.65f, 6.4f, 1.5f, -2.0f, 11.2f, 1.7f + back, accent)
        );
    }

    private static List<Box> legTufts(int primary, int accent, float scale) {
        float out = 0.9f * scale;
        float pawFwd = 1.1f * scale;
        return List.of(
                new Box(Anchor.LEFT_LEG, 1.9f, 7.6f, -1.0f, 1.9f + out, 11.6f, 1.8f, primary),
                new Box(Anchor.LEFT_LEG, -1.6f, 10.1f, -2.0f - pawFwd, 1.8f, 12.0f, -1.8f, accent),
                new Box(Anchor.RIGHT_LEG, -1.9f - out, 7.6f, -1.0f, -1.9f, 11.6f, 1.8f, primary),
                new Box(Anchor.RIGHT_LEG, -1.8f, 10.1f, -2.0f - pawFwd, 1.6f, 12.0f, -1.8f, accent)
        );
    }

    private static List<Box> armorPlates(int primary, int accent, float scale) {
        float spikeOut = 1.3f * scale;
        return List.of(
                new Box(Anchor.LEFT_LEG, -1.8f, 4.4f, -2.5f, 2.4f, 10.8f, 1.8f, primary),
                new Box(Anchor.LEFT_LEG, 2.3f, 5.6f, -0.5f, 2.3f + spikeOut, 6.7f, 0.5f, accent),
                new Box(Anchor.LEFT_LEG, 2.3f, 8.4f, -0.5f, 2.3f + spikeOut, 9.5f, 0.5f, accent),
                new Box(Anchor.RIGHT_LEG, -2.4f, 4.4f, -2.5f, 1.8f, 10.8f, 1.8f, primary),
                new Box(Anchor.RIGHT_LEG, -2.3f - spikeOut, 5.6f, -0.5f, -2.3f, 6.7f, 0.5f, accent),
                new Box(Anchor.RIGHT_LEG, -2.3f - spikeOut, 8.4f, -0.5f, -2.3f, 9.5f, 0.5f, accent)
        );
    }

    private static List<Box> wingPair(int primary, int accent, float scale) {
        float span = 7.2f * scale;
        float h = 5.4f * scale;
        return List.of(
                new Box(Anchor.BODY, 1.0f, 2.2f, 1.8f, 1.0f + span * 0.55f, 3.4f, 3.1f, accent),
                new Box(Anchor.BODY, 1.0f + span * 0.5f, 1.5f, 2.3f, 1.0f + span, 2.8f, 3.6f, accent),
                new Box(Anchor.BODY, 1.3f, 3.2f, 2.2f, 1.0f + span * 0.92f, 3.2f + h, 2.9f, primary),
                new Box(Anchor.BODY, -1.0f - span * 0.55f, 2.2f, 1.8f, -1.0f, 3.4f, 3.1f, accent),
                new Box(Anchor.BODY, -1.0f - span, 1.5f, 2.3f, -1.0f - span * 0.5f, 2.8f, 3.6f, accent),
                new Box(Anchor.BODY, -1.0f - span * 0.92f, 3.2f, 2.2f, -1.3f, 3.2f + h, 2.9f, primary)
        );
    }

    private static List<Box> paddleTail(int primary, int accent, float scale) {
        float seg1End = 1.8f + 4.0f * scale;
        float seg2End = seg1End + 3.8f * scale;
        float finEnd = seg2End + 3.4f * scale;
        float finHalfH = 2.4f * scale;
        return List.of(
                new Box(Anchor.BODY, -1.3f, 8.9f, 1.8f, 1.3f, 11.3f, seg1End, primary),
                new Box(Anchor.BODY, -0.95f, 9.3f, seg1End - 0.2f, 0.95f, 11.1f, seg2End, primary),
                new Box(Anchor.BODY, -0.4f, 10.2f - finHalfH, seg2End - 0.2f, 0.4f, 10.2f + finHalfH, finEnd, accent)
        );
    }

    private static List<Box> mammalTail(int primary, int accent, float lengthScale) {
        float baseLen = 4.2f * lengthScale;
        float tipLen = 3.2f * lengthScale;
        float z1 = 1.8f + baseLen;
        float z2 = z1 + tipLen;
        return List.of(
                new Box(Anchor.BODY, -1.1f, 9.0f, 1.8f, 1.1f, 11.2f, z1, primary),
                new Box(Anchor.BODY, -1.25f, 9.6f, z1 - 0.3f, 1.25f, 12.0f, z2, accent)
        );
    }
}
