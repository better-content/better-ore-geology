package com.bettercontent.betteroregeology.mixin;

import com.bettercontent.betteroregeology.block.GeologicalOreBlock;
import com.bettercontent.betteroregeology.compat.ExcavatedVariantSupport;
import com.bettercontent.betteroregeology.registry.ModBlocks;
import com.bettercontent.betteroregeology.visual.ExposureState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hyle 3.0.0 can run after a vein (including across decoration seams). Ask the
 * very same StoneType what it would have done to this cell's original substrate. */
@Pseudo
@Mixin(targets = "lilypuree.hyle.world.feature.gen.StoneType", remap = false)
public abstract class HyleMarginMixin {
    @Shadow(remap = false) public abstract BlockState replace(BlockState state);

    @Inject(method = "replace(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/level/block/state/BlockState;",
            at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private void betterOre$replaceHost(BlockState state, CallbackInfoReturnable<BlockState> result) {
        if (!state.hasProperty(ExposureState.STYLE)) return;
        String family;
        Block host;
        if (state.getBlock() instanceof GeologicalOreBlock ore) {
            if (ore.isCore()) return;
            family = ore.family();
            host = ore.substrate();
        } else {
            var variant = ExcavatedVariantSupport.identifyBlock(state.getBlock());
            if (variant == null) return;
            family = variant.family();
            host = variant.substrate();
        }
        BlockState terrain = replace(host.withPropertiesOf(state));
        if (terrain.is(host)) return;
        Block margin;
        if (terrain.is(Blocks.STONE) || terrain.is(Blocks.DEEPSLATE)) {
            margin = ModBlocks.getBlock(family, terrain.is(Blocks.STONE) ? "stone" : "deepslate").get();
        } else {
            var variant = ExcavatedVariantSupport.find(family, terrain.getBlock().asItem());
            if (variant == null || !terrain.is(variant.substrate())) return;
            margin = variant.hostedOre();
        }
        result.setReturnValue(margin.withPropertiesOf(terrain).setValue(ExposureState.STYLE,
                state.getValue(ExposureState.STYLE)));
    }
}
