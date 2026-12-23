package dev.biosplice.chimera.mixin;

import dev.biosplice.chimera.graft.MobTraits;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** Lightning goes for a player with a Copper Golem Head, unless a lightning rod is near. It doesn't strike more often. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelLightningMixin {
    @Shadow
    private Optional<BlockPos> findLightningRod(BlockPos pos) {
        throw new AssertionError();
    }

    @Inject(method = "findLightningTargetAround", at = @At("RETURN"), cancellable = true)
    private void biospliceChimera$seekPlayer(BlockPos pos, CallbackInfoReturnable<BlockPos> cir) {
        BlockPos target = MobTraits.lightningTarget((ServerLevel) (Object) this, pos);
        if (target != null && this.findLightningRod(pos).isEmpty()) {
            cir.setReturnValue(target);
        }
    }
}
