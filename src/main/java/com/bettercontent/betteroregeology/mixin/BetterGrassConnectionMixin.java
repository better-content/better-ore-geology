package com.bettercontent.betteroregeology.mixin;

import com.bettercontent.betteroregeology.client.GrassConnections;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Broaden only the state equality test in BetterGrassify 1.4.4, not its terrain checks. */
@Pseudo
@Mixin(targets = "dev.ultimatchamp.bettergrass.model.BetterGrassifyBakedModel", remap = false)
public abstract class BetterGrassConnectionMixin {
    @Inject(method = "canConnect(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;)Z",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void betterOreGeology$connectTurf(BlockState a, BlockState b, CallbackInfoReturnable<Boolean> result) {
        if (a != b && GrassConnections.connects(a, b)) result.setReturnValue(true);
    }
}
