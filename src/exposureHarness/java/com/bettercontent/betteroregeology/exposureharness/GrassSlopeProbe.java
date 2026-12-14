package com.bettercontent.betteroregeology.exposureharness;

import com.bettercontent.betteroregeology.mixin.BetterGrassSlopeInvoker;
import com.bettercontent.betteroregeology.visual.ExposureState;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Optional full-client title-screen probe. Uses real BetterGrassify and baked models, with a tiny synthetic slope. */
@Mod.EventBusSubscriber(modid = "better_ore_exposure_probe", value = Dist.CLIENT)
public final class GrassSlopeProbe {
    private static boolean done;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) throws Exception {
        String report = System.getProperty("geology.grassReport");
        var mc = Minecraft.getInstance();
        if (done || report == null || event.phase != TickEvent.Phase.END || mc.getOverlay() != null
                || !(mc.screen instanceof TitleScreen)) return;
        done = true;
        try {
            Map<BlockPos, BlockState> blocks = new HashMap<>();
            BlockAndTintGetter level = (BlockAndTintGetter) Proxy.newProxyInstance(GrassSlopeProbe.class.getClassLoader(),
                    new Class<?>[]{BlockAndTintGetter.class}, (proxy, method, args) -> {
                        if (method.getReturnType() == BlockState.class)
                            return blocks.getOrDefault(args[0], Blocks.AIR.defaultBlockState());
                        throw new AssertionError(method);
                    });
            var pos = BlockPos.ZERO;
            var grass = Blocks.GRASS_BLOCK.defaultBlockState();
            var regolith = ForgeRegistries.BLOCKS.getValue(ResourceLocation.parse("unearthed:slate_grassy_regolith")).defaultBlockState();
            var otherOre = ForgeRegistries.BLOCKS.getValue(ResourceLocation.parse("excavated_variants:minecraft_grass_block_ironstone")).defaultBlockState();
            int count = 0;
            // Atlas contact sheet, not an in-world screenshot. Use a fixed grass tint for comparison.
            var preview = new java.awt.image.BufferedImage(9 * 16, 2 * 16, java.awt.image.BufferedImage.TYPE_INT_RGB);
            int column = 0;
            for (var id : ForgeRegistries.BLOCKS.getKeys()) {
                if (!id.getNamespace().equals("excavated_variants")) continue;
                String name = id.getPath();
                if (!name.startsWith("minecraft_grass_block_") && !name.contains("_grassy_regolith_")) continue;
                for (int slot = 0; slot < 3; slot++) {
                    var state = ForgeRegistries.BLOCKS.getValue(id).defaultBlockState().setValue(ExposureState.STYLE, slot);
                    var model = mc.getBlockRenderer().getBlockModel(state);
                    blocks.clear();
                    blocks.put(pos, state);
                    blocks.put(pos.east().below(), grass);
                    blocks.put(pos.west().below(), regolith);
                    blocks.put(pos.north().below(), otherOre);
                    blocks.put(pos.south().below(), Blocks.SNOW_BLOCK.defaultBlockState());
                    var data = model.getModelData(level, pos, state, ModelData.EMPTY);
                    var top = model.getQuads(state, Direction.UP, RandomSource.create(0), data, null);
                    for (var side : Direction.Plane.HORIZONTAL) {
                        var face = model.getQuads(state, side, RandomSource.create(0), data, null);
                        boolean connected = side != Direction.SOUTH;
                        if (face.size() != (connected ? 2 : 3) || face.get(0).isTinted() != connected
                                || (face.get(0).getSprite() == top.get(0).getSprite()) != connected
                                || face.get(face.size()-1).isTinted() || face.get(face.size()-1).getSprite() != top.get(1).getSprite())
                            throw new AssertionError(state + " " + side + " " + face);
                    }
                    if (slot == 0 && name.startsWith("unearthed_slate_grassy_regolith_")) {
                        for (var side : new Direction[]{Direction.SOUTH, Direction.EAST}) {
                            var face = model.getQuads(state, side, RandomSource.create(0), data, null);
                            for (var quad : face) for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                                int pixel = quad.getSprite().getPixelRGBA(0, x, y);
                                if ((pixel >>> 24) < 128) continue;
                                int rgb = Integer.reverseBytes(pixel) >>> 8;
                                if (quad.isTinted()) rgb = net.minecraft.util.FastColor.ARGB32.multiply(rgb, 0x91bd59);
                                preview.setRGB(column * 16 + x, (side == Direction.SOUTH ? 0 : 16) + y, rgb);
                            }
                        }
                        column++;
                    }
                    blocks.put(pos.east(), Blocks.STONE.defaultBlockState());
                    blocks.remove(pos.west().below());
                    var cliff = model.getModelData(level, pos, state, ModelData.EMPTY);
                    for (var side : new Direction[]{Direction.EAST, Direction.WEST})
                        if (model.getQuads(state, side, RandomSource.create(0), cliff, null).size() != 3)
                            throw new AssertionError("Covered or cliff side connected: " + state);
                    blocks.clear();
                    blocks.put(pos, grass);
                    blocks.put(pos.east().below(), state);
                    if (!BetterGrassSlopeInvoker.betterOreGeology$canFullyConnect(level, grass, pos, Direction.EAST))
                        throw new AssertionError("Reverse connection failed: " + state);
                    count++;
                }
            }
            if (count != 18 * 9 * 3) throw new AssertionError("Wrong grassy state count: " + count);
            if (column != 9) throw new AssertionError("Missing slate margins: " + column);
            javax.imageio.ImageIO.write(preview, "png", Path.of(report + ".png").toFile());
            Files.writeString(Path.of(report), "PASS: " + count + " grassy margin states, mixed slopes, reverse connection, snow, occlusion, cliffs, tint and mineral layers\n");
        } catch (Throwable failure) {
            Files.writeString(Path.of(report), "FAIL: " + failure + "\n");
            throw failure;
        } finally {
            mc.stop();
        }
    }
}
