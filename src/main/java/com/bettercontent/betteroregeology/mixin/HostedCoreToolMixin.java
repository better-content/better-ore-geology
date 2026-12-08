package com.bettercontent.betteroregeology.mixin;

import com.bettercontent.betteroregeology.compat.ExcavatedBlockMarker;
import com.bettercontent.betteroregeology.visual.ExposureState;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Digger tools query these two state tags for both speed and drops. Tier checks still use the real ore. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class HostedCoreToolMixin {
    @Inject(method = {"is(Lnet/minecraft/tags/TagKey;)Z", "m_204336_(Lnet/minecraft/tags/TagKey;)Z"},
            at = @At("HEAD"), cancellable = true, require = 1, allow = 1, remap = false)
    private void betterOre$coreTool(TagKey<Block> tag, CallbackInfoReturnable<Boolean> result) {
        if (tag != BlockTags.MINEABLE_WITH_PICKAXE && tag != BlockTags.MINEABLE_WITH_SHOVEL) return;
        var state = (BlockState)(Object)this;
        if (state.getBlock() instanceof ExcavatedBlockMarker && state.hasProperty(ExposureState.STYLE)
                && state.getValue(ExposureState.STYLE) >= 3) {
            result.setReturnValue(tag == BlockTags.MINEABLE_WITH_PICKAXE);
        }
    }
}
