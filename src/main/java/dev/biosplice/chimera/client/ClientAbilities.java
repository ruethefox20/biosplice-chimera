package dev.biosplice.chimera.client;

import dev.biosplice.chimera.compat.ChimeraGuard;
import dev.biosplice.chimera.graft.ActiveAbilities;
import dev.biosplice.chimera.graft.GoatCharge;
import dev.biosplice.chimera.graft.Trait;
import dev.biosplice.chimera.network.UseAbilityPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Client half of the ability key: sends the request, explains obvious refusals, and keeps the cooldowns the HUD shows.
 * With several active grafts, sneaking and pressing the key picks the next one. The server decides everything else.
 */
public final class ClientAbilities {
    private record Cooldown(long readyAt, int totalTicks) {
    }

    private static final Map<Trait, Cooldown> COOLDOWNS = new EnumMap<>(Trait.class);

    /** Position in {@link ActiveAbilities#of}; may be past its end after a graft was removed. */
    private static int selected;

    private ClientAbilities() {
    }

    public static void onCooldownSync(Trait ability, long readyAtGameTime, int totalTicks) {
        COOLDOWNS.put(ability, new Cooldown(readyAtGameTime, Math.max(1, totalTicks)));
    }

    public static void reset() {
        COOLDOWNS.clear();
        selected = 0;
    }

    /** The ability the key uses now, or {@code null}. */
    public static Trait current(Player player) {
        List<Trait> abilities = ActiveAbilities.of(player);
        return abilities.isEmpty() ? null : abilities.get(selected % abilities.size());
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
                if (mc.player.isShiftKeyDown() && ActiveAbilities.of(mc.player).size() > 1) {
                    selected = (selected + 1) % ActiveAbilities.of(mc.player).size();
                    say(mc.player, Component.translatable("message.biosplice_chimera.ability_selected", current(mc.player).text()));
                } else {
                    use(mc, mc.player);
                }
            }
        }
    }

    private static void use(Minecraft mc, LocalPlayer player) {
        Trait ability = current(player);
        if (ability == null) {
            say(player, Component.translatable("message.biosplice_chimera.no_ability"));
        } else if (ChimeraGuard.isSuppressed(player)) {
            say(player, Component.translatable("message.biosplice_chimera.ability_morphed", ability.text()));
        } else if (ability == Trait.DRAGON_BREATH && !player.getMainHandItem().isEmpty()) {
            say(player, Component.translatable("message.biosplice_chimera.ability_empty_hand", ability.text()));
        } else if (ticksRemaining(mc, ability) > 0) {
            say(player, Component.translatable("message.biosplice_chimera.ability_recharging",
                    ability.text(), seconds(ticksRemaining(mc, ability))));
        } else if (ability == Trait.RAM_CHARGE && !GoatCharge.hasFooting(player)) {
            say(player, Component.translatable("message.biosplice_chimera.ability_needs_ground", ability.text()));
        } else if (ability == Trait.UNDERWATER_DASH && !player.isInWater()) {
            say(player, Component.translatable("message.biosplice_chimera.ability_needs_water", ability.text()));
        } else if (ability == Trait.SNIFF && !ActiveAbilities.canSniffHere(player)) {
            say(player, Component.translatable("message.biosplice_chimera.ability_needs_soil", ability.text()));
        } else if (ability == Trait.BLAST && player.getHealth() <= ActiveAbilities.blastCost()) {
            say(player, Component.translatable("message.biosplice_chimera.ability_needs_health", ability.text(),
                    Math.round(ActiveAbilities.blastCost() / 2.0f)));
        } else {
            ClientPlayNetworking.send(new UseAbilityPayload(ability));
        }
    }

    private static void say(LocalPlayer player, Component message) {
        player.sendOverlayMessage(message.copy().withStyle(ChatFormatting.GRAY));
    }
}
