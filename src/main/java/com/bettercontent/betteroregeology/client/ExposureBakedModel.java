package com.bettercontent.betteroregeology.client;

import com.bettercontent.betteroregeology.visual.ExposureState;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraftforge.client.model.data.ModelProperty;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;

/** Three baked margin composites; selecting one whole face requires no per-position geometry or quad cache. */
public final class ExposureBakedModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Integer> GRASS_SIDES = new ModelProperty<>();
    private final BakedModel[] variants;
    private final BakedModel[] turf;

    public ExposureBakedModel(BakedModel[] variants, BakedModel[] turf) {
        super(variants[0]);
        this.variants = variants.clone();
        this.turf = turf == null ? null : turf.clone();
    }

    @Override public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        ModelData base = super.getModelData(level, pos, state, data);
        if (turf == null) return base;
        int mask = GrassConnections.sides(level, pos, state);
        return mask == 0 ? base : base.derive().with(GRASS_SIDES, mask).build();
    }
    public static int cachedQuadCount() { return 0; }
    @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType renderType) {
        int slot=state!=null && state.hasProperty(ExposureState.STYLE)?state.getValue(ExposureState.STYLE):0;
        if (turf != null && side != null && side.getAxis().isHorizontal()) {
            Integer mask = data.get(GRASS_SIDES);
            if (mask != null && (mask & (1 << side.get2DDataValue())) != 0)
                return turf[slot].getQuads(state, side, random, data, renderType);
        }
        return variants[slot].getQuads(state,side,random,data,renderType);
    }
    @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return getQuads(state,side,random,ModelData.EMPTY,null);
    }
}
