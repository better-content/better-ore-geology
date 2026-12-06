package com.bettercontent.betteroregeology.client;

import com.bettercontent.betteroregeology.visual.ExposureState;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;

/** Six baked host composites; selecting one whole face requires no per-position geometry or quad cache. */
public final class ExposureBakedModel extends BakedModelWrapper<BakedModel> {
    private final BakedModel[] variants;
    public ExposureBakedModel(BakedModel[] variants) {
        super(variants[3]); this.variants=variants.clone();
    }
    public static int cachedQuadCount() { return 0; }
    @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType renderType) {
        int slot=state!=null && state.hasProperty(ExposureState.STYLE)?state.getValue(ExposureState.STYLE):3;
        return variants[slot].getQuads(state,side,random,data,renderType);
    }
    @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return getQuads(state,side,random,ModelData.EMPTY,null);
    }
}
