package dev.biosplice.chimera.mixin;

import dev.biosplice.chimera.graft.MobTraits;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Better and worse trades (see {@link MobTraits#adjustPrices}), before the prices are sent to the player. */
@Mixin(Villager.class)
public abstract class VillagerPricesMixin {
    @Inject(method = "updateSpecialPrices", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/world/entity/npc/villager/Villager;resetSpecialPrices()V"))
    private void biospliceChimera$prices(Player player, CallbackInfo ci) {
        MobTraits.adjustPrices(player, ((Villager) (Object) this).getOffers());
    }
}
