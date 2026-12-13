package com.bettercontent.betteroregeology.visual;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/** Whole-block appearance only. The caller decides the role from the placement footprint. */
public final class ExposureField {
    public static final List<String> FAMILIES = List.of("coal_measures", "ironstone", "copper_bloom",
            "tin_quartz", "brassroot", "highland_skarn", "ghostpitch", "embercrown", "black_shale");
    private ExposureField() {}

    public static int slot(String family, BlockPos pos, boolean core) {
        return Math.floorMod(Mth.getSeed(pos) ^ family.hashCode(), 3) + (core ? 3 : 0);
    }
}
