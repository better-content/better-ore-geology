package com.bettercontent.betteroregeology.client;

import com.bettercontent.betteroregeology.visual.ExposureField;
import com.bettercontent.betteroregeology.visual.ExposureState;
import com.google.gson.*;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.*;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.model.ElementsModel;
import net.minecraftforge.client.model.geometry.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Same geometry contract for canonical hosts and EV's generated host composites. */
@Mod.EventBusSubscriber(modid = "better_ore_geology", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ExposureGeometryLoader implements IGeometryLoader<ExposureGeometryLoader.Geometry>, ResourceManagerReloadListener {
    public static final ExposureGeometryLoader INSTANCE = new ExposureGeometryLoader();
    private final Map<BakeKey, BakedModel> baked = new HashMap<>();
    private record BakeKey(String geometry, TextureAtlasSprite atlasEpoch, List<BlockElement> elements) {}


    @SubscribeEvent public static void loaders(ModelEvent.RegisterGeometryLoaders event) { event.register("exposure", INSTANCE); }
    @SubscribeEvent public static void reloaders(RegisterClientReloadListenersEvent event) { event.registerReloadListener(INSTANCE); }
    @Override public synchronized void onResourceManagerReload(ResourceManager manager) {
        baked.clear();

    }
    @Override public Geometry read(JsonObject json, JsonDeserializationContext parser) {
        String family = json.get("family").getAsString();
        if (!ExposureField.FAMILIES.contains(family)) throw new JsonParseException("Unknown exposure family " + family);
        // EV emits parent-only models (for example minecraft:block/cube_all). Resolve
        // them through the same bakery as vanilla rather than inventing host geometry.
        JsonObject vanilla = json.deepCopy();
        vanilla.remove("loader");
        BlockModel base = parser.deserialize(vanilla, BlockModel.class);
        JsonObject slots = new JsonObject();
        for (var entry : json.getAsJsonObject("textures").entrySet())
            if (entry.getKey().startsWith("slot")) slots.add(entry.getKey(), entry.getValue());
        return new Geometry(family, base, slots.toString());
    }

    public record Geometry(String family, BlockModel base, String textureKey) implements IUnbakedGeometry<Geometry> {
        @Override public void resolveParents(Function<ResourceLocation, UnbakedModel> models, IGeometryBakingContext context) {
            base.resolveParents(models);
        }
        @Override public BakedModel bake(IGeometryBakingContext context, ModelBaker baker,
                Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides, ResourceLocation location) {
            List<BlockElement> elements = base.getElements();
            if (elements.isEmpty()) throw new JsonParseException("Exposure requires host geometry");
            // SubWild molten stone is two coincident full cubes (rock and translucent lava
            // mask). Keep the host's original draw order and map each layer's own textures;
            // do not discard the mask, substitute stone, or treat it as a second ore role.
            for (BlockElement layer : elements) {
                if (!layer.from.equals(new org.joml.Vector3f(0, 0, 0)) || !layer.to.equals(new org.joml.Vector3f(16, 16, 16))
                        || layer.rotation != null || layer.faces.size() != 6)
                    throw new JsonParseException("Exposure requires six full-cube faces per host layer");
            }
            BlockElement host = elements.get(0);
            Set<String> slotNames = new LinkedHashSet<>();
            JsonParser.parseString(textureKey).getAsJsonObject().keySet().stream()
                    .filter(name -> name.startsWith("slot0_")).forEach(name -> slotNames.add(name.substring(6)));
            String textureName = slotName(base, host.faces.values().iterator().next().texture, slotNames);
            // Reload listeners may apply after ModelManager. A new atlas sprite is an identity
            // boundary: never return quads retaining sprites from the previous resource atlas.
            var epoch = sprites.apply(context.getMaterial("#slot0_" + textureName));
            BakeKey key = new BakeKey(family + textureKey + state.getRotation() + state.isUvLocked() + context.getRootTransform()
                    + context.getRenderTypeHint() + context.useAmbientOcclusion() + context.getTransforms().hashCode(), epoch, elements);
            synchronized (INSTANCE) {
                BakedModel existing = INSTANCE.baked.get(key);
                if (existing != null) return existing;
                BakedModel[] variants = new BakedModel[6];
                for (int slot = 0; slot < 6; slot++) {
                    List<BlockElement> copies = new ArrayList<>();
                    for (BlockElement element : elements) {
                        Map<Direction, BlockElementFace> faces = new EnumMap<>(Direction.class);
                        for (var entry : element.faces.entrySet()) {
                            var face = entry.getValue();
                            String name = slotName(base, face.texture, slotNames);
                            faces.put(entry.getKey(), new BlockElementFace(face.cullForDirection, face.tintIndex,
                                    "#slot" + slot + "_" + name, face.uv, face.getFaceData()));
                        }
                        copies.add(new BlockElement(element.from, element.to, faces, element.rotation, element.shade, element.getFaceData()));
                    }
                    variants[slot] = new ElementsModel(copies).bake(context, baker, sprites, state, overrides, location);
                }
                BakedModel result = new ExposureBakedModel(variants);
                INSTANCE.baked.put(key, result);
                return result;
            }
        }

        private static String slotName(BlockModel base, String texture, Set<String> slots) {
            String name = texture.startsWith("#") ? texture.substring(1) : texture;
            if (slots.contains(name)) return name;
            // cube_bottom_top inherits cube's #north/#down faces via #side/#bottom
            // aliases. Resolve those aliases BEFORE prefixing the exposure slot.
            Material resolved = base.getMaterial(texture);
            for (String candidate : slots)
                if (base.getMaterial("#" + candidate).equals(resolved)) return candidate;
            throw new JsonParseException("No exposure slot binding for inherited face " + texture);
        }
    }
}
