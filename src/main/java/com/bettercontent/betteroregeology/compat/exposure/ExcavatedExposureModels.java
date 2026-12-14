package com.bettercontent.betteroregeology.compat.exposure;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;

/** EV 3.0.9 host-major model/sprite naming contract. Does not alter host geometry. */
public final class ExcavatedExposureModels {
    private ExcavatedExposureModels() {}

    public static boolean grassy(String host) {
        return host.equals("minecraft_grass_block")
                || (host.startsWith("unearthed_") && host.endsWith("_grassy_regolith"));
    }

    public static JsonElement decorate(JsonElement model, String modelLocation, String family) {
        int separator = modelLocation.lastIndexOf('_');
        if (separator < 0) throw new IllegalArgumentException("Unexpected EV model location: " + modelLocation);
        int counter = Integer.parseInt(modelLocation.substring(separator + 1));
        int first = counter / 3 * 3;
        String stem = modelLocation.substring(0, separator + 1);
        JsonObject result = model.deepCopy().getAsJsonObject();
        JsonObject textures = result.getAsJsonObject("textures");
        if (textures == null || textures.size() == 0) {
            throw new IllegalStateException("EV exposure model has no host textures: " + modelLocation);
        }
        String prefix = "excavated_variants:block/";
        String suffix = "_" + family;
        String name = modelLocation.substring(0, separator);
        if (name.startsWith(prefix) && name.endsWith(suffix)) {
            String host = name.substring(prefix.length(), name.length() - suffix.length());
            if (grassy(host)) {
                // Do not tint the mineral or flatten away the grass skirt. Use separate
                // vanilla-style turf layers and a final, untinted transparent margin.
                boolean vanilla = host.equals("minecraft_grass_block");
                String path = host.substring(host.indexOf('_') + 1);
                result.remove("elements");
                result.addProperty("parent", "better_ore_geology:block/grassy_margin");
                result.addProperty("render_type", "minecraft:cutout");
                textures = new JsonObject();
                textures.addProperty("particle", "#bottom");
                textures.addProperty("bottom", vanilla ? "minecraft:block/dirt" : "unearthed:block/" + path.replace("_grassy_", "_"));
                textures.addProperty("side", vanilla ? "minecraft:block/grass_block_side" : "unearthed:block/side/" + path + "_side");
                textures.addProperty("top", "minecraft:block/grass_block_top");
                textures.addProperty("overlay", "minecraft:block/grass_block_side_overlay");
                textures.addProperty("mineral", "better_ore_geology:block/body/overlays/" + family + "/margin_0");
                result.add("textures", textures);
            }
        }
        // Snapshot before extending: every slot refers to the same host group's sprite ordinal.
        JsonObject originals = textures.deepCopy();
        for (Map.Entry<String, JsonElement> entry : originals.entrySet()) {
            String texture = entry.getValue().getAsString();
            String ordinal = null;
            if (texture.startsWith(modelLocation + "_")) {
                ordinal = texture.substring(modelLocation.length());
                if (!ordinal.matches("_[0-9]+")) {
                    throw new IllegalStateException("Unexpected EV sprite ordinal: " + texture);
                }
            }
            for (int slot = 0; slot < 3; slot++) {
                String sibling = ordinal != null ? stem + (first + slot) + ordinal
                        : texture.startsWith("#") ? "#slot" + slot + "_" + texture.substring(1) : texture;
                if (entry.getKey().equals("mineral") && texture.startsWith("better_ore_geology:block/body/overlays/"))
                    sibling = texture.replace("margin_0", "margin_" + slot);
                textures.addProperty("slot" + slot + "_" + entry.getKey(), sibling);
            }
        }
        if (modelLocation.startsWith("excavated_variants:block/subwild_molten_") && originals.has("mask"))
            result.addProperty("render_type", "minecraft:cutout");
        result.addProperty("loader", "better_ore_geology:exposure");
        result.addProperty("family", family);
        return result;
    }
}
