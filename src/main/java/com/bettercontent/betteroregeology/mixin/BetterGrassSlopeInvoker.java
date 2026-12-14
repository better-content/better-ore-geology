package com.bettercontent.betteroregeology.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "dev.ultimatchamp.bettergrass.model.BetterGrassifyBakedModel", remap = false)
public interface BetterGrassSlopeInvoker {
    @Invoker("canFullyConnect")
    static boolean betterOreGeology$canFullyConnect(BlockAndTintGetter level, BlockState state, BlockPos pos, Direction side) {
        throw new AssertionError();
    }
}
