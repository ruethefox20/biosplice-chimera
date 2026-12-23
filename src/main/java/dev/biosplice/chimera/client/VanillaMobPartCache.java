package dev.biosplice.chimera.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.biosplice.chimera.BioSpliceChimeraMod;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.EquipmentType;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Supplier;

/**
 * Bakes vanilla mob {@link ModelPart}s directly from MC 26.3's {@link ModelLayers} without needing live entities,
 * computes exact cuboid bounding boxes, and caches normalized replacement/additive limb entries per genome.
 * A genome or slot with no entry falls back to the shapes in {@link ChimeraAttachmentGeometry}.
 *
 * <p>Slots with a true 3D volumetric mob part set {@code hidePlayerPart = true} (hiding the vanilla player limb
 * in {@code ChimeraPlayerModelMixin}); limbless mobs and zero-thickness 2D planes use {@code hidePlayerPart = false}
 * so the real vanilla mob geometry attaches cleanly without leaving invisible player limbs.
 */
public final class VanillaMobPartCache {
    public enum AnimKind {
        NONE,
        TAIL,
        TAIL_CHAIN,
        WING_LEFT,
        WING_RIGHT,
        EAR_HEAD
    }

    public record ResolvedLimb(
            ModelPart part,
            Identifier texture,
            boolean hidePlayerPart,
            float scaleX,
            float scaleY,
            float scaleZ,
            float rotXDeg,
            float rotYDeg,
            float rotZDeg,
            float centerX,
            float centerY,
            float centerZ,
            float targetX,
            float targetY,
            float targetZ,
            AnimKind animKind,
            int chainIndex,
            ModelPart leftEar,
            ModelPart rightEar,
            int tint
    ) {
        public ResolvedLimb(
                ModelPart part, Identifier texture, boolean hidePlayerPart,
                float scaleX, float scaleY, float scaleZ, float rotXDeg, float rotYDeg, float rotZDeg,
                float centerX, float centerY, float centerZ, float targetX, float targetY, float targetZ,
                AnimKind animKind, int chainIndex, ModelPart leftEar, ModelPart rightEar) {
            this(part, texture, hidePlayerPart, scaleX, scaleY, scaleZ, rotXDeg, rotYDeg, rotZDeg,
                    centerX, centerY, centerZ, targetX, targetY, targetZ, animKind, chainIndex, leftEar, rightEar, -1);
        }

        boolean isTranslucent() {
            return tint >>> 24 != 0xFF;
        }

        /** Colors a gray texture, or makes any see-through (ARGB). */
        ResolvedLimb withTint(int argb) {
            return new ResolvedLimb(part, texture, hidePlayerPart,
                    scaleX, scaleY, scaleZ, rotXDeg, rotYDeg, rotZDeg,
                    centerX, centerY, centerZ, targetX, targetY, targetZ,
                    animKind, chainIndex, leftEar, rightEar, argb);
        }

        public ResolvedLimb withAnim(AnimKind kind, int chainIdx) {
            return new ResolvedLimb(part, texture, hidePlayerPart,
                    scaleX, scaleY, scaleZ, rotXDeg, rotYDeg, rotZDeg,
                    centerX, centerY, centerZ, targetX, targetY, targetZ,
                    kind, chainIdx, leftEar, rightEar, tint);
        }

        /** Another model part drawn in exactly the same place; only the first layer of a slot matters for hiding. */
        ResolvedLimb withPart(ModelPart otherPart, Identifier otherTexture) {
            return new ResolvedLimb(otherPart, otherTexture, hidePlayerPart,
                    scaleX, scaleY, scaleZ, rotXDeg, rotYDeg, rotZDeg,
                    centerX, centerY, centerZ, targetX, targetY, targetZ,
                    animKind, chainIndex, null, null, tint);
        }

        public ResolvedLimb withEars(ModelPart left, ModelPart right) {
            return new ResolvedLimb(part, texture, hidePlayerPart,
                    scaleX, scaleY, scaleZ, rotXDeg, rotYDeg, rotZDeg,
                    centerX, centerY, centerZ, targetX, targetY, targetZ,
                    AnimKind.EAR_HEAD, chainIndex, left, right, tint);
        }

        /** Applies normalization (center -> scale -> orient -> place at target player limb center) in pixel space. */
        public void applyTransform(PoseStack poseStack) {
            final float px = 1.0f / 16.0f;
            poseStack.translate(targetX * px, targetY * px, targetZ * px);
            if (rotXDeg != 0f || rotYDeg != 0f || rotZDeg != 0f) {
                Matrix4f rot = new Matrix4f();
                if (rotXDeg != 0f) rot.rotate(Axis.XP.rotationDegrees(rotXDeg));
                if (rotYDeg != 0f) rot.rotate(Axis.YP.rotationDegrees(rotYDeg));
                if (rotZDeg != 0f) rot.rotate(Axis.ZP.rotationDegrees(rotZDeg));
                poseStack.mulPose(rot);
            }
            poseStack.scale(scaleX, scaleY, scaleZ);
            poseStack.translate(-centerX * px, -centerY * px, -centerZ * px);
        }
    }

    private static final int WIND_TINT = 0xD0FFFFFF;

    // Verified MC 26.3 vanilla entity textures
    private static final Identifier TEX_AXOLOTL = tex("axolotl/axolotl_lucy.png");
    private static final Identifier TEX_BAT = tex("bat/bat.png");
    private static final Identifier TEX_FROG = tex("frog/frog_temperate.png");
    private static final Identifier TEX_PARROT = tex("parrot/parrot_red_blue.png");
    private static final Identifier TEX_CAT = tex("cat/cat_tabby.png");
    private static final Identifier TEX_WOLF = tex("wolf/wolf.png");
    private static final Identifier TEX_GUARDIAN = tex("guardian/guardian.png");
    private static final Identifier TEX_ELDER_GUARDIAN = tex("guardian/guardian_elder.png");
    private static final Identifier TEX_ALLAY = tex("allay/allay.png");
    private static final Identifier TEX_DOLPHIN = tex("dolphin/dolphin.png");
    private static final Identifier TEX_DONKEY = tex("horse/donkey.png");
    private static final Identifier TEX_HORSE = tex("horse/horse_chestnut.png");
    private static final Identifier TEX_CAMEL = tex("camel/camel.png");
    private static final Identifier TEX_LLAMA = tex("llama/llama_creamy.png");
    private static final Identifier TEX_VEX = tex("illager/vex.png");
    private static final Identifier TEX_ENDERMITE = tex("endermite/endermite.png");
    private static final Identifier TEX_POLAR_BEAR = tex("bear/polarbear.png");
    private static final Identifier TEX_PANDA = tex("panda/panda.png");
    private static final Identifier TEX_CHICKEN = tex("chicken/chicken_temperate.png");
    private static final Identifier TEX_BLAZE = tex("blaze/blaze.png");
    private static final Identifier TEX_SQUID = tex("squid/squid.png");
    private static final Identifier TEX_SALMON = tex("fish/salmon.png");
    private static final Identifier TEX_PUFFERFISH = tex("fish/pufferfish.png");
    private static final Identifier TEX_RABBIT = tex("rabbit/rabbit_brown.png");
    private static final Identifier TEX_ARMADILLO = tex("armadillo/armadillo.png");
    private static final Identifier TEX_SPIDER = tex("spider/spider.png");
    private static final Identifier TEX_COW = tex("cow/cow_temperate.png");
    private static final Identifier TEX_SLIME = tex("slime/slime.png");
    private static final Identifier TEX_ENDERMAN = tex("enderman/enderman.png");
    private static final Identifier TEX_FOX = tex("fox/fox.png");
    private static final Identifier TEX_PIG = tex("pig/pig_temperate.png");
    private static final Identifier TEX_MULE = tex("horse/mule.png");
    private static final Identifier TEX_TRADER_LLAMA_DECOR = tex("equipment/llama_body/trader_llama.png");
    private static final Identifier TEX_OCELOT = tex("cat/ocelot.png");
    private static final Identifier TEX_SHEEP = tex("sheep/sheep.png");
    private static final Identifier TEX_SHEEP_WOOL = tex("sheep/sheep_wool.png");
    private static final Identifier TEX_MOOSHROOM = tex("cow/mooshroom_red.png");
    private static final Identifier TEX_RED_MUSHROOM = Identifier.withDefaultNamespace("textures/block/red_mushroom.png");
    private static final Identifier TEX_GOAT = tex("goat/goat.png");
    private static final Identifier TEX_CAVE_SPIDER = tex("spider/cave_spider.png");
    private static final Identifier TEX_GLOW_SQUID = tex("squid/glow_squid.png");
    private static final Identifier TEX_ZOMBIE = tex("zombie/zombie.png");
    private static final Identifier TEX_HUSK = tex("zombie/husk.png");
    private static final Identifier TEX_DROWNED = tex("zombie/drowned.png");
    private static final Identifier TEX_DROWNED_OUTER = tex("zombie/drowned_outer_layer.png");
    private static final Identifier TEX_ZOMBIE_VILLAGER = tex("zombie_villager/zombie_villager.png");
    private static final Identifier TEX_ZOMBIE_VILLAGER_PLAINS = tex("zombie_villager/type/plains.png");
    private static final Identifier TEX_ZOMBIFIED_PIGLIN = tex("piglin/zombified_piglin.png");
    private static final Identifier TEX_SKELETON = tex("skeleton/skeleton.png");
    private static final Identifier TEX_STRAY = tex("skeleton/stray.png");
    private static final Identifier TEX_STRAY_OVERLAY = tex("skeleton/stray_overlay.png");
    private static final Identifier TEX_BOGGED = tex("skeleton/bogged.png");
    private static final Identifier TEX_BOGGED_OVERLAY = tex("skeleton/bogged_overlay.png");
    private static final Identifier TEX_PARCHED = tex("skeleton/parched.png");
    private static final Identifier TEX_WITHER_SKELETON = tex("skeleton/wither_skeleton.png");
    private static final Identifier TEX_SKELETON_HORSE = tex("horse/horse_skeleton.png");
    private static final Identifier TEX_ZOMBIE_HORSE = tex("horse/horse_zombie.png");
    private static final Identifier TEX_CAMEL_HUSK = tex("camel/camel_husk.png");
    private static final Identifier TEX_VILLAGER = tex("villager/villager.png");
    private static final Identifier TEX_VILLAGER_PLAINS = tex("villager/type/plains.png");
    private static final Identifier TEX_WANDERING_TRADER = tex("wandering_trader/wandering_trader.png");
    private static final Identifier TEX_WITCH = tex("witch/witch.png");
    private static final Identifier TEX_PILLAGER = tex("illager/pillager.png");
    private static final Identifier TEX_VINDICATOR = tex("illager/vindicator.png");
    private static final Identifier TEX_EVOKER = tex("illager/evoker.png");
    private static final Identifier TEX_ILLUSIONER = tex("illager/illusioner.png");
    private static final Identifier TEX_COD = tex("fish/cod.png");
    private static final Identifier TEX_TROPICAL_FISH = tex("fish/tropical_b.png");
    private static final Identifier TEX_TROPICAL_FISH_PATTERN = tex("fish/tropical_b_pattern_2.png");
    private static final Identifier TEX_TADPOLE = tex("tadpole/tadpole.png");
    private static final Identifier TEX_TURTLE = tex("turtle/turtle.png");
    private static final Identifier TEX_NAUTILUS = tex("nautilus/nautilus.png");
    private static final Identifier TEX_ZOMBIE_NAUTILUS = tex("nautilus/zombie_nautilus.png");
    private static final Identifier TEX_PIGLIN = tex("piglin/piglin.png");
    private static final Identifier TEX_PIGLIN_BRUTE = tex("piglin/piglin_brute.png");
    private static final Identifier TEX_HOGLIN = tex("hoglin/hoglin.png");
    private static final Identifier TEX_ZOGLIN = tex("hoglin/zoglin.png");
    private static final Identifier TEX_STRIDER = tex("strider/strider.png");
    private static final Identifier TEX_RAVAGER = tex("illager/ravager.png");
    private static final Identifier TEX_SNIFFER = tex("sniffer/sniffer.png");
    private static final Identifier TEX_BEE = tex("bee/bee.png");
    private static final Identifier TEX_PHANTOM = tex("phantom/phantom.png");
    private static final Identifier TEX_BREEZE = tex("breeze/breeze.png");
    private static final Identifier TEX_BREEZE_WIND = tex("breeze/breeze_wind.png");
    private static final Identifier TEX_GHAST = tex("ghast/ghast.png");
    private static final Identifier TEX_HAPPY_GHAST = tex("ghast/happy_ghast.png");
    private static final Identifier TEX_IRON_GOLEM = tex("iron_golem/iron_golem.png");
    private static final Identifier TEX_SNOW_GOLEM = tex("snow_golem/snow_golem.png");
    private static final Identifier TEX_COPPER_GOLEM = tex("copper_golem/copper_golem.png");
    private static final Identifier TEX_SILVERFISH = tex("silverfish/silverfish.png");
    private static final Identifier TEX_MAGMA_CUBE = tex("slime/magmacube.png");
    private static final Identifier TEX_SULFUR_CUBE_INNER = tex("sulfur_cube/sulfur_cube_inner.png");
    private static final Identifier TEX_SULFUR_CUBE_OUTER = tex("sulfur_cube/sulfur_cube_outer.png");
    private static final Identifier TEX_CREEPER = tex("creeper/creeper.png");
    private static final Identifier TEX_CREAKING = tex("creaking/creaking.png");
    private static final Identifier TEX_SHULKER = tex("shulker/shulker.png");
    private static final Identifier TEX_WARDEN = tex("warden/warden.png");
    private static final Identifier TEX_WITHER = tex("wither/wither.png");
    private static final Identifier TEX_PIG_SADDLE = tex("equipment/pig_saddle/saddle.png");
    private static final Identifier TEX_HORSE_SADDLE = tex("equipment/horse_saddle/saddle.png");
    private static final Identifier TEX_ENDER_DRAGON = tex("enderdragon/dragon.png");
    /** Original-art scale/plate overlay painted only inside the dragon body box's UV faces (tools/gen_dragon_overlay.py). */
    private static final Identifier TEX_DRAGON_SCALE_OVERLAY =
            Identifier.fromNamespaceAndPath(BioSpliceChimeraMod.MOD_ID, "textures/entity/dragon_scale_overlay.png");

    /** Ender Dragon hull scale (dragon-local X / Y=depth after roll / Z=height after roll). */
    private static final float DRAGON_HULL_SX = 0.28f;
    private static final float DRAGON_HULL_SY = 0.20f;
    private static final float DRAGON_HULL_SZ = 0.18f;

    private static final Map<Genome, Map<BodySlot, List<ResolvedLimb>>> CACHE = new EnumMap<>(Genome.class);
    private static ResolvedLimb pigSaddleLimb;
    private static ResolvedLimb horseSaddleLimb;
    private static boolean initialized = false;

    private VanillaMobPartCache() {
    }

    private static Identifier tex(String subPath) {
        return Identifier.withDefaultNamespace("textures/entity/" + subPath);
    }

    public static void init(EntityRendererProvider.Context context) {
        if (initialized || context == null) {
            return;
        }
        initialized = true;
        CACHE.clear();

        bake(Genome.SPIDER, () -> registerSpider(context, Genome.SPIDER, ModelLayers.SPIDER, TEX_SPIDER));
        bake(Genome.WOLF, () -> registerWolf(context));
        bake(Genome.GUARDIAN, () -> registerGuardianFamily(context, Genome.GUARDIAN, ModelLayers.GUARDIAN, TEX_GUARDIAN));
        bake(Genome.ELDER_GUARDIAN, () -> registerGuardianFamily(context, Genome.ELDER_GUARDIAN, ModelLayers.ELDER_GUARDIAN, TEX_ELDER_GUARDIAN));
        bake(Genome.FOX, () -> registerFox(context));
        bake(Genome.CAT, () -> registerCat(context, Genome.CAT, ModelLayers.CAT, TEX_CAT));
        bake(Genome.HORSE, () -> registerEquine(context, Genome.HORSE, ModelLayers.HORSE, TEX_HORSE));
        bake(Genome.DONKEY, () -> registerEquine(context, Genome.DONKEY, ModelLayers.DONKEY, TEX_DONKEY));
        bake(Genome.CAMEL, () -> registerCamel(context, Genome.CAMEL, TEX_CAMEL));
        bake(Genome.LLAMA, () -> registerLlama(context, Genome.LLAMA, ModelLayers.LLAMA, TEX_LLAMA));
        bake(Genome.COW, () -> registerCow(context, Genome.COW, ModelLayers.COW, TEX_COW));
        bake(Genome.PIG, () -> registerPig(context));
        bake(Genome.POLAR_BEAR, () -> registerPolarBear(context));
        bake(Genome.PANDA, () -> registerPanda(context));
        bake(Genome.RABBIT, () -> registerRabbit(context));
        bake(Genome.FROG, () -> registerFrog(context));
        bake(Genome.ENDERMAN, () -> registerHumanoid(context, Genome.ENDERMAN, ModelLayers.ENDERMAN, TEX_ENDERMAN,
                // 30px limbs squeezed to the player's 12px so they don't sink into the floor
                1.30f, 0.42f, 1.35f, 0.41f));
        bake(Genome.AXOLOTL, () -> registerAxolotl(context));
        bake(Genome.BAT, () -> registerBat(context));
        bake(Genome.PARROT, () -> registerParrot(context));
        bake(Genome.CHICKEN, () -> registerChicken(context));
        bake(Genome.ALLAY, () -> registerSpiritFlier(context, Genome.ALLAY, ModelLayers.ALLAY, TEX_ALLAY));
        bake(Genome.VEX, () -> registerSpiritFlier(context, Genome.VEX, ModelLayers.VEX, TEX_VEX));
        bake(Genome.DOLPHIN, () -> registerDolphin(context));
        bake(Genome.SQUID, () -> registerSquid(context, Genome.SQUID, ModelLayers.SQUID, TEX_SQUID));
        bake(Genome.SALMON, () -> registerSalmon(context));
        bake(Genome.PUFFERFISH, () -> registerPufferfish(context));
        bake(Genome.BLAZE, () -> registerBlaze(context));
        bake(Genome.ENDERMITE, () -> registerEndermite(context));
        bake(Genome.ARMADILLO, () -> registerArmadillo(context));
        bake(Genome.SLIME, () -> registerSlime(context));
        bake(Genome.ENDER_DRAGON, () -> registerEnderDragon(context));
        bake(Genome.MULE, () -> registerEquine(context, Genome.MULE, ModelLayers.MULE, TEX_MULE));
        bake(Genome.TRADER_LLAMA, () -> {
            registerLlama(context, Genome.TRADER_LLAMA, ModelLayers.TRADER_LLAMA, TEX_LLAMA);
            putQuadrupedOverlay(context, Genome.TRADER_LLAMA, ModelLayers.LLAMA_DECOR, TEX_TRADER_LLAMA_DECOR);
        });
        bake(Genome.OCELOT, () -> registerCat(context, Genome.OCELOT, ModelLayers.OCELOT, TEX_OCELOT));
        bake(Genome.SHEEP, () -> registerSheep(context));
        bake(Genome.MOOSHROOM, () -> {
            registerCow(context, Genome.MOOSHROOM, ModelLayers.MOOSHROOM, TEX_MOOSHROOM);
            putMushrooms(Genome.MOOSHROOM);
        });
        bake(Genome.GOAT, () -> registerGoat(context));
        bake(Genome.CAVE_SPIDER, () -> registerSpider(context, Genome.CAVE_SPIDER, ModelLayers.CAVE_SPIDER, TEX_CAVE_SPIDER));
        bake(Genome.GLOW_SQUID, () -> registerSquid(context, Genome.GLOW_SQUID, ModelLayers.GLOW_SQUID, TEX_GLOW_SQUID));
        bake(Genome.ZOMBIE, () -> registerPlayerSized(context, Genome.ZOMBIE, ModelLayers.ZOMBIE, TEX_ZOMBIE));
        bake(Genome.HUSK, () -> registerPlayerSized(context, Genome.HUSK, ModelLayers.HUSK, TEX_HUSK));
        bake(Genome.DROWNED, () -> {
            registerPlayerSized(context, Genome.DROWNED, ModelLayers.DROWNED, TEX_DROWNED);
            putHumanoidOverlay(context, Genome.DROWNED, ModelLayers.DROWNED_OUTER_LAYER, TEX_DROWNED_OUTER);
        });
        bake(Genome.ZOMBIE_VILLAGER, () -> {
            registerPlayerSized(context, Genome.ZOMBIE_VILLAGER, ModelLayers.ZOMBIE_VILLAGER, TEX_ZOMBIE_VILLAGER);
            putClothes(Genome.ZOMBIE_VILLAGER, TEX_ZOMBIE_VILLAGER_PLAINS,
                    (slot, name) -> bakeChild(context, ModelLayers.ZOMBIE_VILLAGER, name));
        });
        bake(Genome.ZOMBIFIED_PIGLIN, () ->
                registerPlayerSized(context, Genome.ZOMBIFIED_PIGLIN, ModelLayers.ZOMBIFIED_PIGLIN, TEX_ZOMBIFIED_PIGLIN));
        bake(Genome.GIANT, () -> registerGiant(context));
        bake(Genome.SKELETON, () -> registerPlayerSized(context, Genome.SKELETON, ModelLayers.SKELETON, TEX_SKELETON));
        bake(Genome.STRAY, () -> {
            registerPlayerSized(context, Genome.STRAY, ModelLayers.STRAY, TEX_STRAY);
            putHumanoidOverlay(context, Genome.STRAY, ModelLayers.STRAY_OUTER_LAYER, TEX_STRAY_OVERLAY);
        });
        bake(Genome.BOGGED, () -> {
            registerPlayerSized(context, Genome.BOGGED, ModelLayers.BOGGED, TEX_BOGGED);
            putHumanoidOverlay(context, Genome.BOGGED, ModelLayers.BOGGED_OUTER_LAYER, TEX_BOGGED_OVERLAY);
        });
        bake(Genome.PARCHED, () -> registerPlayerSized(context, Genome.PARCHED, ModelLayers.PARCHED, TEX_PARCHED));
        bake(Genome.WITHER_SKELETON, () ->
                registerPlayerSized(context, Genome.WITHER_SKELETON, ModelLayers.WITHER_SKELETON, TEX_WITHER_SKELETON));
        bake(Genome.SKELETON_HORSE, () -> {
            registerEquine(context, Genome.SKELETON_HORSE, ModelLayers.SKELETON_HORSE, TEX_SKELETON_HORSE);
            // Its tail is there in the model but transparent in the texture -> stub tail from ChimeraAttachmentGeometry
            CACHE.get(Genome.SKELETON_HORSE).remove(BodySlot.TAIL);
        });
        bake(Genome.ZOMBIE_HORSE, () -> registerEquine(context, Genome.ZOMBIE_HORSE, ModelLayers.ZOMBIE_HORSE, TEX_ZOMBIE_HORSE));
        // The Camel Husk is the Camel's model in another skin
        bake(Genome.CAMEL_HUSK, () -> registerCamel(context, Genome.CAMEL_HUSK, TEX_CAMEL_HUSK));
        bake(Genome.VILLAGER, () -> {
            registerRobed(context, Genome.VILLAGER, ModelLayers.VILLAGER, TEX_VILLAGER);
            putClothes(Genome.VILLAGER, TEX_VILLAGER_PLAINS, (slot, name) -> robedPart(context, ModelLayers.VILLAGER, slot, name));
        });
        bake(Genome.WANDERING_TRADER, () ->
                registerRobed(context, Genome.WANDERING_TRADER, ModelLayers.WANDERING_TRADER, TEX_WANDERING_TRADER));
        bake(Genome.WITCH, () -> registerRobed(context, Genome.WITCH, ModelLayers.WITCH, TEX_WITCH));
        bake(Genome.PILLAGER, () -> registerIllager(context, Genome.PILLAGER, ModelLayers.PILLAGER, TEX_PILLAGER));
        bake(Genome.VINDICATOR, () -> registerIllager(context, Genome.VINDICATOR, ModelLayers.VINDICATOR, TEX_VINDICATOR));
        bake(Genome.EVOKER, () -> registerIllager(context, Genome.EVOKER, ModelLayers.EVOKER, TEX_EVOKER));
        // The only illager that wears its hood
        bake(Genome.ILLUSIONER, () -> registerPlayerSized(context, Genome.ILLUSIONER, ModelLayers.ILLUSIONER, TEX_ILLUSIONER));
        bake(Genome.COD, () -> registerCod(context));
        bake(Genome.TROPICAL_FISH, () -> {
            // Vanilla colors these two gray textures; a common one is orange with white stripes
            putTropicalFish(context, ModelLayers.TROPICAL_FISH_LARGE, TEX_TROPICAL_FISH, 1.0f, 0xFFF9801D);
            putTropicalFish(context, ModelLayers.TROPICAL_FISH_LARGE_PATTERN, TEX_TROPICAL_FISH_PATTERN, 1.01f, 0xFFF9FFFE);
        });
        bake(Genome.TADPOLE, () -> registerTadpole(context));
        bake(Genome.TURTLE, () -> registerTurtle(context));
        bake(Genome.NAUTILUS, () -> registerNautilus(context, Genome.NAUTILUS, ModelLayers.NAUTILUS, TEX_NAUTILUS));
        bake(Genome.ZOMBIE_NAUTILUS, () ->
                registerNautilus(context, Genome.ZOMBIE_NAUTILUS, ModelLayers.ZOMBIE_NAUTILUS, TEX_ZOMBIE_NAUTILUS));
        bake(Genome.PIGLIN, () -> registerPlayerSized(context, Genome.PIGLIN, ModelLayers.PIGLIN, TEX_PIGLIN));
        bake(Genome.PIGLIN_BRUTE, () ->
                registerPlayerSized(context, Genome.PIGLIN_BRUTE, ModelLayers.PIGLIN_BRUTE, TEX_PIGLIN_BRUTE));
        bake(Genome.HOGLIN, () -> registerHoglin(context, Genome.HOGLIN, ModelLayers.HOGLIN, TEX_HOGLIN));
        bake(Genome.ZOGLIN, () -> registerHoglin(context, Genome.ZOGLIN, ModelLayers.ZOGLIN, TEX_ZOGLIN));
        bake(Genome.STRIDER, () -> registerStrider(context));
        bake(Genome.RAVAGER, () -> registerRavager(context));
        bake(Genome.SNIFFER, () -> registerSniffer(context));
        bake(Genome.BEE, () -> registerBee(context));
        bake(Genome.PHANTOM, () -> registerPhantom(context));
        bake(Genome.BREEZE, () -> registerBreeze(context));
        bake(Genome.GHAST, () -> registerGhast(context, Genome.GHAST, ModelLayers.GHAST, TEX_GHAST));
        bake(Genome.HAPPY_GHAST, () -> registerGhast(context, Genome.HAPPY_GHAST, ModelLayers.HAPPY_GHAST, TEX_HAPPY_GHAST, "body"));
        bake(Genome.IRON_GOLEM, () -> registerIronGolem(context));
        bake(Genome.SNOW_GOLEM, () -> registerSnowGolem(context));
        bake(Genome.COPPER_GOLEM, () -> registerCopperGolem(context));
        bake(Genome.SILVERFISH, () -> registerSilverfish(context));
        bake(Genome.MAGMA_CUBE, () -> putCube(Genome.MAGMA_CUBE, () -> bakeRoot(context, ModelLayers.MAGMA_CUBE), TEX_MAGMA_CUBE, 8f, 1f, -1));
        bake(Genome.SULFUR_CUBE, () -> {
            putCube(Genome.SULFUR_CUBE, () -> bakeChild(context, ModelLayers.SULFUR_CUBE_INNER, "cube"), TEX_SULFUR_CUBE_INNER, 16f, 0.88f, -1);
            putCube(Genome.SULFUR_CUBE, () -> bakeChild(context, ModelLayers.SULFUR_CUBE, "cube"), TEX_SULFUR_CUBE_OUTER, 18f, 1f, WIND_TINT);
        });
        bake(Genome.CREEPER, () -> registerCreeper(context));
        bake(Genome.CREAKING, () -> registerCreaking(context));
        bake(Genome.SHULKER, () -> registerShulker(context));
        bake(Genome.WARDEN, () -> registerWarden(context));
        bake(Genome.WITHER, () -> registerWither(context));
        try {
            registerSaddles(context);
        } catch (Throwable t) {
            BioSpliceChimeraMod.LOGGER.error("Failed to bake Chimera saddles", t);
        }

        BioSpliceChimeraMod.LOGGER.info("Baked vanilla mob limb replacements for {} genomes.", CACHE.size());
    }

    /** One mob failing to bake (say, a changed vanilla model) must not cost the others: it alone gets fallback shapes. */
    private static void bake(Genome genome, Runnable register) {
        try {
            register.run();
        } catch (Throwable t) {
            CACHE.remove(genome);
            BioSpliceChimeraMod.LOGGER.error("Failed to bake {} parts, using fallback shapes", genome.getSerializedName(), t);
        }
    }

    public static List<ResolvedLimb> getAll(BodySlot slot, Genome genome) {
        if (slot == null || genome == null) {
            return Collections.emptyList();
        }
        Map<BodySlot, List<ResolvedLimb>> bySlot = CACHE.get(genome);
        if (bySlot == null) {
            return Collections.emptyList();
        }
        List<ResolvedLimb> list = bySlot.get(slot);
        return list != null ? list : Collections.emptyList();
    }

    public static boolean shouldHidePlayerPart(BodySlot slot, Genome genome) {
        for (ResolvedLimb limb : getAll(slot, genome)) {
            if (limb.hidePlayerPart()) {
                return true;
            }
        }
        return false;
    }

    /** Returns the baked vanilla saddle overlay for the given saddle-eligible Torso genome. */
    public static ResolvedLimb getSaddleFor(Genome torsoGenome) {
        if (!EquipmentType.SADDLE.isCompatibleWith(torsoGenome)) {
            return null;
        }
        return torsoGenome == Genome.PIG ? pigSaddleLimb : horseSaddleLimb;
    }

    // -------------------------------------------------------------------------
    // 1. Verified Test Trio + Elder Guardian
    // -------------------------------------------------------------------------

    private static void registerSpider(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        put(genome, BodySlot.HEAD,
                buildFit(bakeChild(ctx, layer, "head"), tex, true,
                        8f, 8f, 8f, 0f, 0f, 0f, 0f, -4f, 0f, false));
        put(genome, BodySlot.TORSO,
                buildFit(bakeChild(ctx, layer, "body0"), tex, true,
                        8f, 11f, 5f, 0f, 0f, 0f, 0f, 6f, 0f, false));
        put(genome, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, layer, "left_front_leg"), tex, true,
                        0.75f, 1.35f, 1.35f, 0f, 0f, 90f, 1.0f, 4.0f, 0f));
        put(genome, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, layer, "right_front_leg"), tex, true,
                        0.75f, 1.35f, 1.35f, 0f, 0f, -90f, -1.0f, 4.0f, 0f));
        put(genome, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, layer, "left_hind_leg"), tex, true,
                        0.75f, 1.45f, 1.45f, 0f, 0f, 90f, 0.0f, 6.0f, 0f));
        put(genome, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, layer, "right_hind_leg"), tex, true,
                        0.75f, 1.45f, 1.45f, 0f, 0f, -90f, 0.0f, 6.0f, 0f));
        put(genome, BodySlot.TAIL,
                buildManual(bakeChild(ctx, layer, "body1"), tex, false,
                        0.68f, 0.68f, 0.68f, -12f, 0f, 0f, 0f, 9.5f, 6.2f));
    }

    private static void registerWolf(EntityRendererProvider.Context ctx) {
        put(Genome.WOLF, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.WOLF, "head"), TEX_WOLF, true,
                        8.5f, 8.5f, 8.5f, 0f, 0f, 0f, 0f, -4f, -0.5f, true));
        put(Genome.WOLF, BodySlot.TORSO,
                buildFit(bakeChild(ctx, ModelLayers.WOLF, "body"), TEX_WOLF, true,
                        8f, 12f, 5.5f, 0f, 0f, 0f, 0f, 6f, 0f, false));
        putQuadrupedLimbs(ctx, Genome.WOLF, ModelLayers.WOLF, TEX_WOLF, 1.45f, 1.40f, 1.45f, 1.55f, 1.48f, 1.55f);
        put(Genome.WOLF, BodySlot.TAIL,
                buildManual(bakeChild(ctx, ModelLayers.WOLF, "tail"), TEX_WOLF, false,
                        1.15f, 1.15f, 1.15f, 58f, 0f, 0f, 0f, 10.5f, 5.2f));
    }

    private static void registerGuardianFamily(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        ModelPart headCopy = hideChildren(bakeChild(ctx, layer, "head"), "tail0");
        put(genome, BodySlot.HEAD,
                buildManual(headCopy, tex, true, 0.52f, 0.52f, 0.52f, 0f, 0f, 0f, 0f, -4.2f, 0f));

        ModelPart torsoCopy = hideChildren(bakeChild(ctx, layer, "head"), "tail0");
        put(genome, BodySlot.TORSO,
                buildManual(torsoCopy, tex, true, 0.50f, 0.65f, 0.36f, 0f, 0f, 0f, 0f, 6.0f, 0f));

        put(genome, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, layer, "head", "spike0"), tex, false, 0.70f, 0.70f, 0.70f, 0f, 0f, -65f, 3.0f, 5.0f, 0f));
        put(genome, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, layer, "head", "spike1"), tex, false, 0.70f, 0.70f, 0.70f, 0f, 0f, 65f, -3.0f, 5.0f, 0f));
        put(genome, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, layer, "head", "spike2"), tex, false, 0.72f, 0.72f, 0.72f, 0f, 0f, -70f, 2.4f, 7.0f, 0f));
        put(genome, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, layer, "head", "spike3"), tex, false, 0.72f, 0.72f, 0.72f, 0f, 0f, 70f, -2.4f, 7.0f, 0f));
        put(genome, BodySlot.TAIL,
                buildManual(bakeChild(ctx, layer, "head", "tail0"), tex, false, 0.68f, 0.68f, 0.68f, 0f, 0f, 0f, 0f, 9.8f, 7.0f));
    }

    // -------------------------------------------------------------------------
    // 2. Clean 1:1 Quadrupeds & Humanoids (incl. Fox)
    // -------------------------------------------------------------------------

    /** Front legs become arms, hind legs become legs. Scales are arm x/y/z, then leg x/y/z. */
    private static void putQuadrupedLimbs(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex,
            float ax, float ay, float az, float lx, float ly, float lz) {
        putLimbs(ctx, genome, layer, tex, "left_front_leg", "right_front_leg", "left_hind_leg", "right_hind_leg",
                ax, ay, az, lx, ly, lz);
    }

    /** Four limbs that replace the player's, each centred on the limb it replaces. */
    private static void putLimbs(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex,
            String leftArm, String rightArm, String leftLeg, String rightLeg,
            float ax, float ay, float az, float lx, float ly, float lz) {
        put(genome, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, layer, leftArm), tex, true, ax, ay, az, 0f, 0f, 0f, 1.0f, 4.0f, 0f));
        put(genome, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, layer, rightArm), tex, true, ax, ay, az, 0f, 0f, 0f, -1.0f, 4.0f, 0f));
        put(genome, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, layer, leftLeg), tex, true, lx, ly, lz, 0f, 0f, 0f, 0.0f, 6.0f, 0f));
        put(genome, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, layer, rightLeg), tex, true, lx, ly, lz, 0f, 0f, 0f, 0.0f, 6.0f, 0f));
    }

    private static void registerFox(EntityRendererProvider.Context ctx) {
        // Fox: head(8x6x6)+nose+ears, body(6x11x6), legs(2x6x2), body/tail(4x9x5)
        put(Genome.FOX, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.FOX, "head"), TEX_FOX, true,
                        8.5f, 8.0f, 8.5f, 0f, 0f, 0f, 0f, -4.0f, -0.5f, true));
        put(Genome.FOX, BodySlot.TORSO,
                buildFit(hideChildren(bakeChild(ctx, ModelLayers.FOX, "body"), "tail"), TEX_FOX, true,
                        8f, 12f, 5.5f, 0f, 0f, 0f, 0f, 6.0f, 0f, false));
        putQuadrupedLimbs(ctx, Genome.FOX, ModelLayers.FOX, TEX_FOX, 1.45f, 1.75f, 1.45f, 1.55f, 1.85f, 1.55f);
        put(Genome.FOX, BodySlot.TAIL,
                buildManual(bakeChild(ctx, ModelLayers.FOX, "body", "tail"), TEX_FOX, false,
                        0.95f, 0.95f, 0.95f, 65f, 0f, 0f, 0f, 10.2f, 6.0f));
    }

    private static void registerCat(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        put(genome, BodySlot.HEAD,
                buildFit(bakeChild(ctx, layer, "head"), tex, true,
                        8.2f, 8.2f, 8.2f, 0f, 0f, 0f, 0f, -4.0f, 0f, true));
        put(genome, BodySlot.TORSO,
                buildFit(bakeChild(ctx, layer, "body"), tex, true,
                        7.5f, 12f, 5.0f, 0f, 0f, 0f, 0f, 6.0f, 0f, false));
        putQuadrupedLimbs(ctx, genome, layer, tex, 1.35f, 1.15f, 1.35f, 1.45f, 1.80f, 1.45f);
        put(genome, BodySlot.TAIL,
                buildManual(bakeChild(ctx, layer, "tail1"), tex, false,
                        1.15f, 1.25f, 1.15f, 70f, 0f, 0f, 0f, 9.8f, 6.0f));
    }

    private static void registerEquine(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        put(genome, BodySlot.HEAD,
                buildFit(bakeChild(ctx, layer, "head_parts"), tex, true,
                        8.0f, 9.0f, 9.0f, 0f, 0f, 0f, 0f, -4.5f, -1.0f, true));
        put(genome, BodySlot.TORSO,
                buildFit(hideChildren(bakeChild(ctx, layer, "body"), "tail", "left_chest", "right_chest"), tex, true,
                        8.5f, 12f, 5.5f, 90f, 0f, 0f, 0f, 6.0f, 0f, false));
        putQuadrupedLimbs(ctx, genome, layer, tex, 0.90f, 1.05f, 0.90f, 0.95f, 1.08f, 0.95f);
        put(genome, BodySlot.TAIL,
                buildManual(bakeChild(ctx, layer, "body", "tail"), tex, false, 0.80f, 0.80f, 0.80f, 32f, 0f, 0f, 0f, 11.0f, 4.2f));
    }

    private static void registerCamel(EntityRendererProvider.Context ctx, Genome genome, Identifier tex) {
        put(genome, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.CAMEL, "body", "head"), tex, true,
                        9.0f, 9.5f, 10.0f, 0f, 0f, 0f, 0f, -4.5f, -1.5f, true));
        put(genome, BodySlot.TORSO,
                buildFit(hideChildren(bakeChild(ctx, ModelLayers.CAMEL, "body"), "head", "tail"), tex, true,
                        8.5f, 12f, 6.0f, 90f, 0f, 0f, 0f, 6.0f, 0f, false));
        putQuadrupedLimbs(ctx, genome, ModelLayers.CAMEL, tex, 0.72f, 0.56f, 0.72f, 0.78f, 0.57f, 0.78f);
        put(genome, BodySlot.TAIL,
                buildManual(bakeChild(ctx, ModelLayers.CAMEL, "body", "tail"), tex, false, 0.85f, 0.80f, 0.85f, 25f, 0f, 0f, 0f, 11.2f, 3.8f));
    }

    private static void registerLlama(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        put(genome, BodySlot.HEAD,
                buildFit(bakeChild(ctx, layer, "head"), tex, true,
                        8.5f, 10.5f, 8.5f, 0f, 0f, 0f, 0f, -5.0f, -0.5f, true));
        put(genome, BodySlot.TORSO,
                buildFit(bakeChild(ctx, layer, "body"), tex, true,
                        8.5f, 12f, 5.5f, 0f, 0f, 0f, 0f, 6.0f, 0f, false));
        putQuadrupedLimbs(ctx, genome, layer, tex, 0.88f, 0.84f, 0.88f, 0.92f, 0.86f, 0.92f);
        // LlamaModel has no tail part -> falls through cleanly to ChimeraAttachmentGeometry stub tail
    }

    private static void registerCow(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        put(genome, BodySlot.HEAD,
                buildFit(bakeChild(ctx, layer, "head"), tex, true,
                        8.5f, 8.5f, 8.0f, 0f, 0f, 0f, 0f, -4.0f, -0.5f, true));
        // Strip CowModel's secondary udder cube (/body[1], 4x6x1 at z:-8..-7) so the humanoid torso shows clean hide only
        put(genome, BodySlot.TORSO,
                buildFit(keepOnlyFirstCube(bakeChild(ctx, layer, "body")), tex, true,
                        8.5f, 12f, 5.5f, 0f, 0f, 0f, 0f, 6.0f, 0f, false));
        putQuadrupedLimbs(ctx, genome, layer, tex, 0.92f, 0.96f, 0.92f, 0.96f, 1.00f, 0.96f);
        // CowModel has no tail part -> falls through to ChimeraAttachmentGeometry tufted cow tail
    }

    private static void registerPig(EntityRendererProvider.Context ctx) {
        // Pig: head(8x8x8)+snout(4x3x1), single clean body(10x16x8), legs(4x6x4)
        put(Genome.PIG, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.PIG, "head"), TEX_PIG, true,
                        8.5f, 8.5f, 9.0f, 0f, 0f, 0f, 0f, -4.0f, -0.5f, true));
        put(Genome.PIG, BodySlot.TORSO,
                buildFit(bakeChild(ctx, ModelLayers.PIG, "body"), TEX_PIG, true,
                        8.5f, 12.0f, 5.5f, 0f, 0f, 0f, 0f, 6.0f, 0f, false));
        putQuadrupedLimbs(ctx, Genome.PIG, ModelLayers.PIG, TEX_PIG, 0.92f, 1.70f, 0.92f, 0.96f, 1.80f, 0.96f);
        // PigModel has no tail part -> falls through to ChimeraAttachmentGeometry curly pink stub tail
    }

    private static void registerSheep(EntityRendererProvider.Context ctx) {
        // Sheep: head(6x6x8), body(8x16x6), legs(4x12x4), plus the thicker wool model on top (its head leaves the face bare)
        put(Genome.SHEEP, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.SHEEP, "head"), TEX_SHEEP, true,
                        8.0f, 8.0f, 9.0f, 0f, 0f, 0f, 0f, -4.0f, -0.5f, true));
        put(Genome.SHEEP, BodySlot.TORSO,
                buildFit(bakeChild(ctx, ModelLayers.SHEEP, "body"), TEX_SHEEP, true,
                        7.5f, 11.5f, 4.5f, 0f, 0f, 0f, 0f, 6.0f, 0f, false));
        putQuadrupedLimbs(ctx, Genome.SHEEP, ModelLayers.SHEEP, TEX_SHEEP, 0.88f, 0.96f, 0.88f, 0.92f, 1.00f, 0.92f);
        putQuadrupedOverlay(ctx, Genome.SHEEP, ModelLayers.SHEEP_WOOL, TEX_SHEEP_WOOL);
        // SheepModel has no tail part -> falls through to stub tail
    }

    private static void registerGoat(EntityRendererProvider.Context ctx) {
        // Goat: head = ears + beard with the muzzle and horns as children
        ModelPart head = bakeChild(ctx, ModelLayers.GOAT, "head");
        ResolvedLimb headLimb = buildPosed(head, TEX_GOAT, true, 0.95f, 0.95f, 0.95f, 0f, 0f, 0f, 0f, -5.0f, -1.0f);
        put(Genome.GOAT, BodySlot.HEAD, headLimb);
        // The underside of the muzzle, bare skin that the mob's neck hides, is the back of the head here: cover it with
        // fur from the back of the same texture
        ModelPart fur = new ModelPart(List.of(new ModelPart.Cube(7, 1, -3f, 3f, -8f, 5f, 1f, 10f,
                0.05f, 0.05f, 0.05f, false, 64f, 64f, EnumSet.allOf(Direction.class))), Map.of());
        fur.loadPose(head.getChild("nose").storePose());
        put(Genome.GOAT, BodySlot.HEAD, headLimb.withPart(new ModelPart(List.of(), Map.of("fur", fur)), TEX_GOAT));
        // Body lies along Z: stand it up with the chest at the top and the spine at the back
        put(Genome.GOAT, BodySlot.TORSO,
                buildFit(bakeChild(ctx, ModelLayers.GOAT, "body"), TEX_GOAT, true,
                        8.5f, 6.3f, 12.0f, -90f, 0f, 0f, 0f, 6.0f, 0f, false));
        putQuadrupedLimbs(ctx, Genome.GOAT, ModelLayers.GOAT, TEX_GOAT, 1.20f, 1.20f, 1.20f, 1.28f, 1.85f, 1.28f);
        // GoatModel has no tail part -> falls through to stub tail
    }

    private static final Map<BodySlot, String> QUADRUPED_PARTS = Map.of(
            BodySlot.HEAD, "head", BodySlot.TORSO, "body",
            BodySlot.LEFT_ARM, "left_front_leg", BodySlot.RIGHT_ARM, "right_front_leg",
            BodySlot.LEFT_LEG, "left_hind_leg", BodySlot.RIGHT_LEG, "right_hind_leg");
    private static final Map<BodySlot, String> HUMANOID_PARTS = Map.of(
            BodySlot.HEAD, "head", BodySlot.TORSO, "body",
            BodySlot.LEFT_ARM, "left_arm", BodySlot.RIGHT_ARM, "right_arm",
            BodySlot.LEFT_LEG, "left_leg", BodySlot.RIGHT_LEG, "right_leg");

    private static void putQuadrupedOverlay(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        putOverlay(ctx, genome, layer, tex, QUADRUPED_PARTS);
    }

    private static void putHumanoidOverlay(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        putOverlay(ctx, genome, layer, tex, HUMANOID_PARTS);
    }

    /** Adds the parts of a second model or texture (wool, trader decor, clothes) exactly over the parts already put. */
    private static void putOverlay(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex, Map<BodySlot, String> parts) {
        parts.forEach((slot, name) -> {
            ModelPart part = bakeChild(ctx, layer, name);
            if (part != null) {
                put(genome, slot, getAll(slot, genome).getFirst().withPart(part, tex));
            }
        });
    }

    /** Red mushrooms like the mob's: one on the head, two growing out of the back. */
    private static void putMushrooms(Genome genome) {
        put(genome, BodySlot.HEAD, buildAnchored(mushroom(), TEX_RED_MUSHROOM, false,
                0.45f, 0.45f, 0.45f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, -6.6f, 0.5f));
        put(genome, BodySlot.TORSO, buildAnchored(mushroom(), TEX_RED_MUSHROOM, false,
                0.55f, 0.55f, 0.55f, -10f, 0f, 0f, 0f, 0f, 0f, 2.0f, 6.0f, 3.2f));
        put(genome, BodySlot.TORSO, buildAnchored(mushroom(), TEX_RED_MUSHROOM, false,
                0.48f, 0.48f, 0.48f, -10f, 0f, 0f, 0f, 0f, 0f, -2.0f, 10.0f, 3.2f));
    }

    /** Two crossed 16x16 planes standing on the origin, like the block model. Each side of a plane is its own quad. */
    private static ModelPart mushroom() {
        Map<String, ModelPart> planes = new HashMap<>();
        for (int i = 0; i < 4; i++) {
            ModelPart plane = new ModelPart(List.of(new ModelPart.Cube(0, 0, -8f, -16f, 0f, 16f, 16f, 0f,
                    0f, 0f, 0f, false, 16f, 16f, Set.of(Direction.NORTH))), Map.of());
            plane.setRotation(0f, (float) Math.toRadians(45 + 90 * i), 0f);
            planes.put("plane" + i, plane);
        }
        return new ModelPart(List.of(), planes);
    }

    private static void registerSaddles(EntityRendererProvider.Context ctx) {
        // Pig Saddle: ModelLayers.PIG_SADDLE /body wraps cleanly over the Pig Torso
        pigSaddleLimb = buildFit(bakeChild(ctx, ModelLayers.PIG_SADDLE, "body"), TEX_PIG_SADDLE, false,
                8.9f, 12.4f, 5.9f, 0f, 0f, 0f, 0f, 6.0f, 0f, false);
        // Horse/Donkey/Mule/Camel Saddle: standalone /body/saddle (10x9x9) oriented upright over equine/camel torso
        horseSaddleLimb = buildFit(bakeChild(ctx, ModelLayers.HORSE_SADDLE, "body", "saddle"), TEX_HORSE_SADDLE, false,
                8.9f, 7.6f, 6.1f, 90f, 0f, 0f, 0f, 5.5f, 0.25f, false);
    }

    private static void registerPolarBear(EntityRendererProvider.Context ctx) {
        put(Genome.POLAR_BEAR, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.POLAR_BEAR, "head"), TEX_POLAR_BEAR, true,
                        8.5f, 8.5f, 9.0f, 0f, 0f, 0f, 0f, -4.0f, -0.5f, true));
        put(Genome.POLAR_BEAR, BodySlot.TORSO,
                buildFit(bakeChild(ctx, ModelLayers.POLAR_BEAR, "body"), TEX_POLAR_BEAR, true,
                        8.8f, 12f, 6.0f, 0f, 0f, 0f, 0f, 6.0f, 0f, false));
        putQuadrupedLimbs(ctx, Genome.POLAR_BEAR, ModelLayers.POLAR_BEAR, TEX_POLAR_BEAR, 0.92f, 1.15f, 0.72f, 0.95f, 1.18f, 0.65f);
        // PolarBearModel has no tail part -> falls through to stub tail
    }

    private static void registerPanda(EntityRendererProvider.Context ctx) {
        put(Genome.PANDA, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.PANDA, "head"), TEX_PANDA, true,
                        9.0f, 8.5f, 8.5f, 0f, 0f, 0f, 0f, -4.0f, 0f, true));
        put(Genome.PANDA, BodySlot.TORSO,
                buildFit(bakeChild(ctx, ModelLayers.PANDA, "body"), TEX_PANDA, true,
                        8.8f, 12f, 6.0f, 0f, 0f, 0f, 0f, 6.0f, 0f, false));
        putQuadrupedLimbs(ctx, Genome.PANDA, ModelLayers.PANDA, TEX_PANDA, 0.68f, 1.25f, 0.68f, 0.70f, 1.30f, 0.70f);
        // PandaModel has no tail part -> falls through to stub tail
    }

    private static void registerRabbit(EntityRendererProvider.Context ctx) {
        put(Genome.RABBIT, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.RABBIT, "body", "head"), TEX_RABBIT, true,
                        8.0f, 10.0f, 8.0f, 0f, 0f, 0f, 0f, -5.0f, 0f, true));
        put(Genome.RABBIT, BodySlot.TORSO,
                buildFit(hideChildren(bakeChild(ctx, ModelLayers.RABBIT, "body"), "head", "tail", "frontlegs"), TEX_RABBIT, true,
                        8.0f, 11.5f, 5.5f, 90f, 0f, 0f, 0f, 6.0f, 0f, false));
        // Rabbit front legs are small (2x4x2) -> capped scale at 1.85x
        put(Genome.RABBIT, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.RABBIT, "body", "frontlegs", "left_front_leg"), TEX_RABBIT, true,
                        1.45f, 1.85f, 1.45f, 0f, 0f, 0f, 1.0f, 4.0f, 0f));
        put(Genome.RABBIT, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.RABBIT, "body", "frontlegs", "right_front_leg"), TEX_RABBIT, true,
                        1.45f, 1.85f, 1.45f, 0f, 0f, 0f, -1.0f, 4.0f, 0f));
        put(Genome.RABBIT, BodySlot.LEFT_LEG,
                buildFit(bakeChild(ctx, ModelLayers.RABBIT, "backlegs", "left_hind_leg"), TEX_RABBIT, true,
                        4.0f, 11.0f, 5.0f, 0f, 0f, 0f, 0.0f, 6.0f, 0f, false));
        put(Genome.RABBIT, BodySlot.RIGHT_LEG,
                buildFit(bakeChild(ctx, ModelLayers.RABBIT, "backlegs", "right_hind_leg"), TEX_RABBIT, true,
                        4.0f, 11.0f, 5.0f, 0f, 0f, 0f, 0.0f, 6.0f, 0f, false));
        put(Genome.RABBIT, BodySlot.TAIL,
                buildManual(bakeChild(ctx, ModelLayers.RABBIT, "body", "tail"), TEX_RABBIT, false,
                        1.0f, 1.0f, 1.0f, 0f, 0f, 0f, 0f, 10.2f, 3.6f));
    }

    private static void registerFrog(EntityRendererProvider.Context ctx) {
        put(Genome.FROG, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.FROG, "root", "body", "head"), TEX_FROG, true,
                        8.5f, 7.5f, 9.0f, 0f, 0f, 0f, 0f, -4.0f, 0f, true));
        put(Genome.FROG, BodySlot.TORSO,
                buildFit(hideChildren(bakeChild(ctx, ModelLayers.FROG, "root", "body"),
                                "head", "left_arm", "right_arm", "tongue", "croaking_body"), TEX_FROG, true,
                        8.0f, 11.5f, 5.0f, 90f, 0f, 0f, 0f, 6.0f, 0f, false));
        put(Genome.FROG, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.FROG, "root", "body", "left_arm"), TEX_FROG, true,
                        1.25f, 1.85f, 1.10f, 0f, 0f, 0f, 1.0f, 4.5f, 0f));
        put(Genome.FROG, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.FROG, "root", "body", "right_arm"), TEX_FROG, true,
                        1.25f, 1.85f, 1.10f, 0f, 0f, 0f, -1.0f, 4.5f, 0f));
        put(Genome.FROG, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.FROG, "root", "left_leg"), TEX_FROG, true,
                        1.15f, 1.85f, 1.05f, 0f, 0f, 0f, 0.0f, 6.5f, 0f));
        put(Genome.FROG, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.FROG, "root", "right_leg"), TEX_FROG, true,
                        1.15f, 1.85f, 1.05f, 0f, 0f, 0f, 0.0f, 6.5f, 0f));
        // FrogModel has no tail part -> falls through to stub tail
    }

    /** Standard biped layer: 8x8x8 head and 8x12x4 body fit as they are; limbs are scaled to the player's 12px. */
    private static void registerHumanoid(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex,
            float armWidth, float armHeight, float legWidth, float legHeight) {
        put(genome, BodySlot.HEAD,
                buildManual(bakeChild(ctx, layer, "head"), tex, true, 1.0f, 1.0f, 1.0f, 0f, 0f, 0f, 0f, -4.0f, 0f));
        put(genome, BodySlot.TORSO,
                buildManual(bakeChild(ctx, layer, "body"), tex, true, 1.0f, 1.0f, 1.0f, 0f, 0f, 0f, 0f, 6.0f, 0f));
        putLimbs(ctx, genome, layer, tex, "left_arm", "right_arm", "left_leg", "right_leg",
                armWidth, armHeight, armWidth, legWidth, legHeight, legWidth);
    }

    /** Mobs built exactly like the player: every part keeps its own size and hangs on the joint it replaces. */
    private static void registerPlayerSized(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        HUMANOID_PARTS.forEach((slot, name) -> put(genome, slot, buildAnchored(bakeChild(ctx, layer, name), tex, true,
                1f, 1f, 1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)));
    }

    /**
     * The clothes use the same model as the skin, so they have to be a little larger: at the same size it is up to
     * chance which of the two shows. Folded sleeves are stretched to arms like in {@link #registerRobed}.
     */
    private static void putClothes(Genome genome, Identifier tex, BiFunction<BodySlot, String, ModelPart> parts) {
        float s = 1.03f;
        boolean folded = genome == Genome.VILLAGER;
        HUMANOID_PARTS.forEach((slot, name) -> {
            float x = slot == BodySlot.LEFT_ARM ? 1f : slot == BodySlot.RIGHT_ARM ? -1f : 0f;
            float y = slot == BodySlot.HEAD ? -5f : slot.isArm() ? 4f : 6f;
            boolean sleeve = folded && slot.isArm();
            put(genome, slot, buildAnchored(parts.apply(slot, name), tex, true, s, sleeve ? 1.5f * s : s, s,
                    0f, 0f, 0f, sleeve ? 6f * x : x, sleeve ? 2f : y, 0f, x, y, 0f));
        });
    }

    private static void registerGiant(EntityRendererProvider.Context ctx) {
        // The Giant is a Zombie six times the size: same parts, as bulky as they can be on a player's joints
        Genome g = Genome.GIANT;
        ModelLayerLocation layer = ModelLayers.GIANT;
        put(g, BodySlot.HEAD, buildAnchored(bakeChild(ctx, layer, "head"), TEX_ZOMBIE, true,
                1.2f, 1.2f, 1.2f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f));
        put(g, BodySlot.TORSO, buildAnchored(bakeChild(ctx, layer, "body"), TEX_ZOMBIE, true,
                1.2f, 1.0f, 1.5f, 0f, 0f, 0f, 0f, 6f, 0f, 0f, 6f, 0f));
        put(g, BodySlot.LEFT_ARM, buildAnchored(bakeChild(ctx, layer, "left_arm"), TEX_ZOMBIE, true,
                1.4f, 1.1f, 1.4f, 0f, 0f, 0f, -1f, -2f, 0f, -0.2f, -2.2f, 0f));
        put(g, BodySlot.RIGHT_ARM, buildAnchored(bakeChild(ctx, layer, "right_arm"), TEX_ZOMBIE, true,
                1.4f, 1.1f, 1.4f, 0f, 0f, 0f, 1f, -2f, 0f, 0.2f, -2.2f, 0f));
        put(g, BodySlot.LEFT_LEG, buildAnchored(bakeChild(ctx, layer, "left_leg"), TEX_ZOMBIE, true,
                1.25f, 1.0f, 1.3f, 0f, 0f, 0f, 0f, 6f, 0f, 0.5f, 6f, 0f));
        put(g, BodySlot.RIGHT_LEG, buildAnchored(bakeChild(ctx, layer, "right_leg"), TEX_ZOMBIE, true,
                1.25f, 1.0f, 1.3f, 0f, 0f, 0f, 0f, 6f, 0f, -0.5f, 6f, 0f));
    }

    // -------------------------------------------------------------------------
    // 3. Fliers, Swimmers, Limbless & Additive Fallback Mobs
    // -------------------------------------------------------------------------

    private static void registerAxolotl(EntityRendererProvider.Context ctx) {
        put(Genome.AXOLOTL, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.AXOLOTL, "body", "head"), TEX_AXOLOTL, true,
                        9.0f, 7.5f, 8.0f, 0f, 0f, 0f, 0f, -4.0f, 0f, true));
        put(Genome.AXOLOTL, BodySlot.TORSO,
                buildFit(hideChildren(bakeChild(ctx, ModelLayers.AXOLOTL, "body"),
                                "head", "tail", "left_front_leg", "right_front_leg", "left_hind_leg", "right_hind_leg"),
                        TEX_AXOLOTL, true, 8.0f, 11.5f, 5.0f, 90f, 0f, 0f, 0f, 6.0f, 0f, false));
        // Axolotl legs are 0px-thick 2D planes -> additive forearm/calf fins (keep player limbs visible!)
        put(Genome.AXOLOTL, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.AXOLOTL, "body", "left_front_leg"), TEX_AXOLOTL, false,
                        1.10f, 1.10f, 1.10f, 0f, 90f, 0f, 3.0f, 5.0f, 0.5f));
        put(Genome.AXOLOTL, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.AXOLOTL, "body", "right_front_leg"), TEX_AXOLOTL, false,
                        1.10f, 1.10f, 1.10f, 0f, -90f, 0f, -3.0f, 5.0f, 0.5f));
        put(Genome.AXOLOTL, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.AXOLOTL, "body", "left_hind_leg"), TEX_AXOLOTL, false,
                        1.10f, 1.10f, 1.10f, 0f, 90f, 0f, 2.4f, 7.5f, 0.5f));
        put(Genome.AXOLOTL, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.AXOLOTL, "body", "right_hind_leg"), TEX_AXOLOTL, false,
                        1.10f, 1.10f, 1.10f, 0f, -90f, 0f, -2.4f, 7.5f, 0.5f));
        put(Genome.AXOLOTL, BodySlot.TAIL,
                buildManual(bakeChild(ctx, ModelLayers.AXOLOTL, "body", "tail"), TEX_AXOLOTL, false,
                        1.0f, 1.1f, 1.0f, -10f, 0f, 0f, 0f, 10.0f, 7.8f));
    }

    private static void registerBat(EntityRendererProvider.Context ctx) {
        put(Genome.BAT, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.BAT, "head"), TEX_BAT, true,
                        8.0f, 8.5f, 7.5f, 0f, 0f, 0f, 0f, -4.2f, 0f, true));
        put(Genome.BAT, BodySlot.TORSO,
                buildFit(hideChildren(bakeChild(ctx, ModelLayers.BAT, "body"), "feet", "left_wing", "right_wing"),
                        TEX_BAT, true, 8.0f, 11.5f, 4.5f, 0f, 0f, 0f, 0f, 6.0f, 0f, false));
        // Bat wings & feet are 2D planes -> additive overlays on arms/legs/back
        put(Genome.BAT, BodySlot.LEFT_ARM,
                withAnim(buildManual(bakeChild(ctx, ModelLayers.BAT, "body", "left_wing"), TEX_BAT, false,
                        1.0f, 1.0f, 1.0f, 0f, 25f, 0f, 4.5f, 4.0f, 1.5f), AnimKind.WING_LEFT));
        put(Genome.BAT, BodySlot.RIGHT_ARM,
                withAnim(buildManual(bakeChild(ctx, ModelLayers.BAT, "body", "right_wing"), TEX_BAT, false,
                        1.0f, 1.0f, 1.0f, 0f, -25f, 0f, -4.5f, 4.0f, 1.5f), AnimKind.WING_RIGHT));
        put(Genome.BAT, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.BAT, "body", "feet"), TEX_BAT, false,
                        1.35f, 1.35f, 1.35f, 0f, 0f, 0f, 0.0f, 11.2f, -1.8f));
        put(Genome.BAT, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.BAT, "body", "feet"), TEX_BAT, false,
                        1.35f, 1.35f, 1.35f, 0f, 0f, 0f, 0.0f, 11.2f, -1.8f));
        put(Genome.BAT, BodySlot.TAIL,
                withAnim(buildManual(bakeChild(ctx, ModelLayers.BAT, "body", "left_wing"), TEX_BAT, false,
                        1.25f, 1.25f, 1.25f, 0f, 15f, 0f, 0.0f, 5.0f, 3.0f), AnimKind.WING_LEFT));
    }

    private static void registerParrot(EntityRendererProvider.Context ctx) {
        put(Genome.PARROT, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.PARROT, "head"), TEX_PARROT, true,
                        7.5f, 9.0f, 7.5f, 0f, 0f, 0f, 0f, -4.5f, 0f, true));
        put(Genome.PARROT, BodySlot.TORSO,
                buildFit(bakeChild(ctx, ModelLayers.PARROT, "body"), TEX_PARROT, true,
                        7.5f, 11.5f, 5.0f, 0f, 0f, 0f, 0f, 6.0f, 0f, false));
        put(Genome.PARROT, BodySlot.LEFT_ARM,
                withAnim(buildManual(bakeChild(ctx, ModelLayers.PARROT, "left_wing"), TEX_PARROT, true,
                        1.65f, 1.85f, 1.35f, 0f, 0f, 0f, 1.0f, 4.0f, 0f), AnimKind.WING_LEFT));
        put(Genome.PARROT, BodySlot.RIGHT_ARM,
                withAnim(buildManual(bakeChild(ctx, ModelLayers.PARROT, "right_wing"), TEX_PARROT, true,
                        1.65f, 1.85f, 1.35f, 0f, 0f, 0f, -1.0f, 4.0f, 0f), AnimKind.WING_RIGHT));
        // Parrot legs are tiny 1x2x1 -> additive talons capped at 1.85x (keeps player legs visible, avoids 6x blocky stretch)
        put(Genome.PARROT, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.PARROT, "left_leg"), TEX_PARROT, false,
                        1.85f, 1.85f, 1.85f, 0f, 0f, 0f, 0.0f, 10.6f, -2.2f));
        put(Genome.PARROT, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.PARROT, "right_leg"), TEX_PARROT, false,
                        1.85f, 1.85f, 1.85f, 0f, 0f, 0f, 0.0f, 10.6f, -2.2f));
        put(Genome.PARROT, BodySlot.TAIL,
                buildManual(bakeChild(ctx, ModelLayers.PARROT, "tail"), TEX_PARROT, false,
                        1.45f, 1.65f, 1.45f, 55f, 0f, 0f, 0f, 10.2f, 5.2f));
    }

    private static void registerChicken(EntityRendererProvider.Context ctx) {
        put(Genome.CHICKEN, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.CHICKEN, "head"), TEX_CHICKEN, true,
                        8.0f, 8.5f, 8.0f, 0f, 0f, 0f, 0f, -4.0f, -0.5f, true));
        put(Genome.CHICKEN, BodySlot.TORSO,
                buildFit(bakeChild(ctx, ModelLayers.CHICKEN, "body"), TEX_CHICKEN, true,
                        8.0f, 11.5f, 5.5f, 0f, 0f, 0f, 0f, 6.0f, 0f, false));
        put(Genome.CHICKEN, BodySlot.LEFT_ARM,
                withAnim(buildManual(bakeChild(ctx, ModelLayers.CHICKEN, "left_wing"), TEX_CHICKEN, true,
                        1.65f, 1.85f, 1.10f, 0f, 0f, 0f, 1.0f, 4.0f, 0f), AnimKind.WING_LEFT));
        put(Genome.CHICKEN, BodySlot.RIGHT_ARM,
                withAnim(buildManual(bakeChild(ctx, ModelLayers.CHICKEN, "right_wing"), TEX_CHICKEN, true,
                        1.65f, 1.85f, 1.10f, 0f, 0f, 0f, -1.0f, 4.0f, 0f), AnimKind.WING_RIGHT));
        put(Genome.CHICKEN, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.CHICKEN, "left_leg"), TEX_CHICKEN, true,
                        1.25f, 1.85f, 1.25f, 0f, 0f, 0f, 0.0f, 6.5f, 0f));
        put(Genome.CHICKEN, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.CHICKEN, "right_leg"), TEX_CHICKEN, true,
                        1.25f, 1.85f, 1.25f, 0f, 0f, 0f, 0.0f, 6.5f, 0f));
        // ChickenModel has no tail -> falls through to white feather wing fan on back
    }

    private static void registerSpiritFlier(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        put(genome, BodySlot.HEAD,
                buildFit(bakeChild(ctx, layer, "root", "head"), tex, true,
                        8.0f, 8.0f, 8.0f, 0f, 0f, 0f, 0f, -4.0f, 0f, true));
        put(genome, BodySlot.TORSO,
                buildFit(hideChildren(bakeChild(ctx, layer, "root", "body"),
                                "left_arm", "right_arm", "left_wing", "right_wing"), tex, true,
                        7.5f, 11.5f, 4.5f, 0f, 0f, 0f, 0f, 6.0f, 0f, false));
        put(genome, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, layer, "root", "body", "left_arm"), tex, true,
                        1.65f, 1.85f, 1.50f, 0f, 0f, 0f, 1.0f, 4.0f, 0f));
        put(genome, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, layer, "root", "body", "right_arm"), tex, true,
                        1.65f, 1.85f, 1.50f, 0f, 0f, 0f, -1.0f, 4.0f, 0f));
        // Allay/Vex have no legs or tail -> wing wisps additively on legs & back
        put(genome, BodySlot.LEFT_LEG,
                withAnim(buildManual(bakeChild(ctx, layer, "root", "body", "left_wing"), tex, false,
                        0.85f, 0.85f, 0.85f, 0f, 20f, 0f, 2.2f, 7.5f, 2.5f), AnimKind.WING_LEFT));
        put(genome, BodySlot.RIGHT_LEG,
                withAnim(buildManual(bakeChild(ctx, layer, "root", "body", "right_wing"), tex, false,
                        0.85f, 0.85f, 0.85f, 0f, -20f, 0f, -2.2f, 7.5f, 2.5f), AnimKind.WING_RIGHT));
        put(genome, BodySlot.TAIL,
                withAnim(buildManual(bakeChild(ctx, layer, "root", "body", "left_wing"), tex, false,
                        1.25f, 1.25f, 1.25f, 0f, 15f, 0f, 0.0f, 4.5f, 4.5f), AnimKind.WING_LEFT));
    }

    private static void registerDolphin(EntityRendererProvider.Context ctx) {
        put(Genome.DOLPHIN, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.DOLPHIN, "body", "head"), TEX_DOLPHIN, true,
                        8.5f, 8.0f, 9.0f, 0f, 0f, 0f, 0f, -4.0f, -0.5f, true));
        put(Genome.DOLPHIN, BodySlot.TORSO,
                buildFit(hideChildren(bakeChild(ctx, ModelLayers.DOLPHIN, "body"),
                                "head", "left_fin", "right_fin", "tail", "back_fin"), TEX_DOLPHIN, true,
                        8.0f, 12.0f, 5.5f, 90f, 0f, 0f, 0f, 6.0f, 0f, false));
        put(Genome.DOLPHIN, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.DOLPHIN, "body", "left_fin"), TEX_DOLPHIN, false,
                        0.95f, 0.95f, 0.95f, 0f, 0f, 0f, 2.8f, 5.0f, 1.5f));
        put(Genome.DOLPHIN, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.DOLPHIN, "body", "right_fin"), TEX_DOLPHIN, false,
                        0.95f, 0.95f, 0.95f, 0f, 0f, 0f, -2.8f, 5.0f, 1.5f));
        put(Genome.DOLPHIN, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.DOLPHIN, "body", "left_fin"), TEX_DOLPHIN, false,
                        0.90f, 0.90f, 0.90f, 0f, 0f, 0f, 2.2f, 7.5f, 1.5f));
        put(Genome.DOLPHIN, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.DOLPHIN, "body", "right_fin"), TEX_DOLPHIN, false,
                        0.90f, 0.90f, 0.90f, 0f, 0f, 0f, -2.2f, 7.5f, 1.5f));
        put(Genome.DOLPHIN, BodySlot.TAIL,
                buildManual(bakeChild(ctx, ModelLayers.DOLPHIN, "body", "tail"), TEX_DOLPHIN, false,
                        0.85f, 0.85f, 0.85f, -10f, 0f, 0f, 0f, 10.0f, 6.8f));
    }

    private static void registerSquid(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        // Squid: mantle body(12x16x12), 8x tentacles(2x18x2) -> Y-compressed tentacles as arms/legs/tail
        put(genome, BodySlot.HEAD,
                buildManual(bakeChild(ctx, layer, "body"), tex, true, 0.58f, 0.55f, 0.58f, 0f, 0f, 0f, 0f, -4.5f, 0f));
        put(genome, BodySlot.TORSO,
                buildManual(bakeChild(ctx, layer, "body"), tex, true, 0.65f, 0.72f, 0.45f, 0f, 0f, 0f, 0f, 6.0f, 0f));
        put(genome, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, layer, "tentacle0"), tex, true, 1.35f, 0.65f, 1.35f, 0f, 0f, 0f, 1.0f, 4.0f, 0f));
        put(genome, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, layer, "tentacle1"), tex, true, 1.35f, 0.65f, 1.35f, 0f, 0f, 0f, -1.0f, 4.0f, 0f));
        put(genome, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, layer, "tentacle2"), tex, true, 1.45f, 0.66f, 1.45f, 0f, 0f, 0f, 0.0f, 6.0f, 0f));
        put(genome, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, layer, "tentacle3"), tex, true, 1.45f, 0.66f, 1.45f, 0f, 0f, 0f, 0.0f, 6.0f, 0f));
        put(genome, BodySlot.TAIL,
                buildManual(bakeChild(ctx, layer, "tentacle4"), tex, false, 1.20f, 0.65f, 1.20f, 55f, 0f, 0f, 0f, 10.5f, 5.5f));
    }

    private static void registerSalmon(EntityRendererProvider.Context ctx) {
        put(Genome.SALMON, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.SALMON, "head"), TEX_SALMON, true,
                        6.5f, 7.5f, 7.5f, 0f, 0f, 0f, 0f, -4.0f, 0f, true));
        put(Genome.SALMON, BodySlot.TORSO,
                buildFit(bakeChild(ctx, ModelLayers.SALMON, "body_front"), TEX_SALMON, true,
                        7.5f, 11.5f, 5.0f, 90f, 0f, 0f, 0f, 6.0f, 0f, false));
        put(Genome.SALMON, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.SALMON, "left_fin"), TEX_SALMON, false, 1.4f, 1.4f, 1.4f, 0f, 0f, 35f, 3.0f, 5.0f, 0f));
        put(Genome.SALMON, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.SALMON, "right_fin"), TEX_SALMON, false, 1.4f, 1.4f, 1.4f, 0f, 0f, -35f, -3.0f, 5.0f, 0f));
        put(Genome.SALMON, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.SALMON, "left_fin"), TEX_SALMON, false, 1.4f, 1.4f, 1.4f, 0f, 0f, 35f, 2.4f, 7.5f, 0f));
        put(Genome.SALMON, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.SALMON, "right_fin"), TEX_SALMON, false, 1.4f, 1.4f, 1.4f, 0f, 0f, -35f, -2.4f, 7.5f, 0f));
        put(Genome.SALMON, BodySlot.TAIL,
                buildManual(bakeChild(ctx, ModelLayers.SALMON, "body_back"), TEX_SALMON, false, 1.0f, 1.0f, 1.0f, -10f, 0f, 0f, 0f, 10.0f, 7.2f));
    }

    private static void registerPufferfish(EntityRendererProvider.Context ctx) {
        put(Genome.PUFFERFISH, BodySlot.HEAD,
                buildManual(bakeChild(ctx, ModelLayers.PUFFERFISH_BIG, "body"), TEX_PUFFERFISH, true, 1.0f, 1.0f, 1.0f, 0f, 0f, 0f, 0f, -4.0f, 0f));
        put(Genome.PUFFERFISH, BodySlot.TORSO,
                buildManual(bakeChild(ctx, ModelLayers.PUFFERFISH_BIG, "body"), TEX_PUFFERFISH, true, 1.05f, 1.30f, 0.72f, 0f, 0f, 0f, 0f, 6.0f, 0f));
        put(Genome.PUFFERFISH, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.PUFFERFISH_BIG, "left_blue_fin"), TEX_PUFFERFISH, false, 1.35f, 1.35f, 1.35f, 0f, 0f, 0f, 3.2f, 5.0f, 0f));
        put(Genome.PUFFERFISH, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.PUFFERFISH_BIG, "right_blue_fin"), TEX_PUFFERFISH, false, 1.35f, 1.35f, 1.35f, 0f, 0f, 0f, -3.2f, 5.0f, 0f));
        put(Genome.PUFFERFISH, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.PUFFERFISH_BIG, "left_front_fin"), TEX_PUFFERFISH, false, 1.0f, 0.85f, 1.0f, 0f, 0f, 0f, 2.4f, 7.0f, 0f));
        put(Genome.PUFFERFISH, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.PUFFERFISH_BIG, "right_front_fin"), TEX_PUFFERFISH, false, 1.0f, 0.85f, 1.0f, 0f, 0f, 0f, -2.4f, 7.0f, 0f));
        put(Genome.PUFFERFISH, BodySlot.TAIL,
                buildManual(bakeChild(ctx, ModelLayers.PUFFERFISH_BIG, "top_back_fin"), TEX_PUFFERFISH, false, 0.9f, 1.4f, 1.4f, 0f, 0f, 0f, 0f, 9.5f, 3.0f));
    }

    private static void registerBlaze(EntityRendererProvider.Context ctx) {
        // Blaze: exact 8x8x8 head + 12x 2x8x2 floating flame rods
        put(Genome.BLAZE, BodySlot.HEAD,
                buildManual(bakeChild(ctx, ModelLayers.BLAZE, "head"), TEX_BLAZE, true, 1.0f, 1.0f, 1.0f, 0f, 0f, 0f, 0f, -4.0f, 0f));
        put(Genome.BLAZE, BodySlot.TORSO,
                buildManual(bakeChild(ctx, ModelLayers.BLAZE, "part0"), TEX_BLAZE, false, 1.35f, 1.25f, 1.35f, 0f, 0f, 0f, 0f, 5.5f, -3.2f));
        put(Genome.BLAZE, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.BLAZE, "part1"), TEX_BLAZE, false, 1.0f, 1.15f, 1.0f, 0f, 0f, 0f, 3.4f, 4.5f, 0f));
        put(Genome.BLAZE, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.BLAZE, "part2"), TEX_BLAZE, false, 1.0f, 1.15f, 1.0f, 0f, 0f, 0f, -3.4f, 4.5f, 0f));
        put(Genome.BLAZE, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.BLAZE, "part3"), TEX_BLAZE, false, 1.0f, 1.15f, 1.0f, 0f, 0f, 0f, 2.8f, 6.5f, 0f));
        put(Genome.BLAZE, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.BLAZE, "part4"), TEX_BLAZE, false, 1.0f, 1.15f, 1.0f, 0f, 0f, 0f, -2.8f, 6.5f, 0f));
        put(Genome.BLAZE, BodySlot.TAIL,
                buildManual(bakeChild(ctx, ModelLayers.BLAZE, "part5"), TEX_BLAZE, false, 1.15f, 1.20f, 1.15f, 45f, 0f, 0f, 0f, 9.5f, 5.0f));
    }

    private static void registerEndermite(EntityRendererProvider.Context ctx) {
        put(Genome.ENDERMITE, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.ENDERMITE, "segment0"), TEX_ENDERMITE, true,
                        8.0f, 6.5f, 7.0f, 0f, 0f, 0f, 0f, -3.5f, 0f, true));
        put(Genome.ENDERMITE, BodySlot.TORSO,
                buildFit(bakeChild(ctx, ModelLayers.ENDERMITE, "segment1"), TEX_ENDERMITE, true,
                        8.0f, 11.0f, 5.5f, 90f, 0f, 0f, 0f, 6.0f, 0f, false));
        put(Genome.ENDERMITE, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.ENDERMITE, "segment2"), TEX_ENDERMITE, false, 0.9f, 1.2f, 1.2f, 0f, 0f, 0f, 2.8f, 5.0f, 0f));
        put(Genome.ENDERMITE, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.ENDERMITE, "segment2"), TEX_ENDERMITE, false, 0.9f, 1.2f, 1.2f, 0f, 0f, 0f, -2.8f, 5.0f, 0f));
        put(Genome.ENDERMITE, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.ENDERMITE, "segment2"), TEX_ENDERMITE, false, 0.9f, 1.2f, 1.2f, 0f, 0f, 0f, 2.2f, 7.5f, 0f));
        put(Genome.ENDERMITE, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.ENDERMITE, "segment2"), TEX_ENDERMITE, false, 0.9f, 1.2f, 1.2f, 0f, 0f, 0f, -2.2f, 7.5f, 0f));
        put(Genome.ENDERMITE, BodySlot.TAIL,
                buildManual(bakeChild(ctx, ModelLayers.ENDERMITE, "segment1"), TEX_ENDERMITE, false, 0.85f, 0.85f, 1.15f, -12f, 0f, 0f, 0f, 10.0f, 5.2f));
    }

    private static void registerArmadillo(EntityRendererProvider.Context ctx) {
        put(Genome.ARMADILLO, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.ARMADILLO, "body", "head"), TEX_ARMADILLO, true,
                        8.0f, 8.5f, 7.5f, 0f, 0f, 0f, 0f, -4.0f, 0f, true));
        put(Genome.ARMADILLO, BodySlot.TORSO,
                buildFit(hideChildren(bakeChild(ctx, ModelLayers.ARMADILLO, "body"), "head", "tail"), TEX_ARMADILLO, true,
                        8.5f, 12.0f, 6.0f, 90f, 0f, 0f, 0f, 6.0f, 0f, false));
        // Armadillo legs are stubby 2x3x2 -> additive armored bracers/greaves capped at 1.65x
        put(Genome.ARMADILLO, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.ARMADILLO, "left_front_leg"), TEX_ARMADILLO, false, 1.55f, 1.65f, 1.55f, 0f, 0f, 0f, 1.4f, 6.5f, 0f));
        put(Genome.ARMADILLO, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.ARMADILLO, "right_front_leg"), TEX_ARMADILLO, false, 1.55f, 1.65f, 1.55f, 0f, 0f, 0f, -1.4f, 6.5f, 0f));
        put(Genome.ARMADILLO, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.ARMADILLO, "left_hind_leg"), TEX_ARMADILLO, false, 1.60f, 1.65f, 1.60f, 0f, 0f, 0f, 0.4f, 8.5f, 0f));
        put(Genome.ARMADILLO, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.ARMADILLO, "right_hind_leg"), TEX_ARMADILLO, false, 1.60f, 1.65f, 1.60f, 0f, 0f, 0f, -0.4f, 8.5f, 0f));
        put(Genome.ARMADILLO, BodySlot.TAIL,
                buildManual(bakeChild(ctx, ModelLayers.ARMADILLO, "body", "tail"), TEX_ARMADILLO, false, 1.25f, 1.25f, 1.25f, 55f, 0f, 0f, 0f, 10.5f, 4.8f));
    }

    private static void registerSlime(EntityRendererProvider.Context ctx) {
        // Slime: authentic two-layer translucent jelly — inner core (ModelLayers.SLIME) + outer gel shell (ModelLayers.SLIME_OUTER)
        put(Genome.SLIME, BodySlot.HEAD,
                buildFit(bakeRoot(ctx, ModelLayers.SLIME), TEX_SLIME, true,
                        6.4f, 6.4f, 6.4f, 0f, 0f, 0f, 0f, -4.0f, 0f, true));
        put(Genome.SLIME, BodySlot.HEAD,
                buildFit(bakeChild(ctx, ModelLayers.SLIME_OUTER, "cube"), TEX_SLIME, false,
                        8.4f, 8.4f, 8.4f, 0f, 0f, 0f, 0f, -4.0f, 0f, true));

        put(Genome.SLIME, BodySlot.TORSO,
                buildFit(bakeChild(ctx, ModelLayers.SLIME, "cube"), TEX_SLIME, true,
                        6.2f, 9.2f, 3.6f, 0f, 0f, 0f, 0f, 6.0f, 0f, false));
        put(Genome.SLIME, BodySlot.TORSO,
                buildFit(bakeChild(ctx, ModelLayers.SLIME_OUTER, "cube"), TEX_SLIME, false,
                        8.4f, 11.8f, 5.2f, 0f, 0f, 0f, 0f, 6.0f, 0f, false));

        // Additive gel cuffs, gel boots, and gel tail blob using the outer translucent slime membrane
        put(Genome.SLIME, BodySlot.LEFT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.SLIME_OUTER, "cube"), TEX_SLIME, false, 0.54f, 0.62f, 0.54f, 0f, 0f, 0f, 1.4f, 6.5f, 0f));
        put(Genome.SLIME, BodySlot.RIGHT_ARM,
                buildManual(bakeChild(ctx, ModelLayers.SLIME_OUTER, "cube"), TEX_SLIME, false, 0.54f, 0.62f, 0.54f, 0f, 0f, 0f, -1.4f, 6.5f, 0f));
        put(Genome.SLIME, BodySlot.LEFT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.SLIME_OUTER, "cube"), TEX_SLIME, false, 0.58f, 0.56f, 0.58f, 0f, 0f, 0f, 0.0f, 9.5f, 0f));
        put(Genome.SLIME, BodySlot.RIGHT_LEG,
                buildManual(bakeChild(ctx, ModelLayers.SLIME_OUTER, "cube"), TEX_SLIME, false, 0.58f, 0.56f, 0.58f, 0f, 0f, 0f, 0.0f, 9.5f, 0f));
        put(Genome.SLIME, BodySlot.TAIL,
                buildManual(bakeChild(ctx, ModelLayers.SLIME_OUTER, "cube"), TEX_SLIME, false, 0.46f, 0.46f, 0.52f, 0f, 0f, 0f, 0f, 10.2f, 4.0f));
    }

    private static void registerEnderDragon(EntityRendererProvider.Context ctx) {
        // HEAD intentionally omitted here -> Option (A): player head stays visible with additive Dragon Horns
        // from ChimeraAttachmentGeometry.

        // The dragon rig is a horizontal flyer (fuselage along +Z, legs hanging off its belly, wings along +-X), and
        // its limbs are multi-joint chains whose child joints sit 20-30px down the parent. All Dragon entries therefore
        // use POSED bounds (child offsets/rotations applied, hidden children skipped) instead of computeBoundsPx's
        // per-cube local boxes, which mis-centred the chains by ~11px and made them hang below the player's limbs.

        // TORSO: fuselage stood upright. rotX = -90 puts the neck end (-Z) at the top, the dorsal face (-Y) on the
        // player's BACK (+Z) and the belly (+Y) on the chest; +90 had it upside-down. Only the 24x24x64 hull cube is
        // kept (the vanilla body's 3 dorsal "scale" cubes are ~1px at this scale and are replaced by the spine below).
        ModelPart hull = keepOnlyFirstCube(bakeChild(ctx, ModelLayers.ENDER_DRAGON, "body"));
        put(Genome.ENDER_DRAGON, BodySlot.TORSO,
                buildPosed(hull, TEX_ENDER_DRAGON, true,
                        DRAGON_HULL_SX, DRAGON_HULL_SY, DRAGON_HULL_SZ, -90f, 0f, 0f, 0f, 6.0f, 0f));

        // Scale/plate overlay: the same hull geometry drawn again with our cutout overlay texture, inflated ~0.1px per
        // side so it sits just outside the hull (vanilla's body texture is near-uniform dark grey with no scale detail).
        put(Genome.ENDER_DRAGON, BodySlot.TORSO,
                buildPosed(hull, TEX_DRAGON_SCALE_OVERLAY, false,
                        DRAGON_HULL_SX * 1.030f, DRAGON_HULL_SY * 1.042f, DRAGON_HULL_SZ * 1.017f,
                        -90f, 0f, 0f, 0f, 6.0f, 0f));

        // Spine: 4 tapered spikes cut from the dragon's own grey spike-plate cube (2x6x12, uv 220,53), standing out of
        // the back. Hull back surface is at z = +2.4px (12px half-depth x 0.20); each spike base is sunk 0.2px into it.
        float[] spineY = { 1.8f, 4.6f, 7.4f, 10.0f };
        float[] spineOut = { 0.36f, 0.42f, 0.38f, 0.30f };
        for (int i = 0; i < spineY.length; i++) {
            ModelPart spike = keepCubeAt(bakeChild(ctx, ModelLayers.ENDER_DRAGON, "body"), 1);
            float out = spineOut[i];
            put(Genome.ENDER_DRAGON, BodySlot.TORSO,
                    buildPosed(spike, TEX_ENDER_DRAGON, false,
                            0.55f, out, 0.20f, -90f, 0f, 0f, 0f, spineY[i], 2.4f + 3.0f * out - 0.2f));
        }

        // WINGS: anchored by the wing ROOT (bone pivot at the part origin) on the upper back between the shoulder
        // blades, then raised (rotZ), swept back (rotY) and the membrane pitched down-back (rotX).
        ModelPart leftWing = bakeChild(ctx, ModelLayers.ENDER_DRAGON, "body", "left_wing");
        if (leftWing != null && leftWing.hasChild("left_wing_tip")) {
            leftWing.getChild("left_wing_tip").zRot = 0.45f;
        }
        put(Genome.ENDER_DRAGON, BodySlot.TORSO,
                withAnim(buildAnchored(leftWing, TEX_ENDER_DRAGON, false,
                        0.13f, 0.13f, 0.13f, -20f, -30f, -32f, 0f, 0f, 0f, 1.5f, 1.5f, 2.4f), AnimKind.WING_LEFT));

        ModelPart rightWing = bakeChild(ctx, ModelLayers.ENDER_DRAGON, "body", "right_wing");
        if (rightWing != null && rightWing.hasChild("right_wing_tip")) {
            rightWing.getChild("right_wing_tip").zRot = -0.45f;
        }
        put(Genome.ENDER_DRAGON, BodySlot.TORSO,
                withAnim(buildAnchored(rightWing, TEX_ENDER_DRAGON, false,
                        0.13f, 0.13f, 0.13f, -20f, 30f, 32f, 0f, 0f, 0f, -1.5f, 1.5f, 2.4f), AnimKind.WING_RIGHT));

        // ARMS: 3-joint foreleg (upper / forearm angled slightly forward / clawed foot curled down-forward like a
        // hand), height-fitted to the player's 12px arm. Thicker X than before so it reads as a limb, not a pole.
        ModelPart leftArm = bakeChild(ctx, ModelLayers.ENDER_DRAGON, "body", "left_front_leg");
        poseDragonLeg(leftArm, "left_front_leg_tip", "left_front_foot", -0.20f, 0.90f);
        put(Genome.ENDER_DRAGON, BodySlot.LEFT_ARM,
                buildPosedFitHeight(leftArm, TEX_ENDER_DRAGON, true, 12.0f, 0.42f, 0.30f, 1.0f, 4.0f, 0f));

        ModelPart rightArm = bakeChild(ctx, ModelLayers.ENDER_DRAGON, "body", "right_front_leg");
        poseDragonLeg(rightArm, "right_front_leg_tip", "right_front_foot", -0.20f, 0.90f);
        put(Genome.ENDER_DRAGON, BodySlot.RIGHT_ARM,
                buildPosedFitHeight(rightArm, TEX_ENDER_DRAGON, true, 12.0f, 0.42f, 0.30f, -1.0f, 4.0f, 0f));

        // LEGS: 3-joint digitigrade hindleg (shin swept back, flat clawed foot), height-fitted to the player's
        // 12px leg so the foot sole sits on the ground instead of clipping ~4.5px below it.
        ModelPart leftLeg = bakeChild(ctx, ModelLayers.ENDER_DRAGON, "body", "left_hind_leg");
        poseDragonLeg(leftLeg, "left_hind_leg_tip", "left_hind_foot", 0.30f, -0.30f);
        put(Genome.ENDER_DRAGON, BodySlot.LEFT_LEG,
                buildPosedFitHeight(leftLeg, TEX_ENDER_DRAGON, true, 12.0f, 0.24f, 0.22f, 0.0f, 6.0f, 0f));

        ModelPart rightLeg = bakeChild(ctx, ModelLayers.ENDER_DRAGON, "body", "right_hind_leg");
        poseDragonLeg(rightLeg, "right_hind_leg_tip", "right_hind_foot", 0.30f, -0.30f);
        put(Genome.ENDER_DRAGON, BodySlot.RIGHT_LEG,
                buildPosedFitHeight(rightLeg, TEX_ENDER_DRAGON, true, 12.0f, 0.24f, 0.22f, 0.0f, 6.0f, 0f));

        // TAIL: 4 chained sibling segments (tail0..tail3) stepped back in +Z and tapered
        float[] tailScales = { 0.42f, 0.34f, 0.26f, 0.18f };
        float[] tailZ = { 4.2f, 7.6f, 10.4f, 12.6f };
        float[] tailY = { 9.8f, 10.3f, 10.7f, 11.0f };
        for (int i = 0; i < 4; i++) {
            ModelPart seg = bakeChild(ctx, ModelLayers.ENDER_DRAGON, "tail" + i);
            float s = tailScales[i];
            ResolvedLimb built = buildManual(seg, TEX_ENDER_DRAGON, false, s, s, s, -8f, 0f, 0f, 0f, tailY[i], tailZ[i]);
            put(Genome.ENDER_DRAGON, BodySlot.TAIL, built != null ? built.withAnim(AnimKind.TAIL_CHAIN, i) : null);
        }
    }

    private static void registerIllager(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        HUMANOID_PARTS.forEach((slot, name) -> put(genome, slot, buildAnchored(hideChildren(bakeChild(ctx, layer, name), "hat"),
                tex, true, 1f, 1f, 1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)));
    }

    /** Villagers and their like keep their arms folded in one part: its sleeves, half as long again, become the arms. */
    private static void registerRobed(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        HUMANOID_PARTS.forEach((slot, name) -> {
            ModelPart part = robedPart(ctx, layer, slot, name);
            if (slot.isArm()) {
                float side = slot == BodySlot.LEFT_ARM ? 1f : -1f;
                put(genome, slot, buildAnchored(part, tex, true, 1f, 1.5f, 1f, 0f, 0f, 0f, 6f * side, -2f, 0f, side, -2f, 0f));
            } else {
                put(genome, slot, buildAnchored(part, tex, true, 1f, 1f, 1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f));
            }
        });
    }

    private static ModelPart robedPart(EntityRendererProvider.Context ctx, ModelLayerLocation layer, BodySlot slot, String name) {
        return slot.isArm() ? keepCubeAt(bakeChild(ctx, layer, "arms"), slot == BodySlot.LEFT_ARM ? 1 : 0) : bakeChild(ctx, layer, name);
    }

    /** Several parts of a model as one, each where it is in the model. */
    private static ModelPart group(EntityRendererProvider.Context ctx, ModelLayerLocation layer, String... names) {
        ModelPart root = ctx.bakeLayer(layer);
        Map<String, ModelPart> parts = new HashMap<>();
        for (String name : names) {
            parts.put(name, root.getChild(name));
        }
        return new ModelPart(List.of(), parts);
    }

    private static void registerCod(EntityRendererProvider.Context ctx) {
        Genome g = Genome.COD;
        ModelLayerLocation layer = ModelLayers.COD;
        put(g, BodySlot.HEAD, buildPosed(group(ctx, layer, "head", "nose"), TEX_COD, true,
                2.6f, 2f, 2f, 0f, 0f, 0f, 0f, -4f, 0f));
        // Standing on its tail, one flank to the front: seen from the belly a fish is only two pixels wide
        put(g, BodySlot.TORSO, buildPosed(group(ctx, layer, "body"), TEX_COD, true,
                2f, 2f, 1.75f, -90f, 0f, 90f, 0f, 6f, 0f));
        putFishFins(ctx, g, layer, TEX_COD, -1);
        put(g, BodySlot.TAIL, buildManual(bakeChild(ctx, layer, "tail_fin"), TEX_COD, false,
                1.4f, 1.6f, 1.6f, -10f, 0f, 0f, 0f, 10.5f, 5f));
    }

    private static void putTropicalFish(
            EntityRendererProvider.Context ctx, ModelLayerLocation layer, Identifier tex, float s, int tint) {
        Genome g = Genome.TROPICAL_FISH;
        put(g, BodySlot.HEAD, withTint(buildAnchored(group(ctx, layer, "body", "top_fin"), tex, true,
                3f * s, 1.33f * s, 1.33f * s, 0f, 0f, 0f, 0f, 19f, 0f, 0f, -4f, 0f), tint));
        put(g, BodySlot.TORSO, withTint(buildPosed(group(ctx, layer, "body"), tex, true,
                2f * s, 1.33f * s, 2f * s, -90f, 0f, 90f, 0f, 6f, 0f), tint));
        putFishFins(ctx, g, layer, tex, tint);
        put(g, BodySlot.TAIL, withTint(buildManual(bakeChild(ctx, layer, "tail"), tex, false,
                1.4f, 1.3f, 1.4f, -10f, 0f, 0f, 0f, 10.5f, 5f), tint));
    }

    /** Paper-thin fins on arms and legs that stay visible, like the Salmon's. */
    private static void putFishFins(EntityRendererProvider.Context ctx, Genome g, ModelLayerLocation layer, Identifier tex, int tint) {
        for (BodySlot slot : List.of(BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM, BodySlot.LEFT_LEG, BodySlot.RIGHT_LEG)) {
            boolean left = slot == BodySlot.LEFT_ARM || slot == BodySlot.LEFT_LEG;
            float side = left ? 1f : -1f;
            put(g, slot, withTint(buildManual(bakeChild(ctx, layer, left ? "left_fin" : "right_fin"), tex, false,
                    1.8f, 1.8f, 1.8f, 0f, 0f, 35f * side, (slot.isArm() ? 3.4f : 2.8f) * side, slot.isArm() ? 5f : 7.5f, 0f), tint));
        }
    }

    private static void registerTadpole(EntityRendererProvider.Context ctx) {
        Genome g = Genome.TADPOLE;
        put(g, BodySlot.HEAD, buildManual(bakeChild(ctx, ModelLayers.TADPOLE, "body"), TEX_TADPOLE, true,
                2.8f, 3.6f, 2.8f, 0f, 0f, 0f, 0f, -3.6f, 0f));
        put(g, BodySlot.TORSO, buildManual(bakeChild(ctx, ModelLayers.TADPOLE, "body"), TEX_TADPOLE, true,
                2.7f, 2.4f, 4f, -90f, 0f, 0f, 0f, 6f, 0f));
        put(g, BodySlot.TAIL, buildManual(bakeChild(ctx, ModelLayers.TADPOLE, "tail"), TEX_TADPOLE, false,
                1.5f, 1.8f, 1.5f, -10f, 0f, 0f, 0f, 10.5f, 7f));
    }

    private static void registerTurtle(EntityRendererProvider.Context ctx) {
        Genome g = Genome.TURTLE;
        ModelLayerLocation layer = ModelLayers.TURTLE;
        put(g, BodySlot.HEAD, buildFit(bakeChild(ctx, layer, "head"), TEX_TURTLE, true,
                8.5f, 8f, 8.5f, 0f, 0f, 0f, 0f, -4f, 0f, true));
        // Belly to the front, shell on the back
        put(g, BodySlot.TORSO, buildAnchored(bakeChild(ctx, layer, "body"), TEX_TURTLE, true,
                0.55f, 0.62f, 0.8f, 0f, 0f, 0f, 0f, 13f, -13f, 0f, 6f, -2.6f));
        // The flippers reach out sideways and backwards; turned down they are as long as a player's limbs
        for (BodySlot slot : List.of(BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM)) {
            float side = slot == BodySlot.LEFT_ARM ? 1f : -1f;
            put(g, slot, buildAnchored(bakeChild(ctx, layer, side > 0 ? "left_front_leg" : "right_front_leg"), TEX_TURTLE, true,
                    0.92f, 3f, 0.95f, 0f, 0f, 90f * side, 0f, 0.5f, 0.5f, side, -2f, 0f));
        }
        for (BodySlot slot : List.of(BodySlot.LEFT_LEG, BodySlot.RIGHT_LEG)) {
            put(g, slot, buildAnchored(bakeChild(ctx, layer, slot == BodySlot.LEFT_LEG ? "left_hind_leg" : "right_hind_leg"), TEX_TURTLE, true,
                    1f, 3f, 1.2f, -90f, 0f, 0f, 0f, 0.5f, 0f, 0f, 0f, 0f));
        }
    }

    private static void registerNautilus(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        put(genome, BodySlot.HEAD, buildPosed(bakeChild(ctx, layer, "root", "body"), tex, true,
                0.85f, 0.95f, 0.5f, 0f, 0f, 0f, 0f, -4f, 0f));
        put(genome, BodySlot.TORSO, buildPosed(bakeChild(ctx, layer, "root", "shell"), tex, true,
                0.66f, 0.68f, 0.45f, 0f, 0f, 0f, 0f, 6f, 1f));
    }

    private static ResolvedLimb withTint(ResolvedLimb limb, int tint) {
        return limb == null ? null : limb.withTint(tint);
    }

    private static void registerHoglin(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex) {
        put(genome, BodySlot.HEAD, buildPosed(bakeChild(ctx, layer, "head"), tex, true,
                0.62f, 0.95f, 0.5f, 12f, 0f, 0f, 0f, -4.5f, -1f));
        // Bodies along Z stand up with the chest at the top and the spine at the back
        put(genome, BodySlot.TORSO, buildAnchored(bakeChild(ctx, layer, "body"), tex, true,
                0.55f, 0.45f, 0.46f, -90f, 0f, 0f, 0f, 0f, 0f, 0f, 6f, 0f));
        putQuadrupedLimbs(ctx, genome, layer, tex, 0.75f, 0.86f, 0.75f, 0.88f, 1.09f, 0.88f);
    }

    private static void registerStrider(EntityRendererProvider.Context ctx) {
        // The mob is a head on legs: the same box serves as Head, with its bristles, and as Torso
        put(Genome.STRIDER, BodySlot.HEAD, buildManual(bakeChild(ctx, ModelLayers.STRIDER, "body"), TEX_STRIDER, true,
                0.55f, 0.57f, 0.55f, 0f, 0f, 0f, 0f, -4f, 0f));
        put(Genome.STRIDER, BodySlot.TORSO,
                buildManual(keepOnlyFirstCube(bakeChild(ctx, ModelLayers.STRIDER, "body")), TEX_STRIDER, true,
                        0.52f, 0.86f, 0.33f, 0f, 0f, 0f, 0f, 6f, 0f));
        for (BodySlot slot : List.of(BodySlot.LEFT_LEG, BodySlot.RIGHT_LEG)) {
            put(Genome.STRIDER, slot, buildManual(bakeChild(ctx, ModelLayers.STRIDER, slot == BodySlot.LEFT_LEG ? "left_leg" : "right_leg"),
                    TEX_STRIDER, true, 1f, 0.75f, 1f, 0f, 0f, 0f, 0f, 6f, 0f));
        }
    }

    private static void registerRavager(EntityRendererProvider.Context ctx) {
        Genome g = Genome.RAVAGER;
        ModelLayerLocation layer = ModelLayers.RAVAGER;
        put(g, BodySlot.HEAD, buildPosed(bakeChild(ctx, layer, "neck", "head"), TEX_RAVAGER, true,
                0.54f, 0.48f, 0.5f, 0f, 0f, 0f, 0f, -5f, -0.5f));
        put(g, BodySlot.TORSO, buildPosed(bakeChild(ctx, layer, "body"), TEX_RAVAGER, true,
                0.64f, 0.42f, 0.32f, 0f, 0f, 0f, 0f, 6f, 0f));
        putLimbs(ctx, g, layer, TEX_RAVAGER, "left_front_leg", "right_front_leg", "left_hind_leg", "right_hind_leg",
                0.55f, 0.325f, 0.55f, 0.55f, 0.325f, 0.55f);
    }

    private static void registerSniffer(EntityRendererProvider.Context ctx) {
        Genome g = Genome.SNIFFER;
        ModelLayerLocation layer = ModelLayers.SNIFFER;
        put(g, BodySlot.HEAD, buildPosed(bakeChild(ctx, layer, "bone", "body", "head"), TEX_SNIFFER, true,
                0.64f, 0.46f, 0.55f, 0f, 0f, 0f, 0f, -4.5f, -0.5f));
        put(g, BodySlot.TORSO, buildPosed(hideChildren(bakeChild(ctx, layer, "bone", "body"), "head"), TEX_SNIFFER, true,
                0.37f, 0.24f, 0.3f, -90f, 0f, 0f, 0f, 6f, 0f));
        for (BodySlot slot : List.of(BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM, BodySlot.LEFT_LEG, BodySlot.RIGHT_LEG)) {
            boolean left = slot == BodySlot.LEFT_ARM || slot == BodySlot.LEFT_LEG;
            String name = (left ? "left_" : "right_") + (slot.isArm() ? "front_leg" : "hind_leg");
            put(g, slot, buildManual(bakeChild(ctx, layer, "bone", name), TEX_SNIFFER, true,
                    0.62f, 1.2f, 0.55f, 0f, 0f, 0f, slot.isArm() ? (left ? 1f : -1f) : 0f, slot.isArm() ? 4f : 6f, 0f));
        }
    }

    private static void registerBee(EntityRendererProvider.Context ctx) {
        Genome g = Genome.BEE;
        ModelLayerLocation layer = ModelLayers.BEE;
        // The whole bee is one box: its face, with the antennae, is the Head and its striped back the Torso
        put(g, BodySlot.HEAD, buildAnchored(hideChildren(bakeChild(ctx, layer, "bone", "body"), "stinger"), TEX_BEE, true,
                1.18f, 1.15f, 0.82f, 0f, 0f, 0f, 0f, -0.5f, 0f, 0f, -4f, 0f));
        ModelPart body = hideChildren(bakeChild(ctx, layer, "bone"), "front_legs", "middle_legs", "back_legs");
        hideChildren(body.getChild("body"), "stinger", "left_antenna", "right_antenna");
        put(g, BodySlot.TORSO, buildAnchored(body, TEX_BEE, true,
                1.2f, 0.75f, 1.2f, -90f, 0f, 0f, 0f, -0.5f, 0f, 0f, 6f, 0f));
        for (BodySlot slot : List.of(BodySlot.LEFT_LEG, BodySlot.RIGHT_LEG)) {
            put(g, slot, buildManual(bakeChild(ctx, layer, "bone", "middle_legs"), TEX_BEE, false,
                    0.55f, 1.6f, 1f, 0f, 0f, 0f, 0f, 8f, -2.4f));
        }
        put(g, BodySlot.TAIL, buildManual(bakeChild(ctx, layer, "bone", "body", "stinger"), TEX_BEE, false,
                2.5f, 2.5f, 2.5f, -15f, 0f, 0f, 0f, 10f, 4.5f));
    }

    private static void registerPhantom(EntityRendererProvider.Context ctx) {
        Genome g = Genome.PHANTOM;
        ModelLayerLocation layer = ModelLayers.PHANTOM;
        put(g, BodySlot.HEAD, buildManual(bakeChild(ctx, layer, "body", "head"), TEX_PHANTOM, true,
                1.2f, 2.3f, 1.5f, 0f, 0f, 0f, 0f, -3.8f, 0f));
        put(g, BodySlot.TORSO, buildManual(keepOnlyFirstCube(bakeChild(ctx, layer, "body")), TEX_PHANTOM, true,
                1.65f, 1.6f, 1.34f, -90f, 0f, 0f, 0f, 6f, 0f));
        // Upright on the back, unfolding to the sides
        for (boolean left : new boolean[]{true, false}) {
            put(g, BodySlot.TORSO, buildAnchored(bakeChild(ctx, layer, "body", left ? "left_wing_base" : "right_wing_base"), TEX_PHANTOM, true,
                    0.8f, 0.8f, 0.9f, -90f, 0f, 0f, 0f, 1f, 0f, left ? 1.5f : -1.5f, 1.5f, 3f)
                    .withAnim(left ? AnimKind.WING_LEFT : AnimKind.WING_RIGHT, 0));
        }
        put(g, BodySlot.TAIL, buildAnchored(bakeChild(ctx, layer, "body", "tail_base"), TEX_PHANTOM, false,
                1.1f, 1.1f, 1.1f, -20f, 0f, 0f, -0.5f, 1f, 0f, 0f, 10.5f, 2f));
    }

    private static void registerBreeze(EntityRendererProvider.Context ctx) {
        Genome g = Genome.BREEZE;
        put(g, BodySlot.HEAD, buildAnchored(hideChildren(bakeChild(ctx, ModelLayers.BREEZE, "body", "head"), "eyes"), TEX_BREEZE, true,
                1f, 1f, 1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f));
        // Three rods that circle where the mob has no body; here they circle the player's own
        put(g, BodySlot.TORSO, buildPosed(bakeChild(ctx, ModelLayers.BREEZE, "body", "rods"), TEX_BREEZE, false,
                1.25f, 1.2f, 1.25f, 0f, 0f, 0f, 0f, 6f, 0f));
        for (BodySlot slot : List.of(BodySlot.LEFT_LEG, BodySlot.RIGHT_LEG)) {
            put(g, slot, buildManual(keepOnlyFirstCube(bakeChild(ctx, ModelLayers.BREEZE_WIND, "wind_body", "wind_bottom")),
                    TEX_BREEZE_WIND, true, 0.8f, 1.7f, 0.8f, 0f, 0f, 0f, 0f, 6f, 0f).withTint(WIND_TINT));
        }
    }

    /** @param tentacles path of the part that holds the tentacles */
    private static void registerGhast(
            EntityRendererProvider.Context ctx, Genome genome, ModelLayerLocation layer, Identifier tex, String... tentacles) {
        put(genome, BodySlot.HEAD, buildManual(keepOnlyFirstCube(bakeChild(ctx, layer, "body")), tex, true,
                0.54f, 0.54f, 0.54f, 0f, 0f, 0f, 0f, -4.1f, 0f));
        put(genome, BodySlot.TORSO, buildManual(keepOnlyFirstCube(bakeChild(ctx, layer, "body")), tex, true,
                0.52f, 0.76f, 0.32f, 0f, 0f, 0f, 0f, 6f, 0f));
        for (BodySlot slot : List.of(BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM, BodySlot.LEFT_LEG, BodySlot.RIGHT_LEG, BodySlot.TAIL)) {
            // The five longest of the Happy Ghast, long ones of the Ghast
            String name = "tentacle" + switch (slot) {
                case LEFT_ARM -> 1;
                case RIGHT_ARM -> 5;
                case LEFT_LEG -> 6;
                case RIGHT_LEG -> 7;
                default -> 8;
            };
            ModelPart part = bakeChild(ctx, layer, tentacles.length == 0 ? new String[]{name} : new String[]{tentacles[0], name});
            float[] b = computeBoundsPx(part);
            if (slot == BodySlot.TAIL) {
                put(genome, slot, buildManual(part, tex, false, 1.2f, 9f / (b[4] - b[1]), 1.2f, 50f, 0f, 0f, 0f, 12.5f, 5f));
            } else {
                float side = slot == BodySlot.LEFT_ARM ? 1f : slot == BodySlot.RIGHT_ARM ? -1f : 0f;
                put(genome, slot, buildManual(part, tex, true, 1.8f, 12f / (b[4] - b[1]), 1.8f, 0f, 0f, 0f, side, slot.isArm() ? 4f : 6f, 0f));
            }
        }
    }

    private static void registerIronGolem(EntityRendererProvider.Context ctx) {
        Genome g = Genome.IRON_GOLEM;
        ModelLayerLocation layer = ModelLayers.IRON_GOLEM;
        put(g, BodySlot.HEAD, buildManual(bakeChild(ctx, layer, "head"), TEX_IRON_GOLEM, true,
                1f, 0.95f, 1f, 0f, 0f, 0f, 0f, -4.7f, -0.5f));
        put(g, BodySlot.TORSO, buildManual(bakeChild(ctx, layer, "body"), TEX_IRON_GOLEM, true,
                0.6f, 0.71f, 0.55f, 0f, 0f, 0f, 0f, 6f, 0f));
        putLimbs(ctx, g, layer, TEX_IRON_GOLEM, "left_arm", "right_arm", "left_leg", "right_leg",
                1.1f, 0.42f, 0.8f, 0.7f, 0.75f, 0.85f);
    }

    private static void registerSnowGolem(EntityRendererProvider.Context ctx) {
        Genome g = Genome.SNOW_GOLEM;
        ModelLayerLocation layer = ModelLayers.SNOW_GOLEM;
        put(g, BodySlot.HEAD, buildManual(bakeChild(ctx, layer, "head"), TEX_SNOW_GOLEM, true,
                1.08f, 1.08f, 1.08f, 0f, 0f, 0f, 0f, -4f, 0f));
        put(g, BodySlot.TORSO, buildManual(bakeChild(ctx, layer, "upper_body"), TEX_SNOW_GOLEM, true,
                0.92f, 1.26f, 0.62f, 0f, 0f, 0f, 0f, 6f, 0f));
        // Sticks that point sideways, turned down
        for (BodySlot slot : List.of(BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM)) {
            float side = slot == BodySlot.LEFT_ARM ? 1f : -1f;
            put(g, slot, buildManual(bakeChild(ctx, layer, side > 0 ? "left_arm" : "right_arm"), TEX_SNOW_GOLEM, true,
                    1.05f, 1.4f, 1.4f, 0f, 0f, 90f, side, 4f, 0f));
        }
    }

    private static void registerCopperGolem(EntityRendererProvider.Context ctx) {
        Genome g = Genome.COPPER_GOLEM;
        ModelLayerLocation layer = ModelLayers.COPPER_GOLEM;
        put(g, BodySlot.HEAD, buildAnchored(bakeChild(ctx, layer, "body", "head"), TEX_COPPER_GOLEM, true,
                1.05f, 1.4f, 0.85f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, -0.2f, 0f));
        put(g, BodySlot.TORSO, buildManual(keepOnlyFirstCube(bakeChild(ctx, layer, "body")), TEX_COPPER_GOLEM, true,
                1.05f, 2f, 0.85f, 0f, 0f, 0f, 0f, 6f, 0f));
        for (BodySlot slot : List.of(BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM)) {
            float side = slot == BodySlot.LEFT_ARM ? 1f : -1f;
            put(g, slot, buildManual(bakeChild(ctx, layer, "body", side > 0 ? "left_arm" : "right_arm"), TEX_COPPER_GOLEM, true,
                    1.3f, 1.2f, 1.05f, 0f, 0f, 0f, side, 4f, 0f));
        }
        put(g, BodySlot.LEFT_LEG, buildManual(bakeChild(ctx, layer, "left_leg"), TEX_COPPER_GOLEM, true,
                1f, 2.4f, 1f, 0f, 0f, 0f, 0f, 6f, 0f));
        put(g, BodySlot.RIGHT_LEG, buildManual(bakeChild(ctx, layer, "right_leg"), TEX_COPPER_GOLEM, true,
                1f, 2.4f, 1f, 0f, 0f, 0f, 0f, 6f, 0f));
    }

    private static void registerSilverfish(EntityRendererProvider.Context ctx) {
        Genome g = Genome.SILVERFISH;
        ModelLayerLocation layer = ModelLayers.SILVERFISH;
        put(g, BodySlot.HEAD, buildPosed(group(ctx, layer, "segment0", "segment1"), TEX_SILVERFISH, true,
                1.9f, 2.5f, 2f, 0f, 0f, 0f, 0f, -3.8f, 0f));
        // Back outwards, with the bristles standing off to the sides
        ModelPart torso = group(ctx, layer, "segment2", "segment3", "layer0", "layer1");
        // The body tapers to half its width here, which would leave the player's hips bare
        torso.getChild("segment3").xScale = 1.9f;
        put(g, BodySlot.TORSO, buildPosed(torso, TEX_SILVERFISH, true,
                1.35f, 0.9f, 2f, -90f, 0f, 0f, 0f, 9f, 0f));
        put(g, BodySlot.TAIL, buildPosed(group(ctx, layer, "segment4", "segment5", "segment6"), TEX_SILVERFISH, false,
                1.4f, 1.4f, 1.4f, -20f, 0f, 0f, 0f, 10.5f, 5f));
    }

    /** A cube mob has no limbs, so the whole cube takes the shape of each part. */
    private static void putCube(Genome g, Supplier<ModelPart> cube, Identifier tex, float size, float s, int tint) {
        for (BodySlot slot : BodySlot.values()) {
            float w = switch (slot) {
                case HEAD -> 8.6f;
                case TORSO -> 8.4f;
                case TAIL -> 4f;
                default -> 4.4f;
            };
            float h = slot == BodySlot.HEAD ? 8.6f : slot == BodySlot.TAIL ? 4f : 12.2f;
            float d = slot == BodySlot.HEAD ? 8.6f : slot == BodySlot.TAIL ? 5f : 4.6f;
            float x = slot == BodySlot.LEFT_ARM ? 1f : slot == BodySlot.RIGHT_ARM ? -1f : 0f;
            float y = slot == BodySlot.HEAD ? -4f : slot == BodySlot.TAIL ? 10.2f : slot.isArm() ? 4f : 6f;
            put(g, slot, withTint(buildPosed(cube.get(), tex, slot != BodySlot.TAIL,
                    w * s / size, h * s / size, d * s / size, 0f, 0f, 0f, x, y, slot == BodySlot.TAIL ? 4f : 0f), tint));
        }
    }

    private static void registerCreeper(EntityRendererProvider.Context ctx) {
        Genome g = Genome.CREEPER;
        ModelLayerLocation layer = ModelLayers.CREEPER;
        for (BodySlot slot : List.of(BodySlot.HEAD, BodySlot.TORSO)) {
            put(g, slot, buildAnchored(bakeChild(ctx, layer, slot == BodySlot.HEAD ? "head" : "body"), TEX_CREEPER, true,
                    1f, 1f, 1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f));
        }
        // Its feet, twice as long, make up all four limbs
        putQuadrupedLimbs(ctx, g, layer, TEX_CREEPER, 1f, 2f, 1f, 1f, 2f, 1f);
    }

    private static void registerCreaking(EntityRendererProvider.Context ctx) {
        Genome g = Genome.CREAKING;
        ModelLayerLocation layer = ModelLayers.CREAKING;
        put(g, BodySlot.HEAD, buildAnchored(bakeChild(ctx, layer, "root", "upper_body", "head"), TEX_CREAKING, true,
                1.25f, 0.85f, 1.25f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f));
        // One side of its body ends at the chest. A second one, turned around, covers the player's hip there;
        // a bit smaller, so that no two faces are in the same place
        ModelPart body = bakeChild(ctx, layer, "root", "upper_body", "body");
        ModelPart turned = bakeChild(ctx, layer, "root", "upper_body", "body");
        turned.yRot = (float) Math.PI;
        turned.z -= 1f;
        turned.xScale = turned.yScale = turned.zScale = 0.97f;
        put(g, BodySlot.TORSO, buildPosed(new ModelPart(List.of(), Map.of("body", body, "turned", turned)), TEX_CREAKING, true,
                0.71f, 0.86f, 0.95f, 0f, 0f, 0f, 0f, 6f, 0f));
        // Its arms and legs are uneven; here both sides end at the same height
        put(g, BodySlot.LEFT_ARM, buildPosedFitHeight(bakeChild(ctx, layer, "root", "upper_body", "left_arm"), TEX_CREAKING, true,
                12.5f, 1.3f, 1.3f, 1f, 4f, 0f));
        put(g, BodySlot.RIGHT_ARM, buildPosedFitHeight(bakeChild(ctx, layer, "root", "upper_body", "right_arm"), TEX_CREAKING, true,
                12.5f, 1.3f, 1.3f, -1f, 4f, 0f));
        put(g, BodySlot.LEFT_LEG, buildPosedFitHeight(bakeChild(ctx, layer, "root", "left_leg"), TEX_CREAKING, true,
                12f, 1.4f, 1.4f, 0f, 6f, 0f));
        put(g, BodySlot.RIGHT_LEG, buildPosedFitHeight(bakeChild(ctx, layer, "root", "right_leg"), TEX_CREAKING, true,
                12f, 1.4f, 1.4f, 0f, 6f, 0f));
    }

    private static void registerShulker(EntityRendererProvider.Context ctx) {
        put(Genome.SHULKER, BodySlot.HEAD, buildManual(bakeChild(ctx, ModelLayers.SHULKER, "head"), TEX_SHULKER, true,
                1.35f, 1.35f, 1.35f, 0f, 0f, 0f, 0f, -4f, 0f));
        put(Genome.SHULKER, BodySlot.TORSO, buildPosed(group(ctx, ModelLayers.SHULKER, "lid", "base"), TEX_SHULKER, true,
                0.58f, 0.76f, 0.42f, 0f, 0f, 0f, 0f, 6f, 0f));
    }

    private static void registerWarden(EntityRendererProvider.Context ctx) {
        Genome g = Genome.WARDEN;
        ModelLayerLocation layer = ModelLayers.WARDEN;
        put(g, BodySlot.HEAD, buildAnchored(bakeChild(ctx, layer, "bone", "body", "head"), TEX_WARDEN, true,
                0.56f, 0.54f, 0.8f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f));
        put(g, BodySlot.TORSO, buildPosed(hideChildren(bakeChild(ctx, layer, "bone", "body"), "head", "left_arm", "right_arm"),
                TEX_WARDEN, true, 0.5f, 0.57f, 0.5f, 0f, 0f, 0f, 0f, 6f, 0f));
        for (BodySlot slot : List.of(BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM)) {
            float side = slot == BodySlot.LEFT_ARM ? 1f : -1f;
            put(g, slot, buildPosedFitHeight(bakeChild(ctx, layer, "bone", "body", side > 0 ? "left_arm" : "right_arm"), TEX_WARDEN, true,
                    12.5f, 0.62f, 0.62f, side * 1.2f, 4f, 0f));
        }
        put(g, BodySlot.LEFT_LEG, buildPosedFitHeight(bakeChild(ctx, layer, "bone", "left_leg"), TEX_WARDEN, true,
                12f, 0.72f, 0.72f, 0f, 6f, 0f));
        put(g, BodySlot.RIGHT_LEG, buildPosedFitHeight(bakeChild(ctx, layer, "bone", "right_leg"), TEX_WARDEN, true,
                12f, 0.72f, 0.72f, 0f, 6f, 0f));
    }

    private static void registerWither(EntityRendererProvider.Context ctx) {
        Genome g = Genome.WITHER;
        ModelLayerLocation layer = ModelLayers.WITHER;
        put(g, BodySlot.HEAD, buildManual(bakeChild(ctx, layer, "center_head"), TEX_WITHER, true,
                1f, 1f, 1f, 0f, 0f, 0f, 0f, -4f, 0f));
        put(g, BodySlot.TORSO, buildPosed(group(ctx, layer, "shoulders", "ribcage"), TEX_WITHER, true,
                0.78f, 0.95f, 1.35f, 0f, 0f, 0f, 0f, 5.5f, 0f));
        // The side heads ride on the shoulders, so that the hands stay free
        put(g, BodySlot.LEFT_ARM, buildManual(bakeChild(ctx, layer, "left_head"), TEX_WITHER, false,
                0.95f, 0.95f, 0.95f, 0f, 0f, 0f, 2f, -4.8f, 0f));
        put(g, BodySlot.RIGHT_ARM, buildManual(bakeChild(ctx, layer, "right_head"), TEX_WITHER, false,
                0.95f, 0.95f, 0.95f, 0f, 0f, 0f, -2f, -4.8f, 0f));
        put(g, BodySlot.TAIL, buildManual(bakeChild(ctx, layer, "tail"), TEX_WITHER, false,
                1.1f, 1.5f, 1.1f, 35f, 0f, 0f, 0f, 13f, 4f));
    }

    private static void poseDragonLeg(ModelPart root, String tipName, String footName, float tipXRot, float footXRot) {
        if (root != null && root.hasChild(tipName)) {
            ModelPart tip = root.getChild(tipName);
            tip.xRot = tipXRot;
            if (tip.hasChild(footName)) {
                tip.getChild(footName).xRot = footXRot;
            }
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static ResolvedLimb withAnim(ResolvedLimb limb, AnimKind kind) {
        return limb != null ? limb.withAnim(kind, 0) : null;
    }

    private static void put(Genome genome, BodySlot slot, ResolvedLimb limb) {
        if (limb == null) {
            return;
        }
        // Auto-tag Tails and child-ear Heads (Fox, Rabbit, Horse, Donkey, Camel, Bat, Armadillo)
        if (limb.animKind() == AnimKind.NONE) {
            if (slot == BodySlot.TAIL) {
                limb = limb.withAnim(AnimKind.TAIL, 0);
            } else if (slot == BodySlot.HEAD && limb.part() != null) {
                ModelPart leftEar = findEarChild(limb.part(), "left_ear");
                ModelPart rightEar = findEarChild(limb.part(), "right_ear");
                if (leftEar != null || rightEar != null) {
                    limb = limb.withEars(leftEar, rightEar);
                }
            }
        }
        CACHE.computeIfAbsent(genome, g -> new EnumMap<>(BodySlot.class))
                .computeIfAbsent(slot, s -> new ArrayList<>())
                .add(limb);
    }

    private static ModelPart findEarChild(ModelPart part, String earName) {
        if (part.hasChild(earName)) {
            return part.getChild(earName);
        }
        if (part.hasChild("head")) {
            ModelPart innerHead = part.getChild("head");
            if (innerHead.hasChild(earName)) {
                return innerHead.getChild(earName);
            }
        }
        return null;
    }

    private static ModelPart bakeRoot(EntityRendererProvider.Context ctx, ModelLayerLocation layer) {
        ModelPart root = ctx.bakeLayer(layer);
        if (root != null) {
            root.x = 0f; root.y = 0f; root.z = 0f;
            root.xRot = 0f; root.yRot = 0f; root.zRot = 0f;
        }
        return root;
    }

    private static ModelPart bakeChild(EntityRendererProvider.Context ctx, ModelLayerLocation layer, String... path) {
        ModelPart current = ctx.bakeLayer(layer);
        for (String segment : path) {
            if (current == null || !current.hasChild(segment)) {
                return null;
            }
            current = current.getChild(segment);
        }
        if (current != null) {
            current.x = 0f; current.y = 0f; current.z = 0f;
            current.xRot = 0f; current.yRot = 0f; current.zRot = 0f;
        }
        return current;
    }

    private static ModelPart hideChildren(ModelPart parent, String... childNames) {
        if (parent != null) {
            for (String name : childNames) {
                if (parent.hasChild(name)) {
                    parent.getChild(name).visible = false;
                }
            }
        }
        return parent;
    }

    /**
     * Returns a fresh {@link ModelPart} containing only the first root-level cube of {@code part}
     * (used to strip anatomically awkward secondary cubes such as the Cow model's udder cube).
     */
    private static ModelPart keepOnlyFirstCube(ModelPart part) {
        if (part == null) {
            return null;
        }
        List<ModelPart.Cube> kept = new ArrayList<>(1);
        part.visit(new PoseStack(), (pose, path, idx, cube) -> {
            if (path.isEmpty() && idx == 0) {
                kept.add(cube);
            }
        });
        if (kept.isEmpty()) {
            return part;
        }
        ModelPart clean = new ModelPart(kept, Collections.emptyMap());
        clean.x = part.x; clean.y = part.y; clean.z = part.z;
        clean.xRot = part.xRot; clean.yRot = part.yRot; clean.zRot = part.zRot;
        return clean;
    }

    /** Fresh {@link ModelPart} holding only root-level cube {@code index} of {@code part} (no children). */
    private static ModelPart keepCubeAt(ModelPart part, int index) {
        if (part == null) {
            return null;
        }
        List<ModelPart.Cube> kept = new ArrayList<>(1);
        part.visit(new PoseStack(), (pose, path, idx, cube) -> {
            if (path.isEmpty() && idx == index) {
                kept.add(cube);
            }
        });
        if (kept.isEmpty()) {
            return null;
        }
        return new ModelPart(kept, Collections.emptyMap());
    }

    private static ResolvedLimb buildManual(
            ModelPart part,
            Identifier tex,
            boolean hidePlayerPart,
            float sx, float sy, float sz,
            float rx, float ry, float rz,
            float tx, float ty, float tz
    ) {
        if (part == null) {
            return null;
        }
        float[] b = computeBoundsPx(part);
        return new ResolvedLimb(
                part, tex, hidePlayerPart,
                sx, sy, sz,
                rx, ry, rz,
                (b[0] + b[3]) * 0.5f, (b[1] + b[4]) * 0.5f, (b[2] + b[5]) * 0.5f,
                tx, ty, tz,
                AnimKind.NONE, 0, null, null
        );
    }

    private static ResolvedLimb buildFit(
            ModelPart part,
            Identifier tex,
            boolean hidePlayerPart,
            float targetW, float targetH, float targetD,
            float rx, float ry, float rz,
            float tx, float ty, float tz,
            boolean uniform
    ) {
        if (part == null) {
            return null;
        }
        float[] b = computeBoundsPx(part);
        float w = Math.max(1f, b[3] - b[0]);
        float h = Math.max(1f, b[4] - b[1]);
        float d = Math.max(1f, b[5] - b[2]);

        float sx, sy, sz;
        if (uniform) {
            float s = Math.min(targetW / w, Math.min(targetH / h, targetD / d));
            s = clampScale(s);
            sx = sy = sz = s;
        } else {
            sx = clampScale(targetW / w);
            sy = clampScale(targetH / h);
            sz = clampScale(targetD / d);
        }
        return new ResolvedLimb(
                part, tex, hidePlayerPart,
                sx, sy, sz,
                rx, ry, rz,
                (b[0] + b[3]) * 0.5f, (b[1] + b[4]) * 0.5f, (b[2] + b[5]) * 0.5f,
                tx, ty, tz,
                AnimKind.NONE, 0, null, null
        );
    }

    /** Like {@link #buildManual} but centred on the part's POSED bounds (see {@link #computePosedBoundsPx}). */
    private static ResolvedLimb buildPosed(
            ModelPart part,
            Identifier tex,
            boolean hidePlayerPart,
            float sx, float sy, float sz,
            float rx, float ry, float rz,
            float tx, float ty, float tz
    ) {
        if (part == null) {
            return null;
        }
        float[] b = computePosedBoundsPx(part);
        return buildAnchored(part, tex, hidePlayerPart, sx, sy, sz, rx, ry, rz,
                (b[0] + b[3]) * 0.5f, (b[1] + b[4]) * 0.5f, (b[2] + b[5]) * 0.5f, tx, ty, tz);
    }

    /**
     * Posed, unrotated limb chain whose Y scale is derived so its posed height equals {@code targetHeightPx}
     * (e.g. 12px for a player arm/leg); X/Z keep the given thickness scales.
     */
    private static ResolvedLimb buildPosedFitHeight(
            ModelPart part,
            Identifier tex,
            boolean hidePlayerPart,
            float targetHeightPx,
            float sx, float sz,
            float tx, float ty, float tz
    ) {
        if (part == null) {
            return null;
        }
        float[] b = computePosedBoundsPx(part);
        float sy = targetHeightPx / Math.max(1f, b[4] - b[1]);
        return buildAnchored(part, tex, hidePlayerPart, sx, sy, sz, 0f, 0f, 0f,
                (b[0] + b[3]) * 0.5f, (b[1] + b[4]) * 0.5f, (b[2] + b[5]) * 0.5f, tx, ty, tz);
    }

    /** Explicit-pivot variant: model-space point (cx, cy, cz) px lands on the target point after scale/rotation. */
    private static ResolvedLimb buildAnchored(
            ModelPart part,
            Identifier tex,
            boolean hidePlayerPart,
            float sx, float sy, float sz,
            float rx, float ry, float rz,
            float cx, float cy, float cz,
            float tx, float ty, float tz
    ) {
        if (part == null) {
            return null;
        }
        return new ResolvedLimb(
                part, tex, hidePlayerPart,
                sx, sy, sz,
                rx, ry, rz,
                cx, cy, cz,
                tx, ty, tz,
                AnimKind.NONE, 0, null, null
        );
    }

    /**
     * [minX, minY, minZ, maxX, maxY, maxZ] in model pixel units of every visible cube with all child part
     * offsets/rotations applied (the root's own pose is ignored, matching how limbs are submitted). Hidden
     * subtrees are skipped. Unlike {@link #computeBoundsPx}, this is correct for multi-joint chains.
     */
    private static float[] computePosedBoundsPx(ModelPart part) {
        float[] b = new float[]{
                Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY
        };
        float sx = part.x, sy = part.y, sz = part.z, rx = part.xRot, ry = part.yRot, rz = part.zRot;
        part.x = 0f; part.y = 0f; part.z = 0f; part.xRot = 0f; part.yRot = 0f; part.zRot = 0f;
        try {
            org.joml.Vector3f corner = new org.joml.Vector3f();
            part.visit(new PoseStack(), (pose, path, idx, cube) -> {
                if (!isPathVisible(part, path)) {
                    return;
                }
                Matrix4f m = pose.pose();
                for (int i = 0; i < 8; i++) {
                    corner.set(
                            ((i & 1) == 0 ? cube.minX : cube.maxX) / 16f,
                            ((i & 2) == 0 ? cube.minY : cube.maxY) / 16f,
                            ((i & 4) == 0 ? cube.minZ : cube.maxZ) / 16f);
                    m.transformPosition(corner);
                    b[0] = Math.min(b[0], corner.x * 16f);
                    b[1] = Math.min(b[1], corner.y * 16f);
                    b[2] = Math.min(b[2], corner.z * 16f);
                    b[3] = Math.max(b[3], corner.x * 16f);
                    b[4] = Math.max(b[4], corner.y * 16f);
                    b[5] = Math.max(b[5], corner.z * 16f);
                }
            });
        } finally {
            part.x = sx; part.y = sy; part.z = sz; part.xRot = rx; part.yRot = ry; part.zRot = rz;
        }
        if (!Float.isFinite(b[0])) {
            return new float[]{ -4f, -4f, -4f, 4f, 4f, 4f };
        }
        return b;
    }

    /** {@code path} as passed by {@link ModelPart#visit}: "" for the root, "/child/grandchild" below it. */
    private static boolean isPathVisible(ModelPart root, String path) {
        if (!root.visible) {
            return false;
        }
        ModelPart current = root;
        for (String segment : path.split("/")) {
            if (segment.isEmpty()) {
                continue;
            }
            if (!current.hasChild(segment)) {
                return true;
            }
            current = current.getChild(segment);
            if (!current.visible) {
                return false;
            }
        }
        return true;
    }

    private static float clampScale(float s) {
        return Math.max(0.45f, Math.min(1.85f, s));
    }

    /** Computes [minX, minY, minZ, maxX, maxY, maxZ] in model pixel units for all visible cubes in {@code part}. */
    private static float[] computeBoundsPx(ModelPart part) {
        float[] b = new float[]{
                Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY
        };
        part.visit(new PoseStack(), (pose, path, idx, cube) -> {
            b[0] = Math.min(b[0], cube.minX);
            b[1] = Math.min(b[1], cube.minY);
            b[2] = Math.min(b[2], cube.minZ);
            b[3] = Math.max(b[3], cube.maxX);
            b[4] = Math.max(b[4], cube.maxY);
            b[5] = Math.max(b[5], cube.maxZ);
        });
        if (!Float.isFinite(b[0])) {
            return new float[]{ -4f, -4f, -4f, 4f, 4f, 4f };
        }
        return b;
    }
}
