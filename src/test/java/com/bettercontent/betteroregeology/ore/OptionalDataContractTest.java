package com.bettercontent.betteroregeology.ore;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Optional providers must disappear cleanly without changing the full-pack processing payload. */
final class OptionalDataContractTest {
    private static final Path DATA = Path.of("src/main/resources/data/better_ore_geology");
    private static final Set<String> SHARED_DOMAINS = Set.of("minecraft", "forge", "c", "better_ore_geology");

    @Test
    void everyOptionalRecipeProviderIsGuardedAndAllProvidersEnableTheSameRecipe() throws IOException {
        Set<String> checkedProviders = new HashSet<>();
        for (Path path : jsonFiles(DATA.resolve("recipes"))) {
            JsonObject recipe = read(path);
            JsonObject payload = recipe.deepCopy();
            payload.remove("conditions");
            Set<String> providers = new TreeSet<>();
            findProviders(payload, providers);
            Set<String> guards = new HashSet<>();
            if (recipe.has("conditions")) {
                for (JsonElement element : recipe.getAsJsonArray("conditions")) {
                    JsonObject condition = element.getAsJsonObject();
                    assertEquals("forge:mod_loaded", condition.get("type").getAsString(), path.toString());
                    guards.add(condition.get("modid").getAsString());
                }
            }
            assertTrue(guards.containsAll(providers), () -> path + " requires " + providers + " but guards " + guards);
            checkedProviders.addAll(providers);
            Set<String> fullPack = new HashSet<>(providers);
            fullPack.addAll(guards);
            assertTrue(enabled(guards, fullPack), path + " must remain enabled with all providers");
            for (String missing : providers) {
                Set<String> installed = new HashSet<>(fullPack);
                installed.remove(missing);
                assertFalse(enabled(guards, installed), path + " must skip before parsing absent " + missing);
            }
        }
        assertTrue(checkedProviders.containsAll(Set.of("tconstruct", "bloodmagic", "create")));
        assertFalse(checkedProviders.contains("chemlib"), "retired provider must not leak into active recipes");
    }

    @Test
    void foreignTagEntriesAreOptionalWhileNativeReferencesRemainRequired() throws IOException {
        Set<String> optionalDomains = new HashSet<>();
        for (Path path : jsonFiles(DATA.resolve("tags"))) {
            for (JsonElement value : read(path).getAsJsonArray("values")) {
                String id = value.isJsonPrimitive() ? value.getAsString() : value.getAsJsonObject().get("id").getAsString();
                String domain = id.replaceFirst("^#", "").split(":", 2)[0];
                if (!SHARED_DOMAINS.contains(domain)) {
                    assertTrue(value.isJsonObject(), path + ": missing optional flag on " + id);
                    assertFalse(value.getAsJsonObject().get("required").getAsBoolean(), path + ": required " + id);
                    optionalDomains.add(domain);
                } else if (path.equals(DATA.resolve("tags/worldgen/biome/embercrown_shores.json"))
                        && id.equals("#forge:is_beach")) {
                    assertFalse(value.getAsJsonObject().get("required").getAsBoolean(),
                            "the supplemental Forge shoreline tag may be absent");
                } else {
                    assertTrue(value.isJsonPrimitive() || !value.getAsJsonObject().has("required")
                            || value.getAsJsonObject().get("required").getAsBoolean(),
                            path + ": native/shared reference unexpectedly weakened");
                }
            }
        }
        assertTrue(optionalDomains.containsAll(Set.of("aether", "fallout_wastelands_")));
        assertFalse(optionalDomains.contains("chemlib"), "retired provider must not leak into tags");
    }

    @Test
    void copperAndUraniumCookingPreserveCountsAndProviderConditions() throws IOException {
        for (String method : List.of("furnace", "blasting")) {
            JsonObject copper = read(DATA.resolve("recipes/thermal/" + method + "/copper_bloom_chunk.json"));
            assertEquals("tconstruct:copper_nugget", copper.getAsJsonObject("result").get("item").getAsString());
            assertEquals(4, copper.getAsJsonObject("result").get("count").getAsInt());
            assertFalse(Files.exists(DATA.resolve("recipes/thermal/" + method + "/concentrate_tin.json")),
                    "no unavailable tin nugget output");
            JsonObject uranium = read(DATA.resolve("recipes/thermal/" + method + "/concentrate_uranium.json"));
            assertEquals("alexscaves:uranium_shard", uranium.getAsJsonObject("result").get("item").getAsString());
            assertEquals(4, uranium.getAsJsonObject("result").get("count").getAsInt());
        }
        JsonObject crossMod = read(DATA.resolve("recipes/compat/createsifter/sifting/black_shale/brass_wet.json"));
        JsonArray conditions = crossMod.getAsJsonArray("conditions");
        Set<String> mods = new HashSet<>();
        conditions.forEach(value -> mods.add(value.getAsJsonObject().get("modid").getAsString()));
        assertTrue(mods.contains("createsifter"), "Existing serializer condition must survive");
        assertFalse(mods.contains("chemlib"), "retired provider must not be guarded or emitted");
        assertTrue(mods.contains("bloodmagic"), "Foreign sulfur provider must be guarded");
    }

    @Test
    void retiredChemistryKeepsPhysicalAssayAmountsAndNativeFinalForms() throws IOException {
        for (Path path : jsonFiles(DATA)) {
            assertFalse(Files.readString(path).contains("chemlib:"), path.toString());
            assertFalse(Files.readString(path).contains("\"modid\": \"chemlib\""), path.toString());
        }
        for (String family : List.of("black_shale", "highland_skarn")) {
            JsonObject definition = read(DATA.resolve("processing_definitions/" + family + ".json"));
            JsonObject tech = definition.getAsJsonObject("routes").getAsJsonObject("tech");
            assertEquals(4, tech.get("input_count").getAsInt(), family);
            assertEquals(4, tech.get("primary_count").getAsInt(), family);
            JsonObject pressure = read(DATA.resolve("recipes/compat/pneumaticcraft/separation/" + family + ".json"));
            assertEquals(4, pressure.getAsJsonArray("inputs").get(0).getAsJsonObject().get("count").getAsInt(), family);
            boolean shale = family.equals("black_shale");
            assertEquals(shale ? 8 : 4, pressure.getAsJsonArray("results").get(0).getAsJsonObject().get("count").getAsInt(), family);
            String coproduct = shale ? "bloodmagic:sulfur" : "better_ore_geology:molybdenum_concentrate";
            assertTrue(pressure.getAsJsonArray("results").asList().stream()
                    .map(JsonElement::getAsJsonObject)
                    .anyMatch(row -> coproduct.equals(row.get("item").getAsString())
                            && row.get("count").getAsInt() == (shale ? 2 : 1)), family);
        }
        JsonObject uranium = read(DATA.resolve("tags/items/radioactive_forms/uranium/final_forms.json"));
        assertEquals("alexscaves:uranium_shard", uranium.getAsJsonArray("values").get(0)
                .getAsJsonObject().get("id").getAsString());
        JsonObject thorium = read(DATA.resolve("tags/items/radioactive_forms/thorium/final_forms.json"));
        assertTrue(thorium.getAsJsonArray("values").isEmpty(),
                "no surviving native thorium final form; keep tag identity without fake output");
    }

    @Test
    void radioactiveFeedsStaySeparateAcrossProcessingAndTags() throws IOException {
        String ns = "better_ore_geology:";
        Map<String, String> families = Map.of("uranium", "ghostpitch", "thorium", "embercrown");
        Map<String, String> forms = Map.of("small_chunks", "small_ore_chunk_", "full_chunks", "ore_chunk_",
                "crushed_feed", "crushed_", "rinsed_feed", "rinsed_");
        for (var fuel : families.entrySet()) {
            String element = fuel.getKey();
            String family = fuel.getValue();
            for (var form : forms.entrySet()) {
                JsonObject tag = read(DATA.resolve("tags/items/radioactive_forms/" + element + "/" + form.getKey() + ".json"));
                assertEquals(List.of(ns + form.getValue() + family),
                        tag.getAsJsonArray("values").asList().stream().map(JsonElement::getAsString).toList());
            }
            JsonObject hosted = read(DATA.resolve("tags/blocks/radioactive_forms/" + element + "/hosted_ore_blocks.json"));
            assertEquals(Set.of(ns + family, ns + "deepslate_" + family),
                    new HashSet<>(hosted.getAsJsonArray("values").asList().stream().map(JsonElement::getAsString).toList()));
            JsonObject definition = read(DATA.resolve("processing_definitions/" + family + ".json"));
            assertEquals(element, definition.getAsJsonObject("primary").get("material").getAsString());
        }

        Map<String, Integer> embercrownProducts = Map.of(
                ns + "thorium_concentrate", 4, ns + "lead_concentrate", 1, ns + "titanium_concentrate", 1,
                ns + "nickel_concentrate", 1, ns + "cobalt_concentrate", 1, ns + "iron_concentrate", 1,
                ns + "osmium_concentrate", 1, "bloodmagic:sulfur", 2);
        assertPressureProducts("ghostpitch", Map.of(ns + "uranium_concentrate", 4));
        assertPressureProducts("embercrown", embercrownProducts);

        for (Path path : jsonFiles(DATA.resolve("processing_definitions"))) {
            JsonObject definition = read(path);
            String family = definition.get("family").getAsString();
            String primary = definition.getAsJsonObject("primary").get("material").getAsString();
            if (families.containsKey(primary)) {
                assertEquals(families.get(primary), family, path.toString());
            }
            for (JsonElement coproduct : definition.getAsJsonObject("routes").getAsJsonObject("tech").getAsJsonArray("coproducts")) {
                assertFalse(families.containsKey(coproduct.getAsJsonObject().get("material").getAsString()), path.toString());
            }
        }

        for (var melt : Map.of("embercrown_chunk", 40, "embercrown_small_chunk", 4, "concentrate_thorium", 40).entrySet()) {
            JsonObject recipe = read(DATA.resolve("recipes/compat/tconstruct/melting/" + melt.getKey() + ".json"));
            JsonObject result = recipe.getAsJsonObject("result");
            assertEquals(ns + "molten_thorium", result.get("fluid").getAsString());
            assertEquals(melt.getValue().intValue(), result.get("amount").getAsInt());
            assertFalse(result.has("tag"));
        }
    }

    private static void assertPressureProducts(String family, Map<String, Integer> products) throws IOException {
        JsonObject pressure = read(DATA.resolve("recipes/compat/pneumaticcraft/separation/" + family + ".json"));
        assertEquals("better_ore_geology:rinsed_" + family,
                pressure.getAsJsonArray("inputs").get(0).getAsJsonObject().get("item").getAsString());
        JsonArray results = pressure.getAsJsonArray("results");
        assertEquals(products.size(), results.size());
        for (JsonElement result : results) {
            JsonObject output = result.getAsJsonObject();
            String item = output.get("item").getAsString();
            assertEquals(products.get(item), output.get("count").getAsInt(), item);
        }
        assertEquals(products.keySet(), results.asList().stream()
                .map(result -> result.getAsJsonObject().get("item").getAsString())
                .collect(java.util.stream.Collectors.toSet()));
    }

    private static boolean enabled(Set<String> guards, Set<String> installed) {
        return installed.containsAll(guards);
    }

    private static void findProviders(JsonElement value, Set<String> result) {
        if (value.isJsonObject()) {
            value.getAsJsonObject().entrySet().forEach(entry -> findProviders(entry.getValue(), result));
        } else if (value.isJsonArray()) {
            value.getAsJsonArray().forEach(child -> findProviders(child, result));
        } else if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            String text = value.getAsString().replaceFirst("^#", "");
            if (text.matches("[a-z0-9_]+:[a-z0-9_./-]+")) {
                String domain = text.split(":", 2)[0];
                if (!SHARED_DOMAINS.contains(domain)) result.add(domain);
            }
        }
    }

    private static List<Path> jsonFiles(Path root) throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(path -> path.toString().endsWith(".json")).sorted().toList();
        }
    }

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
}
