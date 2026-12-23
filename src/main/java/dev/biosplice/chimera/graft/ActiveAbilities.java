package dev.biosplice.chimera.graft;

import dev.biosplice.chimera.ChimeraRegistries;
import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.network.AbilityCooldownPayload;
import dev.biosplice.chimera.state.BodySlot;
import dev.biosplice.chimera.state.ChimeraState;
import dev.biosplice.chimera.state.GraftEntry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Abilities the player triggers with the ability key. The client names the one it wants; the server checks graft,
 * morph and cooldown and does the rest. Dragon Breath and Goat Charge take longer than one tick and look after
 * themselves in {@link DragonAbilities} and {@link GoatCharge}.
 */
public final class ActiveAbilities {
    /** Which ability comes first on the key when several grafts have one. */
    private static final BodySlot[] ORDER = {BodySlot.HEAD, BodySlot.TORSO, BodySlot.LEFT_ARM, BodySlot.RIGHT_ARM};

    interface Action {
        /**
         * @param power the graft's potency, 1.0 for nearly all of them
         * @return false if nothing happened, so that there is no cooldown
         */
        boolean use(ServerPlayer player, float power);
    }

    private record Ability(int cooldownTicks, Action action) {
    }

    private static final Map<Trait, Ability> ABILITIES = new EnumMap<>(Trait.class);
    private static final Map<UUID, Map<Trait, Long>> READY_AT = new HashMap<>();

    static {
        ABILITIES.put(Trait.POTION_THROW, new Ability(100, AbilityActions::throwPotion));
        ABILITIES.put(Trait.FANG_ATTACK, new Ability(120, AbilityActions::fangAttack));
        ABILITIES.put(Trait.VANISH, new Ability(600, AbilityActions::vanish));
        ABILITIES.put(Trait.UNDERWATER_DASH, new Ability(60, AbilityActions::dash));
        ABILITIES.put(Trait.ROAR, new Ability(200, AbilityActions::roar));
        ABILITIES.put(Trait.SNIFF, new Ability(6000, AbilityActions::sniff));
        ABILITIES.put(Trait.WIND_BURST, new Ability(60, AbilityActions::windBurst));
        ABILITIES.put(Trait.FIREBALL, new Ability(80, AbilityActions::fireball));
        ABILITIES.put(Trait.SNOWBALLS, new Ability(10, AbilityActions::snowball));
        ABILITIES.put(Trait.BLAST, new Ability(400, AbilityActions::blast));
        ABILITIES.put(Trait.LEVITATION_BOLT, new Ability(120, AbilityActions::levitationBolt));
        ABILITIES.put(Trait.SONIC_BOOM, new Ability(600, AbilityActions::sonicBoom));
        ABILITIES.put(Trait.WITHER_SKULL, new Ability(40, AbilityActions::witherSkull));
    }

    private ActiveAbilities() {
    }

    public static void init() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> READY_AT.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> READY_AT.clear());
    }

    private static boolean isAbility(Trait trait) {
        return trait == Trait.DRAGON_BREATH || trait == Trait.RAM_CHARGE || ABILITIES.containsKey(trait);
    }

    /** Whether the ground is right for {@link Trait#SNIFF}; the client uses it to explain a refusal. */
    public static boolean canSniffHere(Player player) {
        return AbilityActions.canSniffHere(player);
    }

    /** Health the player must have more of for {@link Trait#BLAST}. */
    public static float blastCost() {
        return AbilityActions.BLAST_COST;
    }

    public static int cooldownTicks(Trait ability) {
        return ABILITIES.get(ability).cooldownTicks;
    }

    /** The player's active abilities, each once, in the order they come up on the key. */
    public static List<Trait> of(Player player) {
        List<Trait> abilities = new ArrayList<>();
        ChimeraState state = ChimeraRegistries.getState(player);
        for (BodySlot slot : ORDER) {
            GraftEntry graft = state.get(slot);
            if (graft == null) {
                continue;
            }
            for (Trait trait : GenomeDefinitions.get(graft.genome()).traits(slot)) {
                if (isAbility(trait) && !abilities.contains(trait)) {
                    abilities.add(trait);
                }
            }
        }
        return abilities;
    }

    public static void handle(ServerPlayer player, Trait trait) {
        if (trait == Trait.DRAGON_BREATH) {
            DragonAbilities.handleBreath(player);
            return;
        }
        if (trait == Trait.RAM_CHARGE) {
            GoatCharge.handle(player);
            return;
        }
        Ability ability = ABILITIES.get(trait);
        long now = player.level().getGameTime();
        Map<Trait, Long> readyAt = READY_AT.computeIfAbsent(player.getUUID(), id -> new EnumMap<>(Trait.class));
        if (ability == null || !player.isAlive() || player.isSpectator() || ChimeraGuard.isSuppressed(player)
                || !of(player).contains(trait) || now < readyAt.getOrDefault(trait, 0L)
                || !ability.action.use(player, potency(player, trait))) {
            return;
        }
        readyAt.put(trait, now + ability.cooldownTicks);
        ServerPlayNetworking.send(player, new AbilityCooldownPayload(trait, now + ability.cooldownTicks, ability.cooldownTicks));
    }

    private static float potency(ServerPlayer player, Trait trait) {
        return (float) ChimeraRegistries.getState(player).grafts().entrySet().stream()
                .filter(e -> ChimeraEffects.has(e.getKey(), e.getValue().genome(), trait))
                .mapToDouble(e -> e.getValue().potencyMultiplier()).max().orElse(1.0);
    }
}
