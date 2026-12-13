package com.bettercontent.betteroregeology.worldgen;

import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

/** Bounds for deposits whose footprint follows the surface biome. */
enum DepositPlacementBounds {
    GHOSTPITCH(-120, -72, Integer.MIN_VALUE, -64),
    EMBERCROWN(52, 64, 48, 68);

    private static final TagKey<Biome> SHORES = TagKey.create(Registries.BIOME,
            new ResourceLocation("better_ore_geology", "embercrown_shores"));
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

    boolean allowsColumn(WorldGenLevel level, BlockPos pos, Long2BooleanOpenHashMap columns) {
        int x = pos.getX(), z = pos.getZ();
        return columns.computeIfAbsent(ChunkPos.asLong(x, z), (long column) -> allowsSurface(level, x, z));
    }

    private boolean allowsSurface(WorldGenLevel level, int x, int z) {
        int chunkX = x >> 4, chunkZ = z >> 4;
        var chunk = level instanceof WorldGenRegion region
                ? region.getChunk(chunkX, chunkZ, ChunkStatus.CARVERS, false)
                : level.getLevel().getChunkSource().getChunkNow(chunkX, chunkZ);
        if (chunk == null) return false;
        // Prefer the pre-decoration map in protochunks. Only read an existing map and the
        // local biome cell, since fuzzy biome lookup can sample a neighboring chunk.
        var map = chunk.hasPrimedHeightmap(Heightmap.Types.WORLD_SURFACE_WG)
                ? Heightmap.Types.WORLD_SURFACE_WG : Heightmap.Types.WORLD_SURFACE;
        if (!chunk.hasPrimedHeightmap(map)) return false;
        int y = chunk.getHeight(map, x & 15, z & 15);
        var biome = chunk.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z));
        return this == EMBERCROWN ? biome.is(SHORES)
                : !biome.is(SHORES) && !biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_RIVER);
    }
}
