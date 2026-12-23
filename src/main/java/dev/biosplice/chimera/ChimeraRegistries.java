package dev.biosplice.chimera;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import dev.biosplice.chimera.block.ChimeraStationBlock;
import dev.biosplice.chimera.graft.ChimeraEffectHandler;
import dev.biosplice.chimera.item.ChimeraManualItem;
import dev.biosplice.chimera.item.DarkOozeCleanserItem;
import dev.biosplice.chimera.item.DarkOozeVialItem;
import dev.biosplice.chimera.graft.DragonAbilities;
import dev.biosplice.chimera.graft.GoatCharge;
import dev.biosplice.chimera.item.DragonVialItem;
import dev.biosplice.chimera.network.AbilityCooldownPayload;
import dev.biosplice.chimera.network.HeadAbilityPayload;
import dev.biosplice.chimera.network.DragonTakeoffPayload;
import dev.biosplice.chimera.menu.ChimeraStationMenu;
import dev.biosplice.chimera.network.ChimeraGraftPayload;
import dev.biosplice.chimera.network.ChimeraOozeMorphPayload;
import dev.biosplice.chimera.network.ChimeraOozeTransitionPayload;
import dev.biosplice.chimera.network.ChimeraPurgePayload;
import dev.biosplice.chimera.network.ChimeraUnequipPayload;
import dev.biosplice.chimera.network.ChimeraNeedleInjectPayload;
import dev.biosplice.chimera.network.ChimeraInjectionFxPayload;
import dev.biosplice.chimera.graft.Genome;
import dev.biosplice.chimera.graft.NeedleInjection;
import dev.biosplice.chimera.item.BioBagItem;
import dev.biosplice.chimera.item.FilledGraftNeedleItem;
import dev.biosplice.chimera.item.GraftNeedleItem;
import dev.biosplice.chimera.menu.BioBagMenu;
import dev.biosplice.chimera.recipe.NeedleFillRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.OozeVariant;
import dev.biosplice.dna.DnaVialComponent;
import dev.biosplice.dna.MobDnaProfile;
import dev.biosplice.registry.BioSpliceRegistries;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/**
 * Central registrations for BioSplice Chimera (block, item, menu, synced attachment, and C2S payloads).
 */
public final class ChimeraRegistries {
    public static final ResourceKey<Block> CHIMERA_STATION_BLOCK_KEY =
            ResourceKey.create(Registries.BLOCK, id("chimera_station"));
    public static final ResourceKey<Item> CHIMERA_STATION_ITEM_KEY =
            ResourceKey.create(Registries.ITEM, id("chimera_station"));

    public static final Block CHIMERA_STATION_BLOCK = Registry.register(
            BuiltInRegistries.BLOCK,
            CHIMERA_STATION_BLOCK_KEY,
            new ChimeraStationBlock(BlockBehaviour.Properties.of()
                    .setId(CHIMERA_STATION_BLOCK_KEY)
                    .strength(3.0f, 6.0f)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops())
    );

    public static final Item CHIMERA_STATION_ITEM = Registry.register(
            BuiltInRegistries.ITEM,
            CHIMERA_STATION_ITEM_KEY,
            new BlockItem(
                    CHIMERA_STATION_BLOCK,
                    new Item.Properties().setId(CHIMERA_STATION_ITEM_KEY).useBlockDescriptionPrefix()
            )
    );

    public static final ResourceKey<Item> CHIMERA_MANUAL_KEY =
            ResourceKey.create(Registries.ITEM, id("chimera_manual"));

    public static final Item CHIMERA_MANUAL = Registry.register(
            BuiltInRegistries.ITEM,
            CHIMERA_MANUAL_KEY,
            new ChimeraManualItem(new Item.Properties().setId(CHIMERA_MANUAL_KEY).stacksTo(1))
    );

    public static final ResourceKey<Item> DARK_OOZE_VIAL_KEY =
            ResourceKey.create(Registries.ITEM, id("dark_ooze_vial"));

    public static final Item DARK_OOZE_VIAL = Registry.register(
            BuiltInRegistries.ITEM,
            DARK_OOZE_VIAL_KEY,
            new DarkOozeVialItem(new Item.Properties().setId(DARK_OOZE_VIAL_KEY).stacksTo(16), OozeVariant.DARK)
    );

    public static final ResourceKey<Item> WHITE_OOZE_VIAL_KEY =
            ResourceKey.create(Registries.ITEM, id("white_ooze_vial"));

    public static final Item WHITE_OOZE_VIAL = Registry.register(
            BuiltInRegistries.ITEM,
            WHITE_OOZE_VIAL_KEY,
            new DarkOozeVialItem(new Item.Properties().setId(WHITE_OOZE_VIAL_KEY).stacksTo(16), OozeVariant.WHITE)
    );

    public static final ResourceKey<Item> DARK_OOZE_CLEANSER_KEY =
            ResourceKey.create(Registries.ITEM, id("dark_ooze_cleanser"));

    public static final Item DARK_OOZE_CLEANSER = Registry.register(
            BuiltInRegistries.ITEM,
            DARK_OOZE_CLEANSER_KEY,
            new DarkOozeCleanserItem(new Item.Properties().setId(DARK_OOZE_CLEANSER_KEY).stacksTo(16))
    );

    /** Extraction game tick stored on {@code dragon_egg_vial} for daily potency decay. */
    public static final DataComponentType<Long> EXTRACTED_TICK = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            id("extracted_tick"),
            DataComponentType.<Long>builder()
                    .persistent(Codec.LONG)
                    .networkSynchronized(ByteBufCodecs.VAR_LONG)
                    .build()
    );

    public static final ResourceKey<Item> DRAGON_EGG_VIAL_KEY =
            ResourceKey.create(Registries.ITEM, id("dragon_egg_vial"));

    public static final Item DRAGON_EGG_VIAL = Registry.register(
            BuiltInRegistries.ITEM,
            DRAGON_EGG_VIAL_KEY,
            new DragonVialItem(new Item.Properties().setId(DRAGON_EGG_VIAL_KEY).stacksTo(1), true)
    );

    public static final ResourceKey<Item> DRAGON_BREATH_VIAL_KEY =
            ResourceKey.create(Registries.ITEM, id("dragon_breath_vial"));

    public static final Item DRAGON_BREATH_VIAL = Registry.register(
            BuiltInRegistries.ITEM,
            DRAGON_BREATH_VIAL_KEY,
            // Crafting (Dragon Head recipe) leaves a biosplice:dirty_vial, like every other vial the mod consumes
            // (the Chimera Station swaps in a Dirty Vial itself and doesn't go through crafting remainders).
            new DragonVialItem(new Item.Properties().setId(DRAGON_BREATH_VIAL_KEY).stacksTo(1)
                    .craftRemainder(BioSpliceRegistries.DIRTY_VIAL), false)
    );

    /** Genome loaded into a {@code filled_graft_needle}. */
    public static final DataComponentType<Genome> NEEDLE_GENOME = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            id("needle_genome"),
            DataComponentType.<Genome>builder()
                    .persistent(Genome.CODEC)
                    .networkSynchronized(Genome.STREAM_CODEC)
                    .build()
    );

    /** Remaining coolant ticks in a Portable Bio Bag. */
    public static final DataComponentType<Integer> BIO_BAG_COOLANT = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE,
            id("bio_bag_coolant"),
            DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build()
    );

    public static final ResourceKey<Item> GRAFT_NEEDLE_KEY =
            ResourceKey.create(Registries.ITEM, id("graft_needle"));

    public static final Item GRAFT_NEEDLE = Registry.register(
            BuiltInRegistries.ITEM,
            GRAFT_NEEDLE_KEY,
            new GraftNeedleItem(new Item.Properties().setId(GRAFT_NEEDLE_KEY).stacksTo(16))
    );

    public static final ResourceKey<Item> FILLED_GRAFT_NEEDLE_KEY =
            ResourceKey.create(Registries.ITEM, id("filled_graft_needle"));

    public static final Item FILLED_GRAFT_NEEDLE = Registry.register(
            BuiltInRegistries.ITEM,
            FILLED_GRAFT_NEEDLE_KEY,
            new FilledGraftNeedleItem(new Item.Properties().setId(FILLED_GRAFT_NEEDLE_KEY).stacksTo(1))
    );

    public static final ResourceKey<Item> BIO_BAG_KEY =
            ResourceKey.create(Registries.ITEM, id("bio_bag"));

    public static final Item BIO_BAG = Registry.register(
            BuiltInRegistries.ITEM,
            BIO_BAG_KEY,
            new BioBagItem(new Item.Properties().setId(BIO_BAG_KEY).stacksTo(1))
    );

    public static final RecipeSerializer<NeedleFillRecipe> NEEDLE_FILL_SERIALIZER = Registry.register(
            BuiltInRegistries.RECIPE_SERIALIZER,
            id("needle_fill"),
            NeedleFillRecipe.SERIALIZER
    );

    public static final MenuType<ChimeraStationMenu> CHIMERA_STATION_MENU = Registry.register(
            BuiltInRegistries.MENU,
            id("chimera_station"),
            new MenuType<>(ChimeraStationMenu::new, FeatureFlags.VANILLA_SET)
    );

    public static final MenuType<BioBagMenu> BIO_BAG_MENU = Registry.register(
            BuiltInRegistries.MENU,
            id("bio_bag"),
            new MenuType<>(BioBagMenu::new, FeatureFlags.VANILLA_SET)
    );

    /**
     * Per-player synced Chimera state.
     * Note: {@code copyOnDeath()} is intentionally omitted here; conditional death persistence
     * is handled in {@code ChimeraEffectHandler} via {@code ServerPlayerEvents.COPY_FROM} and
     * {@code ChimeraConfig.get().persistOnDeath}.
     */
    public static final AttachmentType<ChimeraState> CHIMERA_STATE = AttachmentRegistry.<ChimeraState>builder()
            .initializer(() -> ChimeraState.EMPTY)
            .persistent(ChimeraState.CODEC)
            .syncWith(ChimeraState.STREAM_CODEC, AttachmentSyncPredicate.all())
            .buildAndRegister(id("chimera_state"));

    private ChimeraRegistries() {
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(BioSpliceChimeraMod.MOD_ID, path);
    }

    public static ChimeraState getState(Player player) {
        if (player == null) {
            return ChimeraState.EMPTY;
        }
        ChimeraState state = player.getAttached(CHIMERA_STATE);
        return state != null ? state : ChimeraState.EMPTY;
    }

    public static void init() {
        registerPayloads();
        registerCreativeTabs();
        registerDragonEggSwabHook();
        registerEquipmentHooks();
    }

    /**
     * Shift+Right-Click while holding a {@code minecraft:saddle} equips it to the Chimera Equipment slot
     * when a saddle-eligible Torso graft (Horse, Donkey, Mule, Camel, or Pig) is active.
     */
    private static void registerEquipmentHooks() {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (player.isSpectator() || !player.isShiftKeyDown()) {
                return InteractionResult.PASS;
            }
            ItemStack held = player.getItemInHand(hand);
            if (!held.is(Items.SADDLE)) {
                return InteractionResult.PASS;
            }
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            if (player instanceof ServerPlayer serverPlayer) {
                ChimeraEffectHandler.handleSaddleEquip(serverPlayer, held);
            }
            return InteractionResult.SUCCESS;
        });
    }

    /**
     * Allows BioSplice's {@code bio_swab} to swab a placed {@code minecraft:dragon_egg} block
     * (consuming 1 {@code biosplice:empty_vial} and yielding a decaying {@code dragon_egg_vial}
     * without teleporting the egg).
     */
    private static void registerDragonEggSwabHook() {
        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (player.isSpectator()) {
                return InteractionResult.PASS;
            }
            ItemStack held = player.getItemInHand(hand);
            if (!held.is(BioSpliceRegistries.BIO_SWAB)) {
                return InteractionResult.PASS;
            }
            if (!level.getBlockState(hitResult.getBlockPos()).is(Blocks.DRAGON_EGG)) {
                return InteractionResult.PASS;
            }
            if (level.isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            if (!(player instanceof ServerPlayer serverPlayer)) {
                return InteractionResult.SUCCESS;
            }

            ItemStack emptyVial = findEmptyVial(serverPlayer);
            if (emptyVial.isEmpty()) {
                serverPlayer.sendOverlayMessage(
                        Component.literal("You need an Empty Bio-Vial in your inventory to swab the Dragon Egg!")
                                .withStyle(ChatFormatting.YELLOW)
                );
                return InteractionResult.SUCCESS;
            }

            if (!serverPlayer.isCreative()) {
                emptyVial.shrink(1);
            }
            ItemStack eggVial = DragonVialItem.createEggVial(level.getGameTime());
            serverPlayer.getInventory().placeItemBackInInventory(eggVial, Prediction.PREDICTED);
            level.playSound(null, hitResult.getBlockPos(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.3f);
            serverPlayer.sendOverlayMessage(
                    Component.literal("Extracted Dragon Egg DNA Vial (100% potency — decays 5%/day)!")
                            .withStyle(ChatFormatting.LIGHT_PURPLE)
            );
            return InteractionResult.SUCCESS;
        });
    }

    private static ItemStack findEmptyVial(Player player) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.is(BioSpliceRegistries.EMPTY_VIAL)) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    private static void registerPayloads() {
        PayloadTypeRegistry.serverboundPlay().register(ChimeraGraftPayload.TYPE, ChimeraGraftPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ChimeraPurgePayload.TYPE, ChimeraPurgePayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ChimeraOozeMorphPayload.TYPE, ChimeraOozeMorphPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ChimeraUnequipPayload.TYPE, ChimeraUnequipPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(DragonTakeoffPayload.TYPE, DragonTakeoffPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(HeadAbilityPayload.TYPE, HeadAbilityPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ChimeraOozeTransitionPayload.TYPE, ChimeraOozeTransitionPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(AbilityCooldownPayload.TYPE, AbilityCooldownPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ChimeraNeedleInjectPayload.TYPE, ChimeraNeedleInjectPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ChimeraInjectionFxPayload.TYPE, ChimeraInjectionFxPayload.STREAM_CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ChimeraNeedleInjectPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> NeedleInjection.handle(player, payload.hand(), payload.slot()));
        });

        ServerPlayNetworking.registerGlobalReceiver(ChimeraGraftPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> {
                if (player.containerMenu.containerId == payload.containerId()
                        && player.containerMenu instanceof ChimeraStationMenu menu) {
                    menu.handleGraftRequest(player, payload.slot());
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(ChimeraPurgePayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> {
                if (player.containerMenu.containerId == payload.containerId()
                        && player.containerMenu instanceof ChimeraStationMenu menu) {
                    menu.handlePurgeRequest(player, payload.slot());
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(ChimeraOozeMorphPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> ChimeraEffectHandler.handleOozeMorphRequest(player, payload.target()));
        });

        ServerPlayNetworking.registerGlobalReceiver(ChimeraUnequipPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> ChimeraEffectHandler.handleEquipmentUnequip(player));
        });

        ServerPlayNetworking.registerGlobalReceiver(DragonTakeoffPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> DragonAbilities.handleTakeoff(player));
        });

        ServerPlayNetworking.registerGlobalReceiver(HeadAbilityPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            context.server().execute(() -> {
                // Each checks for its own Head graft, so at most one of them acts
                DragonAbilities.handleBreath(player);
                GoatCharge.handle(player);
            });
        });
    }

    private static void registerCreativeTabs() {
        ResourceKey<CreativeModeTab> biospliceTabKey =
                ResourceKey.create(Registries.CREATIVE_MODE_TAB, BioSpliceRegistries.id("main"));
        CreativeModeTabEvents.modifyOutputEvent(biospliceTabKey).register(output -> {
            output.accept(CHIMERA_STATION_ITEM);
            output.accept(CHIMERA_MANUAL);
            // BioSplice lists vials for the mobs it has profiles for; add the rest (the dragon has its own vials below)
            for (Genome genome : Genome.values()) {
                String id = genome.getSerializedName();
                if (genome.isCraftableGenome() && genome != Genome.ENDER_DRAGON
                        && MobDnaProfile.byId(Identifier.withDefaultNamespace(id)).isEmpty()) {
                    output.accept(createMobDnaVial(id));
                }
            }
            output.accept(DRAGON_EGG_VIAL);
            output.accept(DRAGON_BREATH_VIAL);
            output.accept(DARK_OOZE_VIAL);
            output.accept(WHITE_OOZE_VIAL);
            output.accept(DARK_OOZE_CLEANSER);
            output.accept(GRAFT_NEEDLE);
            output.accept(BIO_BAG);
        });
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(output -> output.accept(CHIMERA_STATION_ITEM));
    }

    /**
     * Builds a pre-filled 100%-purity Adult {@code biosplice:dna_vial} for Bio-Swab-only mobs
     * (such as Fox and Pig) that are not in BioSplice's {@code MobDnaProfile} creative tab list.
     *
     * <p>Parses through {@link DnaVialComponent#CODEC} (omitting the optional {@code stage} field so it
     * defaults to Adult) to stay binary-compatible across BioSplice builds whose {@code stage} field is
     * either {@code String} or {@code DnaLifeStage}.
     */
    private static ItemStack createMobDnaVial(String mobPath) {
        ItemStack stack = new ItemStack(BioSpliceRegistries.DNA_VIAL);
        try {
            JsonObject json = new JsonObject();
            json.addProperty("mob_id", Identifier.withDefaultNamespace(mobPath).toString());
            json.addProperty("sample_units", 20.0);
            json.addProperty("purity", 100);
            DnaVialComponent.CODEC.parse(JsonOps.INSTANCE, json)
                    .result()
                    .ifPresent(comp -> stack.set(BioSpliceRegistries.DNA_VIAL_COMPONENT, comp));
        } catch (Throwable t) {
            BioSpliceChimeraMod.LOGGER.warn("Could not build Creative Tab DNA vial for {}: {}", mobPath, t.getMessage());
        }
        return stack;
    }
}
