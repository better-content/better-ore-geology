package com.bettercontent.betteroregeology.compat.exposure;

import com.bettercontent.betteroregeology.visual.ExposureState;
import com.mojang.datafixers.util.Pair;
import dev.lukebemish.dynamicassetgenerator.api.client.generators.TexSource;
import dev.lukebemish.dynamicassetgenerator.api.client.generators.texsources.AnimationFrameCapture;
import dev.lukebemish.dynamicassetgenerator.api.client.generators.texsources.AnimationSplittingSource;
import dev.lukebemish.dynamicassetgenerator.api.client.generators.texsources.TextureReaderSource;
import dev.lukebemish.excavatedvariants.api.ExcavatedVariantsListener;
import dev.lukebemish.excavatedvariants.api.client.Face;
import dev.lukebemish.excavatedvariants.api.client.ResourceProvider;
import dev.lukebemish.excavatedvariants.api.client.TexFaceProvider;
import dev.lukebemish.excavatedvariants.api.client.TextureProducer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;

/** Loaded by EV's client listener discovery only when that optional mod is installed. */
@ExcavatedVariantsListener
public final class ExcavatedExposureProvider implements ResourceProvider {
    private static final List<String> ROLES = List.of("margin", "core");

    @Override
    public int priority() {
        // EV sorts descending and uses Map.put: run after its default provider (-10).
        return -20;
    }

    @Override
    public void provideStoneTextures(List<ResourceLocation> stones, BiConsumer<ResourceLocation,
            List<dev.lukebemish.excavatedvariants.api.client.ModelData>> consumer) {
        var podzol = new ResourceLocation("minecraft", "podzol");
        if (!stones.contains(podzol)) return;
        // EV drops the snowy predicate when collecting host models. Keep only the
        // uncovered host, for every ore, without changing vanilla podzol's blockstate.
        try {
            var model = dev.lukebemish.excavatedvariants.impl.client.ParsedModel.getFromLocation(
                    new ResourceLocation("minecraft", "block/podzol"));
            consumer.accept(podzol, List.of(model.makeStoneModel()));
        } catch (java.io.IOException ex) {
            com.mojang.logging.LogUtils.getLogger().warn("Cannot read podzol model; keeping default EV host", ex);
        }
    }

    @Override
    public void provideOreTextures(List<ResourceLocation> ores,
            BiConsumer<ResourceLocation, List<TexFaceProvider>> consumer) {
        for (ResourceLocation ore : ores) {
            // Malum's animated glow model is not a separable ore face. Compose a
            // static mineral mask on the actual host without invoking our body loader.
            if (ore.getNamespace().equals("malum")) {
                String mask = switch (ore.getPath()) {
                    case "brilliant_stone", "brilliant_deepslate" -> "brilliance";
                    case "blazing_quartz_ore" -> "blazing_quartz";
                    default -> null;
                };
                if (mask != null) {
                    var overlay = new ResourceLocation("better_ore_geology", "block/gem_overlays/" + mask);
                    consumer.accept(ore, List.of(face -> (host, ignored) -> Pair.of(
                            new ExposureOverlaySource(List.of(host.apply(source -> source),
                                    new TextureReaderSource.Builder().setPath(overlay).build())), List.of(overlay))));
                    continue;
                }
            }
            Block block = ForgeRegistries.BLOCKS.getValue(ore);
            String family = block == null ? null : ExposureState.family(block);
            if (family == null) continue;
            List<TexFaceProvider> faces = new ArrayList<>(6);
            for (String role : ROLES) {
                for (int variant = 0; variant < 3; variant++) {
                    ResourceLocation overlay = new ResourceLocation("better_ore_geology",
                            "block/body/overlays/" + family + "/" + role + "_" + variant);
                    faces.add(new ExposureFaces(family, overlay));
                }
            }
            consumer.accept(ore, List.copyOf(faces));
        }
    }

    /** Also marks precisely those generated models that need the exposure loader. */
    public record ExposureFaces(String family, ResourceLocation overlay) implements TexFaceProvider {
        @Override
        public TextureProducer get(Face face) {
            return (newHost, oldHost) -> {
                Map<String, AnimationSplittingSource.TimeAwareSource> frames = new LinkedHashMap<>();
                dev.lukebemish.excavatedvariants.api.client.TextureProducer.SourceWrapper capture = source -> {
                    String name = "host" + frames.size();
                    frames.put(name, new AnimationSplittingSource.TimeAwareSource(source.cached(), 1));
                    return new AnimationFrameCapture.Builder().setCapture(name).build();
                };
                // On SubWild's molten host the lower cube already draws the original stone
                // (with different top/side textures on basalt and sandstone). The upper cube
                // must contribute only animated lava at host pixels and opaque approved ore
                // elsewhere. Flattening a complete opaque rock onto that cube loses the base.
                var stack = newHost instanceof dev.lukebemish.excavatedvariants.api.client.NamedTextureProvider named
                        ? named.getUsedTextures() : List.of();
                var lava = new ResourceLocation("subwild", "block/lava_overlay");
                TexSource host;
                if (stack.size() == 2 && stack.contains(lava)) {
                    host = capture.wrap(new TextureReaderSource.Builder().setPath(lava).build());
                } else host = newHost.apply(capture);
                TexSource composite = new ExposureOverlaySource(List.of(host,
                        new TextureReaderSource.Builder().setPath(overlay).build()));
                return Pair.of(new AnimationSplittingSource.Builder().setSources(frames)
                        .setGenerator(composite).build(), List.of(overlay));
            };
        }
    }
}
