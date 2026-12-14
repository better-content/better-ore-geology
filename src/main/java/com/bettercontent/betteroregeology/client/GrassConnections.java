package com.bettercontent.betteroregeology.client;

import com.bettercontent.betteroregeology.compat.ExcavatedVariantSupport;
import com.bettercontent.betteroregeology.mixin.BetterGrassSlopeInvoker;
import dev.ultimatchamp.bettergrass.config.BetterGrassifyConfig;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/** The pack's moreBlocks list is turf, unlike BetterGrassify's separate path, farmland and fungi options. */
public final class GrassConnections {
    private static volatile Set<Block> turf = Set.of();

    private GrassConnections() {}

    static void configure(Block[] margins) {
        var config = BetterGrassifyConfig.load();
        Set<Block> blocks = new HashSet<>();
        if (config.grassBlocks) blocks.add(Blocks.GRASS_BLOCK);
        for (String name : config.moreBlocks) {
            var id = ResourceLocation.tryParse(name);
            if (id == null) continue;
            var block = ForgeRegistries.BLOCKS.getValue(id);
            if (block != null && block != Blocks.AIR) blocks.add(block);
        }
        for (Block margin : margins) {
            var variant = ExcavatedVariantSupport.identifyBlock(margin);
            if (variant != null && blocks.contains(variant.substrate())) blocks.add(margin);
        }
        turf = Set.copyOf(blocks);
    }

    public static boolean connects(BlockState a, BlockState b) {
        var blocks = turf;
        return blocks.contains(a.getBlock()) && blocks.contains(b.getBlock());
    }

    // Called only for grassy margins. Use the upstream FANCY slope/occlusion test, but
    // never its full-quad retexturing: that would also paint over the mineral layer.
    static int sides(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        if (!turf.contains(state.getBlock())
                || BetterGrassifyConfig.load().betterGrassMode != BetterGrassifyConfig.BetterGrassMode.FANCY
                || level.getBlockState(pos.above()).is(BlockTags.SNOW)) return 0;
        int mask = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (BetterGrassSlopeInvoker.betterOreGeology$canFullyConnect(level, state, pos, side))
                mask |= 1 << side.get2DDataValue();
        }
        return mask;
    }
}
