package com.bettercontent.betteroregeology.mixin;

import com.bettercontent.betteroregeology.compat.ExcavatedVariantSupport;
import net.minecraftforge.registries.ForgeRegistries;
import com.bettercontent.betteroregeology.visual.ExposureState;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Do not let EV's neighbor guess undo the actual terrain and Hyle host decisions.
 * SubWild's late cave lining is the exception: it decorates exposed rock, not ore. */
@Pseudo
@Mixin(targets = "dev.lukebemish.excavatedvariants.impl.worldgen.OreReplacer", remap = false)
public abstract class OreReplacementExposureMixin {
    // EV 3.0.9: same chunk write, official name in development / SRG name in the pack.
    @Group(name = "hostedOreWrite", min = 1, max = 1)
    @Redirect(method = "modifyChunk", require = 0, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/chunk/LevelChunkSection;setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState betterOre$writeDev(LevelChunkSection section, int x, int y, int z, BlockState hosted, boolean lock) {
        return betterOre$write(section, x, y, z, hosted, lock);
    }

    @Group(name = "hostedOreWrite", min = 1, max = 1)
    @Redirect(method = "modifyChunk", require = 0, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/chunk/LevelChunkSection;m_62991_(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState betterOre$writePack(LevelChunkSection section, int x, int y, int z, BlockState hosted, boolean lock) {
        return betterOre$write(section, x, y, z, hosted, lock);
    }

    private static BlockState betterOre$write(LevelChunkSection section, int x, int y, int z, BlockState hosted, boolean lock) {
        if (hosted.hasProperty(ExposureState.STYLE)) {
            BlockState ore = section.getBlockState(x, y, z);
            if (ore.hasProperty(ExposureState.STYLE)) {
                var variant = ExcavatedVariantSupport.identifyBlock(hosted.getBlock());
                if (variant == null || !ForgeRegistries.BLOCKS.getKey(variant.substrate()).getNamespace().equals("subwild")) {
                    return ore;
                }
                hosted = hosted.setValue(ExposureState.STYLE, ore.getValue(ExposureState.STYLE));
            }
        }
        return section.setBlockState(x, y, z, hosted, lock);
    }
}
