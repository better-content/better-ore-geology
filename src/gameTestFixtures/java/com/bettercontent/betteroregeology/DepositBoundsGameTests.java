package com.bettercontent.betteroregeology;

import com.bettercontent.betteroregeology.registry.ModBlocks;
import com.bettercontent.betteroregeology.worldgen.DepositClass;
import com.bettercontent.betteroregeology.worldgen.DepositMorphology;
import com.bettercontent.betteroregeology.worldgen.DepositSampleContext;
import com.bettercontent.betteroregeology.worldgen.HostedBodyPlacement;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("better_ore_geology")
@PrefixGameTestTemplate(false)
public final class DepositBoundsGameTests {
    private static final DepositMorphology PIPE = DepositMorphology.BRECCIA_PIPE_WITH_RADIAL_DIKES;

    @GameTest(templateNamespace = "better_ore_geology", template = "sample", timeoutTicks = 40)
    public static void ghostpitchClipsAtInclusiveCeilingAndUsesInlandSurface(GameTestHelper helper) {
        var region = region(helper.getLevel(), Biomes.OCEAN, x -> switch (x) {
            case -1 -> Biomes.BEACH;
            case 1 -> Biomes.RIVER;
            default -> Biomes.PLAINS;
        });
        var origin = new BlockPos(15, -72, 8);
        var context = context(region, origin, 1200);
        var deepslate = Blocks.DEEPSLATE.defaultBlockState();
        var ore = ModBlocks.getBlock("ghostpitch", "deepslate").get();
        var offsets = PIPE.sample(context);
        var cells = offsets.stream().map(origin::offset).toList();
        helper.assertTrue(cells.stream().anyMatch(pos -> pos.getY() == -64 && pos.getX() < 16)
                        && cells.stream().anyMatch(pos -> pos.getY() > -64 && pos.getX() < 16)
                        && cells.stream().anyMatch(pos -> pos.getY() <= -64 && pos.getX() >= 16),
                "Ghostpitch fixture must cross both the ceiling and the coast");
        seed(region, cells, deepslate);
        for (var rejected : List.of(origin.above(), origin.below(49), origin.offset(16, 0, 0),
                origin.offset(-16, 0, 0), origin.offset(64, 0, 0))) {
            helper.assertTrue(place(region, context(region, rejected, 1200), "ghostpitch").candidates() == 0,
                    "Ghostpitch must reject invalid centers " + rejected);
        }
        var ocean = region(helper.getLevel(), Biomes.PLAINS, x -> Biomes.OCEAN);
        helper.assertTrue(place(ocean, context, "ghostpitch").candidates() == 0, "Ocean surface must reject Ghostpitch");
        var echo = new DepositSampleContext(context.worldSeed(), origin, 0, 1200, DepositClass.ECHO);
        helper.assertTrue(place(region, echo, "ghostpitch").candidates() == 0, "Ghostpitch must reject echo bodies");

        var result = place(region, context, "ghostpitch");
        long expected = cells.stream().filter(pos -> pos.getY() <= -64 && pos.getX() < 16).count();
        helper.assertTrue(result.changed() == expected, "Ghostpitch must return exactly the number of actual writes");
        for (var pos : cells) {
            helper.assertTrue(region.getBlockState(pos).is(pos.getY() <= -64 && pos.getX() < 16 ? ore : Blocks.DEEPSLATE),
                    "unexpected Ghostpitch boundary result at " + pos);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = "better_ore_geology", template = "sample", timeoutTicks = 40)
    public static void embercrownUsesShoreSedimentsAndClipsItsBody(GameTestHelper helper) {
        var level = helper.getLevel();
        var region = region(level, Biomes.PLAINS, x -> x == 0 ? Biomes.STONY_SHORE : Biomes.PLAINS);
        var ore = ModBlocks.getBlock("embercrown", "stone").get();
        var gravel = Blocks.GRAVEL.defaultBlockState();
        // Use a tall test body to cross both boundaries around the shallow strand's center band.
        for (int centerY : new int[]{52, 64}) {
            var origin = new BlockPos(15, centerY, 8);
            var context = context(region, origin, 600);
            var cells = PIPE.sample(context).stream().map(origin::offset).toList();
            helper.assertTrue(cells.stream().anyMatch(pos -> pos.getX() >= 16)
                            && cells.stream().anyMatch(pos -> pos.getX() < 16 && (pos.getY() < 48 || pos.getY() > 68))
                            && cells.stream().anyMatch(pos -> pos.getX() < 16 && pos.getY() == (centerY == 52 ? 48 : 68)),
                    "Embercrown fixture must cross both shore and altitude boundaries");
            seed(region, cells, gravel);
            var result = place(region, context, "embercrown");
            long expected = cells.stream().filter(DepositBoundsGameTests::embercrownCell).count();
            helper.assertTrue(result.changed() == expected, "Embercrown must clip the actual body to shore and altitude");
            for (var pos : cells) {
                helper.assertTrue(region.getBlockState(pos).is(embercrownCell(pos) ? ore : Blocks.GRAVEL),
                        "unexpected Embercrown boundary result at " + pos);
            }
        }

        var configured = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .get(new ResourceLocation("better_ore_geology", "embercrown"));
        helper.assertTrue(configured != null, "Embercrown configured feature must be loaded");
        var origin = new BlockPos(8, 58, 8);
        var sample = BlockPos.betweenClosedStream(origin.offset(-7, -2, -7), origin.offset(7, 2, 7))
                .map(BlockPos::immutable).toList();
        seed(region, sample, Blocks.SAND.defaultBlockState());
        var generator = level.getChunkSource().getGenerator();
        helper.assertTrue(configured.place(region, generator, RandomSource.create(823), origin),
                "Embercrown configured feature must place on sand at a stony-shore center");
        helper.assertTrue(region.getBlockState(origin).is(ore), "Sand must yield the canonical Embercrown ore");
        for (var rejected : List.of(new BlockPos(8, 51, 8), new BlockPos(8, 65, 8), new BlockPos(24, 58, 8))) {
            helper.assertTrue(!configured.place(region, generator, RandomSource.create(823), rejected),
                    "Embercrown configured feature must reject invalid center " + rejected);
        }
        var echo = new DepositSampleContext(region.getSeed(), origin, 0, 16, DepositClass.ECHO);
        helper.assertTrue(place(region, echo, "embercrown").candidates() == 0, "Embercrown must reject echo bodies");
        var nether = level.getServer().getLevel(Level.NETHER);
        helper.assertTrue(nether != null && place(nether, context(region, origin, 16), "embercrown").candidates() == 0,
                "Embercrown must reject the Nether");
        helper.succeed();
    }

    private static boolean embercrownCell(BlockPos pos) {
        return pos.getX() < 16 && pos.getY() >= 48 && pos.getY() <= 68;
    }

    private static DepositSampleContext context(WorldGenRegion region, BlockPos origin, int budget) {
        return new DepositSampleContext(region.getSeed(), origin, 0, budget, DepositClass.HOME);
    }

    private static HostedBodyPlacement.Result place(net.minecraft.world.level.WorldGenLevel level,
                                                     DepositSampleContext context, String family) {
        return HostedBodyPlacement.place(level, context, PIPE, family,
                (pos, rock) -> rock.is(Blocks.DEEPSLATE) || rock.is(Blocks.GRAVEL));
    }

    private static void seed(WorldGenRegion region, List<BlockPos> cells, BlockState host) {
        for (var pos : cells) region.getChunk(pos).setBlockState(pos, host, false);
    }

    private static WorldGenRegion region(ServerLevel level, ResourceKey<Biome> underground,
                                         IntFunction<ResourceKey<Biome>> surface) {
        var height = LevelHeightAccessor.create(-128, 640);
        var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        var undergroundBiome = biomes.getHolderOrThrow(underground);
        var climate = level.getChunkSource().randomState().sampler();
        List<ChunkAccess> chunks = new ArrayList<>();
        for (int z = -1; z <= 1; z++) {
            for (int x = -1; x <= 1; x++) {
                var chunk = new ProtoChunk(new ChunkPos(x, z), UpgradeData.EMPTY, height, biomes, null);
                chunk.setStatus(ChunkStatus.CARVERS);
                var surfaceBiome = biomes.getHolderOrThrow(surface.apply(x));
                chunk.fillBiomesFromNoise((quartX, quartY, quartZ, sampler) ->
                        quartY >= 20 ? surfaceBiome : undergroundBiome, climate);
                for (int dx = 0; dx < 16; dx++) {
                    for (int dz = 0; dz < 16; dz++) {
                        chunk.setBlockState(chunk.getPos().getBlockAt(dx, 80, dz), Blocks.STONE.defaultBlockState(), false);
                    }
                }
                chunks.add(chunk);
            }
        }
        // Native decoration writes operate on disposable protochunks with the pack's build height.
        return new WorldGenRegion(level, chunks, ChunkStatus.FEATURES, 1) {
            @Override public int getMinBuildHeight() { return height.getMinBuildHeight(); }
            @Override public int getHeight() { return height.getHeight(); }

            @Override public ChunkAccess getChunk(int x, int z, ChunkStatus status, boolean required) {
                if (!hasChunk(x, z)) throw new AssertionError("Remote chunk lookup at " + x + ", " + z);
                return super.getChunk(x, z, status, required);
            }
        };
    }
}
