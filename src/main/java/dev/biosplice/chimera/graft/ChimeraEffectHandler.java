package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.BioSpliceChimeraMod;
import dev.biosplice.chimera.ChimeraConfig;
import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.network.ChimeraOozeTransitionPayload;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.EquipmentType;
import dev.biosplice.chimera.state.GraftEntry;
import dev.biosplice.chimera.state.OozeVariant;
import dev.tocraft.walkers.api.PlayerShape;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Applies Injection Chimera Vial effects, Dark Ooze corruption spread/drain, and Walkers absorbed-genome morphing.
 *
 * <p>Never touches Pehkui {@code WIDTH}, {@code HEIGHT}, or {@code EYE_HEIGHT} to avoid
 * clobbering or being clobbered by BioSplice's {@code MorphShapeApplier.resetPehkui}.
 */
public final class ChimeraEffectHandler {
    private static final int RECONCILE_INTERVAL_TICKS = 15;
    private static final int ECHOLOCATION_INTERVAL_TICKS = 100;
    private static final int ECHOLOCATION_DURATION_TICKS = 60;
    private static final double ECHOLOCATION_RADIUS = 16.0;

    private static final int OOZE_BLINDNESS_INTERVAL_TICKS = 400; // every 20s
    private static final int OOZE_BLINDNESS_DURATION_TICKS = 30;  // 1.5s flicker
    private static final int OOZE_SPREAD_INTERVAL_TICKS = 1200;   // every 60s
    public static final int OOZE_MORPH_CORRUPTION_COST = 5;
    public static final int OOZE_TRANSITION_MORPH_TICKS = 50;     // 2.50s 3-stage morph-in
    public static final int OOZE_TRANSITION_UNMORPH_TICKS = 30;   // 1.50s receding unmorph-out

    private static final class PendingOozeMorph {
        final Genome target;
        final OozeVariant variant;
        final long startTick;
        final long executeAtTick;
        boolean stage2Sent;
        boolean stage3Sent;

        PendingOozeMorph(Genome target, OozeVariant variant, long startTick, long executeAtTick) {
            this.target = target;
            this.variant = variant;
            this.startTick = startTick;
            this.executeAtTick = executeAtTick;
        }
    }

    private static final String MODIFIER_PREFIX = "inject_";
    /** Every attribute a graft can touch. */
    private static final Set<Holder<Attribute>> GRAFT_ATTRIBUTES =
            Arrays.stream(Stat.values()).map(Stat::attribute).filter(Objects::nonNull).collect(Collectors.toUnmodifiableSet());

    private static final Map<UUID, Boolean> LAST_SUPPRESSED = new HashMap<>();
    private static final Map<UUID, PendingOozeMorph> PENDING_OOZE_MORPHS = new HashMap<>();
    /** keepInventory + persistOnDeath off: equipment to hand back to the respawned player. */
    private static final Map<UUID, ItemStack> PENDING_EQUIPMENT_RETURN = new HashMap<>();

    private ChimeraEffectHandler() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(ChimeraEffectHandler::onServerTick);

        // Conditional death persistence controlled by config/biosplice_chimera.json -> persistOnDeath
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            ChimeraState oldState = ChimeraRegistries.getState(oldPlayer);
            if (alive || ChimeraConfig.get().persistOnDeath) {
                if (oldState.hasAnyData()) {
                    newPlayer.setAttached(ChimeraRegistries.CHIMERA_STATE, oldState);
                }
            } else {
                // Grafts, corruption, absorbed history and equipment reset, but the Field Manual's "ever spliced"
                // record is reference knowledge, not an active effect: it always survives death.
                if (!oldState.splicedHistory().isEmpty()) {
                    newPlayer.setAttached(ChimeraRegistries.CHIMERA_STATE, new ChimeraState(
                            Map.of(), 0, 0, List.of(), Optional.empty(), oldState.splicedHistory()));
                }
                if (oldState.equipped().isPresent() && keepsInventory(oldPlayer)) {
                    // With keepInventory on the Saddle is kept like any equipment: hand it back after respawn
                    // (with keepInventory off it was already dropped on death, see AFTER_DEATH below).
                    PENDING_EQUIPMENT_RETURN.put(newPlayer.getUUID(), new ItemStack(oldState.equipped().get().item()));
                }
            }
            LAST_SUPPRESSED.remove(oldPlayer.getUUID());
            PENDING_OOZE_MORPHS.remove(oldPlayer.getUUID());
        });

        // persistOnDeath off: the Saddle lives in Chimera state, not the inventory, so vanilla never drops it. Drop it
        // here like vanilla drops equipment on death (unless keepInventory, in which case COPY_FROM hands it back).
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof ServerPlayer player) || ChimeraConfig.get().persistOnDeath) {
                return;
            }
            ChimeraState state = ChimeraRegistries.getState(player);
            if (state.equipped().isEmpty() || keepsInventory(player)) {
                return;
            }
            // No need to clear it from the dead player's state: with persistOnDeath off that state is discarded on respawn.
            ItemEntity drop = player.createItemStackToDrop(new ItemStack(state.equipped().get().item()), true, false);
            if (drop != null) {
                player.level().addFreshEntity(drop);
            }
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            ItemStack returned = PENDING_EQUIPMENT_RETURN.remove(newPlayer.getUUID());
            if (returned != null && !newPlayer.getInventory().add(returned)) {
                ItemEntity overflow = newPlayer.createItemStackToDrop(returned, false, true);
                if (overflow != null) {
                    newPlayer.level().addFreshEntity(overflow);
                }
            }
            // COPY_FROM runs on the new ServerPlayer before it's connected/added to the level, so the setAttached there
            // updates the server copy but never reaches the client: the respawned client player started empty (station,
            // HUD and attachment models all showed a wiped state, while server-side effects were fine). Fabric's
            // setAttached skips syncing when the value is equal, so re-setting the same state does nothing; clear it and
            // set it again now that the player is live, which sends two real changes and leaves the client in sync.
            ChimeraState carried = ChimeraRegistries.getState(newPlayer);
            if (carried.hasAnyData()) {
                newPlayer.removeAttached(ChimeraRegistries.CHIMERA_STATE);
                newPlayer.setAttached(ChimeraRegistries.CHIMERA_STATE, carried);
            }
            reconcilePlayerState(newPlayer, ChimeraGuard.isSuppressed(newPlayer));
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            reconcilePlayerState(player, ChimeraGuard.isSuppressed(player));
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.getPlayer().getUUID();
            LAST_SUPPRESSED.remove(id);
            PENDING_OOZE_MORPHS.remove(id);
            PENDING_EQUIPMENT_RETURN.remove(id);
        });

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            LAST_SUPPRESSED.clear();
            PENDING_OOZE_MORPHS.clear();
        });
    }

    private static boolean keepsInventory(ServerPlayer player) {
        return player.level().getGameRules().get(GameRules.KEEP_INVENTORY);
    }

    /**
     * Called immediately by {@link ChimeraGuard} on Walkers shape swap.
     */
    public static void onSuppressionChanged(ServerPlayer player, boolean suppressed) {
        LAST_SUPPRESSED.put(player.getUUID(), suppressed);
        reconcilePlayerState(player, suppressed);
    }

    /**
     * Makes the graft modifiers on the player exactly those of the current (slot, genome) grafts: stale ones are
     * removed, missing or changed ones applied, everything else is left alone.
     */
    public static void reconcilePlayerState(ServerPlayer player, boolean suppressed) {
        ChimeraState state = ChimeraRegistries.getState(player);
        Map<Holder<Attribute>, Map<Identifier, AttributeModifier>> wanted = new HashMap<>();
        if (!suppressed) {
            state.grafts().forEach((slot, entry) -> {
                for (ChimeraEffects.Mod mod : ChimeraEffects.modifiers(slot, entry.genome())) {
                    if (mod.attribute() == null || !mod.stat().activeFor(player)) {
                        continue;
                    }
                    Identifier id = modifierId(slot, entry.genome(), mod);
                    wanted.computeIfAbsent(mod.attribute(), a -> new HashMap<>())
                            .put(id, new AttributeModifier(id,
                                    mod.amount() * entry.potencyMultiplier() * mod.stat().shareFor(player, entry), mod.operation()));
                }
            });
        }
        for (Holder<Attribute> attribute : GRAFT_ATTRIBUTES) {
            AttributeInstance inst = player.getAttribute(attribute);
            if (inst != null) {
                syncModifiers(inst, wanted.getOrDefault(attribute, Map.of()));
            }
        }
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    /**
     * Equips a physical {@code minecraft:saddle} into the dedicated Equipment slot when a compatible
     * Torso graft (Horse, Donkey, Mule, Camel, or Pig) is active.
     */
    public static void handleSaddleEquip(ServerPlayer player, ItemStack held) {
        if (!player.isAlive()) {
            return;
        }
        if (ChimeraGuard.isSuppressed(player)) {
            player.sendOverlayMessage(
                    Component.literal("Cannot equip Saddle while morphed! Return to human form first.")
                            .withStyle(ChatFormatting.RED)
            );
            return;
        }
        ChimeraState state = ChimeraRegistries.getState(player);
        GraftEntry torso = state.get(BodySlot.TORSO);
        if (torso == null || !EquipmentType.SADDLE.isCompatibleWith(torso.genome())) {
            player.sendOverlayMessage(
                    Component.translatable("message.biosplice_chimera.saddle_needs_torso")
                            .withStyle(ChatFormatting.YELLOW)
            );
            return;
        }
        if (state.equipped().isPresent() && state.equipped().get() == EquipmentType.SADDLE) {
            player.sendOverlayMessage(
                    Component.literal("Saddle is already equipped. (Shift+Right-Click with empty hand to unequip)")
                            .withStyle(ChatFormatting.GRAY)
            );
            return;
        }
        if (!player.isCreative()) {
            held.shrink(1);
        }
        ChimeraState updated = state.withEquipped(Optional.of(EquipmentType.SADDLE));
        player.setAttached(ChimeraRegistries.CHIMERA_STATE, updated);

        SoundEvent equipSound = switch (torso.genome()) {
            case PIG -> SoundEvents.PIG_SADDLE.value();
            case CAMEL -> SoundEvents.CAMEL_SADDLE.value();
            default -> SoundEvents.HORSE_SADDLE.value();
        };
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                equipSound, SoundSource.PLAYERS, 0.9f, 1.0f);
        player.sendOverlayMessage(
                Component.literal("Equipped Saddle! (Shift+Right-Click with empty hand to unequip)")
                        .withStyle(ChatFormatting.GREEN)
        );
    }

    /**
     * Unequips the active Equipment slot (triggered by Shift+Right-Click with an empty hand) and
     * returns the physical item in Survival mode.
     */
    public static void handleEquipmentUnequip(ServerPlayer player) {
        if (!player.isAlive() || ChimeraGuard.isSuppressed(player)) {
            return;
        }
        ChimeraState state = ChimeraRegistries.getState(player);
        if (state.equipped().isEmpty()) {
            return;
        }
        EquipmentType type = state.equipped().get();
        ChimeraState updated = state.withEquipped(Optional.empty());
        player.setAttached(ChimeraRegistries.CHIMERA_STATE, updated);
        if (!player.isCreative()) {
            player.getInventory().placeItemBackInInventory(new ItemStack(type.item()), Prediction.PREDICTED);
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.SADDLE_UNEQUIP.value(), SoundSource.PLAYERS, 0.9f, 1.0f);
        player.sendOverlayMessage(
                Component.literal("Unequipped " + type.displayName() + ".")
                        .withStyle(ChatFormatting.AQUA)
        );
    }

    /**
     * Auto-unequips and refunds the Equipment slot whenever a Torso graft is purged or replaced
     * with an incompatible genome.
     */
    public static ChimeraState validateEquipmentForTorso(ServerPlayer player, ChimeraState state) {
        if (state.equipped().isEmpty()) {
            return state;
        }
        EquipmentType type = state.equipped().get();
        GraftEntry torso = state.get(BodySlot.TORSO);
        if (torso != null && type.isCompatibleWith(torso.genome())) {
            return state;
        }
        ChimeraState cleaned = state.withEquipped(Optional.empty());
        player.setAttached(ChimeraRegistries.CHIMERA_STATE, cleaned);
        if (!player.isCreative()) {
            player.getInventory().placeItemBackInInventory(new ItemStack(type.item()), Prediction.PREDICTED);
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.SADDLE_UNEQUIP.value(), SoundSource.PLAYERS, 0.85f, 0.95f);
        player.sendOverlayMessage(
                Component.literal(type.displayName() + " unequipped — incompatible Torso.")
                        .withStyle(ChatFormatting.YELLOW)
        );
        return cleaned;
    }

    /**
     * Creative-only full purge of Dark Ooze Corruption (triggered by {@code DarkOozeCleanserItem}).
     */
    public static void purgeDarkOozeCorruption(ServerPlayer player) {
        PENDING_OOZE_MORPHS.remove(player.getUUID());
        ChimeraState current = ChimeraRegistries.getState(player);
        ChimeraState cleaned = current.withCorruptionPurged();
        player.setAttached(ChimeraRegistries.CHIMERA_STATE, cleaned);
        if (PlayerShape.getCurrentShape(player) != null) {
            PlayerShape.updateShapes(player, null);
        }
        reconcilePlayerState(player, ChimeraGuard.isSuppressed(player));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.2f);
        player.sendOverlayMessage(
                Component.literal("Ooze Corruption purged! (0%)")
                        .withStyle(ChatFormatting.AQUA)
        );
    }

    /**
     * Triggered by {@code ChimeraOozeMorphPayload} from {@code ChimeraOozeMorphScreen}:
     * unmorphs immediately with a 1.5s receding ooze pulse (when {@code targetOpt} is empty),
     * or starts a 3-stage 2.5s engulfing morph-in transition into the chosen absorbed genome (+5 Corruption
     * to the dominant active Ooze variant).
     */
    public static void handleOozeMorphRequest(ServerPlayer player, Optional<Genome> targetOpt) {
        if (!player.isAlive()) {
            return;
        }
        ChimeraState state = ChimeraRegistries.getState(player);
        if (!state.hasAnyCorruption()) {
            player.sendOverlayMessage(
                    Component.literal("Ooze Corruption is required to assume absorbed forms.")
                            .withStyle(ChatFormatting.GRAY)
            );
            return;
        }

        OozeVariant variant = state.dominantOozeVariant();
        UUID uuid = player.getUUID();
        if (PENDING_OOZE_MORPHS.containsKey(uuid)) {
            player.sendOverlayMessage(
                    Component.literal(variant.displayName() + " transformation already in progress...")
                            .withStyle(variant.chatPrimary())
            );
            return;
        }

        // Unmorph back to human (free) + 1.5s receding ooze visual & particle burst
        if (targetOpt.isEmpty()) {
            if (PlayerShape.getCurrentShape(player) == null) {
                player.sendOverlayMessage(
                        Component.literal("Already in human form.").withStyle(ChatFormatting.GRAY)
                );
                return;
            }
            PlayerShape.updateShapes(player, null);
            reconcilePlayerState(player, ChimeraGuard.isSuppressed(player));
            playOozeTransitionSounds(player, true, variant);
            emitUnmorphParticles(player, variant);
            broadcastOozeTransition(player, true, OOZE_TRANSITION_UNMORPH_TICKS, Optional.empty(), variant);
            player.sendOverlayMessage(
                    Component.literal("The " + variant.displayName() + " recedes — returned to human form.")
                            .withStyle(variant.chatSecondary())
            );
            return;
        }

        Genome target = targetOpt.get();
        if (!target.isCraftableGenome() || !state.absorbedHistory().contains(target)) {
            player.sendOverlayMessage(
                    Component.literal("The " + variant.displayName() + " has not absorbed " + target.displayName() + " yet.")
                            .withStyle(ChatFormatting.RED)
            );
            return;
        }

        long now = player.level().getServer().getTickCount();
        PENDING_OOZE_MORPHS.put(uuid, new PendingOozeMorph(target, variant, now, now + OOZE_TRANSITION_MORPH_TICKS));
        playOozeTransitionSounds(player, false, variant);
        emitSwirlParticles(player, 0.1, variant);
        broadcastOozeTransition(player, false, OOZE_TRANSITION_MORPH_TICKS, Optional.of(target), variant);
        player.sendOverlayMessage(
                Component.literal(variant.displayName() + " seeping across your limbs...")
                        .withStyle(variant.chatPrimary())
        );
    }

    private static void tickPendingOozeMorph(ServerPlayer player, PendingOozeMorph pending, long tick) {
        long elapsed = tick - pending.startTick;
        double progress = Math.max(0.0, Math.min(1.0, elapsed / (double) OOZE_TRANSITION_MORPH_TICKS));
        OozeVariant variant = pending.variant;

        // Swirling ooze particles every 3 ticks (adapted from BioSplice's MorphVisualEffects)
        if ((elapsed % 3L) == 0L) {
            emitSwirlParticles(player, progress, variant);
        }

        // Stage 2 (30% = 0.75s): Reshaping + midpoint squelch
        if (!pending.stage2Sent && progress >= 0.30) {
            pending.stage2Sent = true;
            ServerLevel level = player.level();
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.SLIME_SQUISH_SMALL, SoundSource.PLAYERS, 0.75f,
                    variant == OozeVariant.WHITE ? 0.95f : 0.55f);
            player.sendOverlayMessage(
                    Component.literal(variant.displayName() + " reshaping your form (" + pending.target.displayName() + ")...")
                            .withStyle(variant.chatPrimary())
            );
        }

        // Stage 3 (75% = 1.88s): Consumed
        if (!pending.stage3Sent && progress >= 0.75) {
            pending.stage3Sent = true;
            player.sendOverlayMessage(
                    Component.literal(variant.displayName() + " consuming your form (" + pending.target.displayName() + ")...")
                            .withStyle(variant.chatPrimary())
            );
        }
    }

    private static void completePendingOozeMorph(ServerPlayer player, PendingOozeMorph pending) {
        ChimeraState state = ChimeraRegistries.getState(player);
        if (!state.hasAnyCorruption() || !player.isAlive()) {
            return;
        }
        Genome target = pending.target;
        OozeVariant variant = pending.variant;
        EntityType<?> entityType = BuiltInRegistries.ENTITY_TYPE.getValue(
                Identifier.withDefaultNamespace(target.getSerializedName()));
        Entity created = entityType.create(player.level(), EntitySpawnReason.COMMAND);
        if (!(created instanceof LivingEntity living)) {
            player.sendOverlayMessage(
                    Component.literal("Could not form absorbed shape: " + target.displayName())
                            .withStyle(ChatFormatting.RED)
            );
            return;
        }

        boolean changed = PlayerShape.updateShapes(player, living);
        if (!changed) {
            player.sendOverlayMessage(
                    Component.literal("Walkers rejected shape transform for " + target.displayName() + ".")
                            .withStyle(ChatFormatting.RED)
            );
            return;
        }

        ChimeraState updated = state.withAddedCorruption(variant, OOZE_MORPH_CORRUPTION_COST);
        player.setAttached(ChimeraRegistries.CHIMERA_STATE, updated);
        reconcilePlayerState(player, true);
        emitUnmorphParticles(player, variant);

        player.sendOverlayMessage(
                Component.literal(variant.displayName() + " Morph: " + target.displayName()
                                + " — Corruption " + updated.corruption(variant) + "%")
                        .withStyle(variant.chatPrimary())
        );
    }

    private static void emitSwirlParticles(ServerPlayer player, double progress, OozeVariant variant) {
        ServerLevel level = player.level();
        double angle = progress * Math.PI * 6.0;
        double radius = 0.65 - 0.15 * progress;
        double y = player.getY() + 0.2 + progress * player.getBbHeight();
        double px = player.getX() + Math.cos(angle) * radius;
        double pz = player.getZ() + Math.sin(angle) * radius;
        double ox = player.getX() - Math.cos(angle) * radius;
        double oz = player.getZ() - Math.sin(angle) * radius;

        level.sendParticles(variant.primaryParticle(), px, y, pz, 3, 0.12, 0.15, 0.12, 0.05);
        level.sendParticles(variant.secondaryParticle(), ox, y, oz, 2, 0.10, 0.10, 0.10, 0.01);
        if (progress >= 0.25) {
            level.sendParticles(variant.stage2Particle(), player.getX(), y, player.getZ(), 2, 0.25, 0.15, 0.25, 0.02);
        }
    }

    private static void emitUnmorphParticles(ServerPlayer player, OozeVariant variant) {
        ServerLevel level = player.level();
        double cy = player.getY() + player.getBbHeight() * 0.5;
        level.sendParticles(variant.primaryParticle(), player.getX(), cy, player.getZ(), 14, 0.35, 0.55, 0.35, 0.08);
        level.sendParticles(variant.secondaryParticle(), player.getX(), cy, player.getZ(), 8, 0.30, 0.45, 0.30, 0.03);
    }

    private static void playOozeTransitionSounds(ServerPlayer player, boolean receding, OozeVariant variant) {
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 0.85f, variant.squishPitch(receding));
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                variant.secondarySound(), SoundSource.PLAYERS,
                variant == OozeVariant.WHITE ? 0.45f : 0.50f, variant.secondarySoundPitch(receding));
    }

    private static void broadcastOozeTransition(
            ServerPlayer player,
            boolean receding,
            int durationTicks,
            Optional<Genome> target,
            OozeVariant variant
    ) {
        ChimeraOozeTransitionPayload payload =
                new ChimeraOozeTransitionPayload(player.getId(), receding, durationTicks, target, variant);
        ServerPlayNetworking.send(player, payload);
        for (ServerPlayer watcher : PlayerLookup.tracking(player)) {
            if (watcher != player) {
                ServerPlayNetworking.send(watcher, payload);
            }
        }
    }

    private static Identifier modifierId(BodySlot slot, Genome genome, ChimeraEffects.Mod mod) {
        return ChimeraRegistries.id(MODIFIER_PREFIX + slot.getSerializedName() + "_"
                + genome.getSerializedName() + "_" + mod.key().toLowerCase(Locale.ROOT));
    }

    private static void onServerTick(MinecraftServer server) {
        long tick = server.getTickCount();
        boolean runPeriodic = (tick % RECONCILE_INTERVAL_TICKS) == 0;
        boolean runGlow = (tick % ECHOLOCATION_INTERVAL_TICKS) == 0;
        boolean runOozeBlind = (tick % OOZE_BLINDNESS_INTERVAL_TICKS) == 0;
        boolean runOozeSpread = (tick % OOZE_SPREAD_INTERVAL_TICKS) == 0;

        MobAttitudes.tickHunters(tick);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive()) {
                PENDING_OOZE_MORPHS.remove(player.getUUID());
                continue;
            }

            PendingOozeMorph pending = PENDING_OOZE_MORPHS.get(player.getUUID());
            if (pending != null) {
                if (tick >= pending.executeAtTick) {
                    PENDING_OOZE_MORPHS.remove(player.getUUID());
                    completePendingOozeMorph(player, pending);
                } else {
                    tickPendingOozeMorph(player, pending, tick);
                }
            }

            ChimeraState state = ChimeraRegistries.getState(player);
            if (state.isEmpty() && !state.hasAnyCorruption()) {
                if (runPeriodic) {
                    reconcilePlayerState(player, true);
                }
                continue;
            }

            boolean suppressed = ChimeraGuard.isSuppressed(player);
            Boolean prev = LAST_SUPPRESSED.put(player.getUUID(), suppressed);
            if (prev == null || prev != suppressed) {
                reconcilePlayerState(player, suppressed);
            }
            if (suppressed) {
                continue;
            }

            Set<Trait> traits = ChimeraEffects.traits(state);

            // Checked every tick so the glide responds immediately
            if (traits.contains(Trait.SNEAK_SLOW_FALL)) {
                tickSneakGlide(player);
            }

            MobTraits.tick(player, traits, tick);

            if (runPeriodic) {
                reconcilePlayerState(player, false);
                if (traits.contains(Trait.WATER_BREATHING)) {
                    player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, true));
                }
                if (traits.contains(Trait.FIRE_RESISTANCE)) {
                    player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, true));
                }
                if (traits.contains(Trait.NIGHT_VISION)) {
                    // >200 ticks so the night-vision fade-out flicker never shows while refreshed
                    player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, true));
                }
            }

            if (runGlow && traits.contains(Trait.ECHOLOCATION)) {
                pulseEcholocation(player);
            }

            if (runOozeBlind && traits.contains(Trait.OOZE_BLINDNESS)
                    && !player.isCreative() && !player.isSpectator()) {
                player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, OOZE_BLINDNESS_DURATION_TICKS, 0, true, false, false));
            }

            if (runOozeSpread && state.hasAnyCorruption() && !player.isCreative() && !player.isSpectator()) {
                ChimeraState spreadState = state;
                for (OozeVariant variant : OozeVariant.values()) {
                    if (spreadState.corruption(variant) > 0) {
                        spreadState = tickOozeSpread(player, spreadState, variant);
                    }
                }
            }
        }
    }

    private static ChimeraState tickOozeSpread(ServerPlayer player, ChimeraState state, OozeVariant variant) {
        List<BodySlot> candidates = new ArrayList<>();
        for (BodySlot slot : BodySlot.values()) {
            GraftEntry entry = state.get(slot);
            if (entry != null && !entry.genome().isOozeGenome()) {
                candidates.add(slot);
            }
        }
        if (candidates.isEmpty()) {
            return state;
        }
        double chance = state.corruption(variant) / 250.0;
        if (player.getRandom().nextDouble() >= chance) {
            return state;
        }
        BodySlot victim = candidates.get(player.getRandom().nextInt(candidates.size()));
        ChimeraState updated = state.withGraft(victim, new GraftEntry(variant.overwriteGenome(), player.level().getGameTime()));
        player.setAttached(ChimeraRegistries.CHIMERA_STATE, updated);
        updated = validateEquipmentForTorso(player, updated);
        reconcilePlayerState(player, false);
        player.sendOverlayMessage(
                Component.literal(variant.displayName() + " consumed your " + victim.displayName() + " graft!")
                        .withStyle(variant.chatPrimary())
        );
        return updated;
    }

    private static void tickSneakGlide(ServerPlayer player) {
        if (!player.onGround()
                && !player.isInWater()
                && player.isShiftKeyDown()
                && player.getDeltaMovement().y < -0.08) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 15, 0, true, false, false));
        }
    }

    /** Simple radius scan: makes nearby mobs glow (visible through walls) for a few seconds. */
    private static void pulseEcholocation(ServerPlayer player) {
        ServerLevel level = player.level();
        AABB box = player.getBoundingBox().inflate(ECHOLOCATION_RADIUS);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box, Mob::isAlive)) {
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, ECHOLOCATION_DURATION_TICKS, 0, true, false, false));
        }
    }

    private static void syncModifiers(AttributeInstance inst, Map<Identifier, AttributeModifier> wanted) {
        for (AttributeModifier present : List.copyOf(inst.getModifiers())) {
            Identifier id = present.id();
            if (id.getNamespace().equals(BioSpliceChimeraMod.MOD_ID) && id.getPath().startsWith(MODIFIER_PREFIX)
                    && !present.equals(wanted.get(id))) {
                inst.removeModifier(id);
            }
        }
        for (AttributeModifier modifier : wanted.values()) {
            if (!inst.hasModifier(modifier.id())) {
                inst.addTransientModifier(modifier);
            }
        }
    }
}
