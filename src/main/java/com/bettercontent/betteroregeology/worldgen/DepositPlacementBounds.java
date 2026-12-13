package com.bettercontent.betteroregeology.worldgen;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;

/** Independent altitude limits for deposit centers and the blocks in their footprints. */
enum DepositPlacementBounds {
    GHOSTPITCH(-120, -72, Integer.MIN_VALUE, -64),
    EMBERCROWN(52, 64, 48, 68);

    private final int centerMin, centerMax, blockMin, blockMax;

    DepositPlacementBounds(int centerMin, int centerMax, int blockMin, int blockMax) {
        this.centerMin = centerMin;
        this.centerMax = centerMax;
        this.blockMin = blockMin;
        this.blockMax = blockMax;
    }

    boolean allowsCenter(WorldGenLevel level, DepositSampleContext context) {
        int y = context.origin().getY();
        return context.depositClass() == DepositClass.HOME && y >= centerMin && y <= centerMax
                && !level.isOutsideBuildHeight(y) && level.getLevel().dimension().equals(Level.OVERWORLD);
    }

    boolean allowsBlockY(int y) {
        return y >= blockMin && y <= blockMax;
    }
}
