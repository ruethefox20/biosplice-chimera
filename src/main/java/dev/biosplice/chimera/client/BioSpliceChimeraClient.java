package dev.biosplice.chimera.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.item.ChimeraManualItem;
import dev.biosplice.chimera.item.FilledGraftNeedleItem;
import dev.biosplice.chimera.network.AbilityCooldownPayload;
import dev.biosplice.chimera.network.ChimeraInjectionFxPayload;
import dev.biosplice.chimera.network.ChimeraOozeTransitionPayload;
import dev.biosplice.chimera.network.ChimeraUnequipPayload;
import dev.biosplice.chimera.state.ChimeraState;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;

public final class BioSpliceChimeraClient implements ClientModInitializer {
    private static KeyMapping oozeMorphKey;
    private static KeyMapping headAbilityKey;
    private static boolean wasUseDown = false;

    @Override
    public void onInitializeClient() {
        MenuScreens.register(ChimeraRegistries.CHIMERA_STATION_MENU, ChimeraStationScreen::new);
        MenuScreens.register(ChimeraRegistries.BIO_BAG_MENU, BioBagScreen::new);
        ChimeraManualItem.clientOpener = () -> Minecraft.getInstance().setScreenAndShow(new ChimeraManualScreen());
        FilledGraftNeedleItem.clientOpener = hand -> Minecraft.getInstance().setScreenAndShow(new ChimeraNeedleScreen(hand));
        HudElementRegistry.addLast(ChimeraRegistries.id("chimera_hud"), new ChimeraHudOverlay());

        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
            VanillaMobPartCache.init(context);
            if (entityRenderer instanceof AvatarRenderer<?> avatarRenderer) {
                helper.register(new ChimeraAttachmentLayer(avatarRenderer));
            } else {
                registerMobOozeLayer(entityRenderer, helper);
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(ChimeraOozeTransitionPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientOozeTransition.start(
                        payload.entityId(),
                        payload.receding(),
                        payload.durationTicks(),
                        payload.target().orElse(null),
                        payload.variant()
                )));

        ClientPlayNetworking.registerGlobalReceiver(AbilityCooldownPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientHeadAbilities.onCooldownSync(
                        payload.ability(), payload.readyAtGameTime(), payload.totalTicks())));

        ClientPlayNetworking.registerGlobalReceiver(ChimeraInjectionFxPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientNeedleInjection.start(
                        payload.entityId(), payload.slot(), payload.genome(), payload.durationTicks())));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientOozeTransition.clear();
            ClientNeedleInjection.clear();
            ClientDragonAbilities.reset();
            ClientHeadAbilities.reset();
        });

        oozeMorphKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.biosplice_chimera.ooze_morph",
                InputConstants.KEY_J,
                KeyMapping.Category.GAMEPLAY
        ));

        // Shared by every active Head ability. The id keeps its first name so players' own key bindings carry over.
        // B: free in vanilla 26.3 (F3+B is only a debug combo), BioSplice, Walkers and this addon
        headAbilityKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.biosplice_chimera.dragon_breath",
                InputConstants.KEY_B,
                KeyMapping.Category.GAMEPLAY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Shift+Right-Click with an empty main hand unequips the Chimera Equipment slot (works in air or on blocks)
            boolean useDown = client.options.keyUse.isDown();
            if (useDown && !wasUseDown
                    && client.mouseHandler.isMouseGrabbed()
                    && client.player != null
                    && client.player.isShiftKeyDown()
                    && client.player.getMainHandItem().isEmpty()
                    && ChimeraRegistries.getState(client.player).equipped().isPresent()) {
                ClientPlayNetworking.send(new ChimeraUnequipPayload());
            }
            wasUseDown = useDown;

            ClientDragonAbilities.tick(client);
            ClientHeadAbilities.tick(client, headAbilityKey);

            while (oozeMorphKey != null && oozeMorphKey.consumeClick()) {
                if (client.player == null) {
                    continue;
                }
                if (ClientOozeTransition.isActive(client.player.getId())) {
                    client.player.sendOverlayMessage(
                            Component.literal("Dark Ooze transformation already in progress...")
                                    .withStyle(ChatFormatting.DARK_PURPLE)
                    );
                    continue;
                }
                ChimeraState state = ChimeraRegistries.getState(client.player);
                if (!state.hasAnyCorruption()) {
                    client.player.sendOverlayMessage(
                            Component.literal("Ooze Corruption is required to assume absorbed forms.")
                                    .withStyle(ChatFormatting.GRAY)
                    );
                    continue;
                }
                if (state.absorbedHistory().isEmpty()) {
                    client.player.sendOverlayMessage(
                            Component.literal("The Dark Ooze has absorbed no genomes yet. Graft a DNA Vial first.")
                                    .withStyle(ChatFormatting.DARK_PURPLE)
                    );
                    continue;
                }
                client.setScreenAndShow(new ChimeraOozeMorphScreen());
            }
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerMobOozeLayer(
            LivingEntityRenderer<?, ?, ?> renderer,
            LivingEntityRenderLayerRegistrationCallback.RegistrationHelper helper
    ) {
        helper.register(new ChimeraMobOozeLayer((LivingEntityRenderer) renderer));
    }
}
