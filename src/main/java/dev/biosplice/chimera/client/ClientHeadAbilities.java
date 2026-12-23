package dev.biosplice.chimera.client;

import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.graft.DragonAbilities;
import dev.biosplice.chimera.graft.GoatCharge;
import dev.biosplice.chimera.graft.Trait;
import dev.biosplice.chimera.network.HeadAbilityPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Client half of the abilities on the Head ability key (Dragon Breath, Goat Charge): sends the request, explains
 * obvious refusals, and keeps the cooldowns the HUD shows. The server decides everything else.
 */
public final class ClientHeadAbilities {
    private record Cooldown(long readyAt, int totalTicks) {
    }

    private static final Map<Trait, Cooldown> COOLDOWNS = new EnumMap<>(Trait.class);

    private ClientHeadAbilities() {
    }

    public static void onCooldownSync(Trait ability, long readyAtGameTime, int totalTicks) {
        COOLDOWNS.put(ability, new Cooldown(readyAtGameTime, Math.max(1, totalTicks)));
    }

    public static void reset() {
        COOLDOWNS.clear();
    }

    /** The active ability of the player's Head graft, or {@code null}. */
    public static Trait current(Player player) {
        if (DragonAbilities.dragonHead(player) != null) {
            return Trait.DRAGON_BREATH;
        }
        return GoatCharge.ramHead(player) != null ? Trait.RAM_CHARGE : null;
    }

    /** Remaining cooldown in ticks (0 = ready). */
    public static long ticksRemaining(Minecraft mc, Trait ability) {
        Cooldown cooldown = COOLDOWNS.get(ability);
        return cooldown == null || mc.level == null ? 0L : Math.max(0L, cooldown.readyAt() - mc.level.getGameTime());
    }

    public static float rechargeFraction(Minecraft mc, Trait ability) {
        Cooldown cooldown = COOLDOWNS.get(ability);
        return cooldown == null ? 1.0f : 1.0f - Math.min(1.0f, ticksRemaining(mc, ability) / (float) cooldown.totalTicks());
    }

    static String seconds(long ticks) {
        return String.format(Locale.ROOT, "%.1f", ticks / 20.0);
    }

    public static void tick(Minecraft mc, KeyMapping key) {
        while (key.consumeClick()) {
            if (mc.player != null) {
                use(mc, mc.player);
            }
        }
    }

    private static void use(Minecraft mc, LocalPlayer player) {
        Trait ability = current(player);
        if (ability == null) {
            say(player, Component.translatable("message.biosplice_chimera.no_head_ability"));
        } else if (ChimeraGuard.isSuppressed(player)) {
            say(player, Component.translatable("message.biosplice_chimera.ability_morphed", ability.text()));
        } else if (ability == Trait.DRAGON_BREATH && !player.getMainHandItem().isEmpty()) {
            say(player, Component.translatable("message.biosplice_chimera.ability_empty_hand", ability.text()));
        } else if (ticksRemaining(mc, ability) > 0) {
            say(player, Component.translatable("message.biosplice_chimera.ability_recharging",
                    ability.text(), seconds(ticksRemaining(mc, ability))));
        } else if (ability == Trait.RAM_CHARGE && !GoatCharge.hasFooting(player)) {
            say(player, Component.translatable("message.biosplice_chimera.ability_needs_ground", ability.text()));
        } else {
            ClientPlayNetworking.send(new HeadAbilityPayload());
        }
    }

    private static void say(LocalPlayer player, Component message) {
        player.sendOverlayMessage(message.copy().withStyle(ChatFormatting.GRAY));
    }
}
