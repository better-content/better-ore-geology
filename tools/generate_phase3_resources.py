"""Generate the Phase 3 ownership resources from the canonical ore definitions.

This intentionally emits ordinary datapack recipes, so optional Create and Tinkers'
Construct integration remains data-driven and disappears cleanly when either mod is absent.
"""
from __future__ import annotations

import argparse
import colorsys
from copy import deepcopy
import json
import shutil
import struct
import zlib
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "src/main/resources"
NS = "better_ore_geology"
ORE_DIR = RES / "data/better_ore_geology/better_ore_geology"
ASSETS = RES / "assets/better_ore_geology"
DATA = RES / "data/better_ore_geology"
FAMILIES = [
    "coal_measures", "ironstone", "copper_bloom", "tin_quartz", "brassroot",
    "highland_skarn", "ghostpitch", "embercrown", "black_shale",
]

MATERIALS = {
    "coal": ("bulk", "minecraft:coal", None, None),
    "iron": ("metal", "minecraft:iron_ingot", "minecraft:iron_nugget", "forge:molten_iron"),
    "nickel": ("metal", None, None, "forge:molten_nickel"),
    "copper": ("metal", "minecraft:copper_ingot", "tconstruct:copper_nugget", "forge:molten_copper"),
    "sulfur": ("bulk", "bloodmagic:sulfur", None, None),
    "gold": ("metal", "minecraft:gold_ingot", "minecraft:gold_nugget", "forge:molten_gold"),
    "tin": ("metal", None, None, "forge:molten_tin"),
    "quartz": ("bulk", "minecraft:quartz", None, None),
    "zinc": ("metal", "create:zinc_ingot", "create:zinc_nugget", "forge:molten_zinc"),
    "lead": ("metal", "fallout_wastelands_:lead_ingot", "fallout_wastelands_:lead_nugget", "forge:molten_lead"),
    "cadmium": ("metal", None, None, "forge:molten_cadmium"),
    "silver": ("metal", "occultism:silver_ingot", "occultism:silver_nugget", "forge:molten_silver"),
    "aluminum": ("metal", "fallout_wastelands_:aluminum_ingot", None, "forge:molten_aluminum"),
    "titanium": ("metal", None, None, "forge:molten_titanium"),
    "cobalt": ("metal", "tconstruct:cobalt_ingot", "tconstruct:cobalt_nugget", "forge:molten_cobalt"),
    "osmium": ("metal", None, None, "forge:molten_osmium"),
    "diamond": ("gem", "minecraft:diamond", "better_ore_geology:diamond_chip", None),
    "emerald": ("gem", "minecraft:emerald", "better_ore_geology:emerald_chip", None),
    "amethyst": ("gem", "minecraft:amethyst_shard", "better_ore_geology:amethyst_chip", None),
    "uranium": ("metal", None, "alexscaves:uranium_shard", "forge:molten_uranium"),
    "thorium": ("metal", None, None, "better_ore_geology:molten_thorium"),
    "tungsten": ("metal", None, None, None),
    "molybdenum": ("metal", None, None, "better_ore_geology:molten_molybdenum"),
    "redstone": ("bulk", "minecraft:redstone", None, None),
    "lapis": ("bulk", "minecraft:lapis_lazuli", None, None),
    "soul_sand": ("bulk", "minecraft:soul_sand", None, None),
    "vanadium": ("element", None, None, None),
}

GRADE = {"major": 1.0, "minor": .5, "trace": .2, "precious": .05}

# One salient technical assay per family. This is the union of the old medium/
# acid variants, keeping the best established grade for each material. Diamond
# is intentionally absent: the Hexerei Tin Quartz route is its deliberate source.
TECHNICAL_ASSAYS = {
    "coal_measures": ("coal", [("iron", "trace")]),
    "ironstone": ("iron", [("nickel", "minor")]),
    "copper_bloom": ("copper", [("sulfur", "major"), ("iron", "minor"), ("gold", "precious")]),
    "tin_quartz": ("tin", [("quartz", "major"), ("aluminum", "minor"), ("amethyst", "major"), ("lapis", "major"), ("emerald", "minor")]),
    "brassroot": ("zinc", [("lead", "minor"), ("cadmium", "trace"), ("silver", "precious")]),
    "highland_skarn": ("tungsten", [("molybdenum", "minor")]),
    "ghostpitch": ("uranium", []),
    "embercrown": ("thorium", [
        ("lead", "minor"), ("titanium", "major"), ("nickel", "minor"), ("cobalt", "trace"),
        ("iron", "minor"), ("osmium", "minor"), ("sulfur", "major"),
    ]),
    "black_shale": ("redstone", [("copper", "major"), ("iron", "minor"), ("soul_sand", "major"), ("sulfur", "minor"), ("vanadium", "trace"), ("gold", "precious")]),
}

ARS_ESSENCES = {
    "coal_measures": "ars_nouveau:fire_essence",
    "ironstone": "ars_nouveau:earth_essence",
    "copper_bloom": "ars_nouveau:manipulation_essence",
    "tin_quartz": "ars_nouveau:manipulation_essence",
    "brassroot": "ars_nouveau:air_essence",
    "highland_skarn": "ars_nouveau:earth_essence",
    "ghostpitch": "ars_nouveau:fire_essence",
    "embercrown": "ars_nouveau:fire_essence",
    "black_shale": "ars_nouveau:abjuration_essence",
}

HEAT = {"copper": 500, "tin": 700, "zinc": 700}
CONCENTRATE_MATERIALS = tuple(material for material, values in MATERIALS.items() if values[0] == "metal")
OWNED_MOLTEN_MATERIALS = ("titanium", "thorium", "molybdenum")
RADIOACTIVE_FAMILIES = {"ghostpitch": "uranium", "embercrown": "thorium"}
# These chemical coproducts have no matching non-ChemLib item provider.
RETIRED_COPRODUCTS = {"vanadium"}


def canonical_output(material: str, units: int = 1, chance: float | None = None) -> dict:
    """Return a common processing unit without forcing nonmetals through a furnace."""
    kind, output, fraction, _ = MATERIALS[material]
    if kind == "metal":
        result = {"item": f"{NS}:{material}_concentrate", "count": units}
    elif kind in ("bulk", "gem"):
        result = {"item": fraction if fraction is not None else output, "count": units * 2}
    else:
        if output is None:
            raise ValueError(f"No item provider for {material}")
        result = {"item": output, "count": units}
    if chance is not None:
        result["chance"] = chance
    return result


def sifting_recipe(feed: str, mesh: str, results: list[dict], waterlogged: bool) -> dict:
    recipe = {
        "type": "createsifter:sifting",
        "conditions": [{"type": "forge:mod_loaded", "modid": "createsifter"}],
        "ingredients": [{"item": feed}, {"item": f"createsifter:{mesh}_mesh"}],
        "processingTime": 500,
        "results": results,
    }
    if waterlogged:
        recipe["waterlogged"] = True
    return recipe


# These are shared resource domains, not optional provider mod IDs.
CORE_DOMAINS = {"minecraft", "forge", "c", NS}


def recipe_domains(value: object) -> set[str]:
    """Find serializer, ingredient and result providers, excluding condition expressions."""
    domains = set()
    if isinstance(value, dict):
        for key, child in value.items():
            if key == "conditions":
                continue
            if key in {"type", "item", "fluid", "tag"} and isinstance(child, str) and ":" in child:
                domain = child.removeprefix("#").split(":", 1)[0]
                if domain not in CORE_DOMAINS:
                    domains.add(domain)
            domains.update(recipe_domains(child))
    elif isinstance(value, list):
        for child in value:
            domains.update(recipe_domains(child))
    return domains


def guard_optional_recipe(value: dict) -> dict:
    guarded = deepcopy(value)
    conditions = guarded.get("conditions", [])
    existing = {condition.get("modid") for condition in conditions
                if condition.get("type") == "forge:mod_loaded"}
    missing = sorted(recipe_domains(guarded) - existing)
    if missing:
        guarded["conditions"] = conditions + [
            {"type": "forge:mod_loaded", "modid": domain} for domain in missing]
    return guarded


def guard_optional_tag(value: dict) -> dict:
    guarded = deepcopy(value)
    entries = []
    for entry in guarded.get("values", []):
        identifier = entry if isinstance(entry, str) else entry["id"]
        domain = identifier.removeprefix("#").split(":", 1)[0]
        if domain not in CORE_DOMAINS:
            entry = {"id": entry, "required": False} if isinstance(entry, str) else {**entry, "required": False}
        entries.append(entry)
    guarded["values"] = entries
    return guarded


def guarded_data(path: Path, value: object) -> object:
    if path.is_relative_to(DATA / "recipes"):
        return guard_optional_recipe(value)
    if path.is_relative_to(DATA / "tags"):
        return guard_optional_tag(value)
    return value


def write(path: Path, value: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(guarded_data(path, value), indent=2) + "\n", encoding="utf-8")


def guard_optional_data(check: bool = False) -> None:
    """Reconcile only owned recipes/tags, including hand-authored dimension host tags."""
    changed = {"recipes": 0, "tags": 0}
    for directory in changed:
        for path in sorted((DATA / directory).rglob("*.json")):
            original = json.loads(path.read_text())
            guarded = guarded_data(path, original)
            if original != guarded:
                changed[directory] += 1
                if not check:
                    write(path, guarded)
    if check and any(changed.values()):
        raise RuntimeError(f"Optional data guards missing: {changed}")
    print(f"optional data guards {'checked' if check else 'updated'}: {changed}")


def reset(path: Path) -> None:
    if path.exists():
        shutil.rmtree(path)
    path.mkdir(parents=True)


def require_curated_item_texture(directory: Path, item: str) -> None:
    texture = directory / f"{item}.png"
    if not texture.is_file():
        raise RuntimeError(
            f"missing curated item texture {texture}; run "
            "python tools/ore_body_art.py --write")


def png(
        path: Path,
        palette: list[str] | float,
        morphology: str | int,
        shape: int | None = None,
        crushed: bool = False) -> None:
    if shape is None:
        shape = int(morphology)
        morphology = "disseminated"
    colors = (
        [tuple(int(value[index:index + 2], 16) for index in (1, 3, 5)) for value in palette]
        if isinstance(palette, list)
        else [
            tuple(round(channel * 255) for channel in colorsys.hsv_to_rgb(palette, .70, .48)),
            tuple(round(channel * 255) for channel in colorsys.hsv_to_rgb(palette, .62, .72)),
            tuple(round(channel * 255) for channel in colorsys.hsv_to_rgb(palette, .42, .98)),
        ]
    )
    morphology_seed = zlib.crc32(morphology.encode("utf-8"))
    rows = []
    for y in range(16):
        row = bytearray()
        for x in range(16):
            if morphology == "gem_chip":
                # Three separated angular shards remain legible at inventory scale.  The
                # single-hue generator used a noisy checkerboard that made every gem chip
                # read as the same generic square.
                visible = (x, y) in {
                    (6, 3), (7, 3), (5, 4), (6, 4), (7, 4), (8, 4), (5, 5), (6, 5), (7, 5), (7, 6),
                    (11, 7), (12, 7), (10, 8), (11, 8), (12, 8), (11, 9),
                    (3, 9), (4, 9), (3, 10), (4, 10), (5, 10), (4, 11),
                }
            elif crushed:
                envelope = 3 <= x <= 12 and 7 <= y <= 12
                visible = envelope and y >= 8 + abs(x - 7) // 4 and ((x * 5 + y * 3 + shape) % 7 != 0)
            elif morphology in ("seam", "banded"):
                center = 7 + ((x * 3 + morphology_seed + shape) % 5 - 2) // 2
                visible = 2 <= x <= 13 and abs(y - center) <= 2 and ((x + y + shape) % 6 != 0)
            elif morphology in ("vein", "branching"):
                center = 3 + ((x * 5 + morphology_seed + shape) % 9)
                visible = 2 <= x <= 13 and (abs(y - center) <= 1 or (x + y + shape) % 11 == 0)
            elif morphology == "crystalline":
                visible = 3 <= x <= 12 and 3 <= y <= 12 and ((x * 7 + y * 11 + morphology_seed + shape) % 5 <= 1)
            else:
                visible = 2 <= x <= 13 and 3 <= y <= 12 and ((x * 7 + y * 11 + morphology_seed + shape) % 5 != 0)
            color = colors[(x + y + shape) % len(colors)] if morphology == "gem_chip" else colors[(x * 3 + y * 5 + shape) % len(colors)]
            row.extend((*color, 255 if visible else 0))
        rows.append(b"\0" + bytes(row))
    raw = b"".join(rows)
    def chunk(kind: bytes, payload: bytes) -> bytes:
        return struct.pack(">I", len(payload)) + kind + payload + struct.pack(">I", zlib.crc32(kind + payload))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def main() -> None:
    definitions = [json.loads(path.read_text()) for path in sorted(ORE_DIR.glob("*.json"))]
    by_family = {definition["id"]: definition for definition in definitions}
    if set(by_family) != set(FAMILIES):
        raise RuntimeError(f"family mismatch: missing={set(FAMILIES)-set(by_family)}, extra={set(by_family)-set(FAMILIES)}")

    lang_path = ASSETS / "lang/en_us.json"
    lang = json.loads(lang_path.read_text())

    # Fluid rendering is provided by IClientFluidTypeExtensions, but Minecraft
    # still resolves a blockstate and particle model for each liquid level.
    for material in OWNED_MOLTEN_MATERIALS:
        block = f"molten_{material}"
        write(ASSETS / f"blockstates/{block}.json", {
            "variants": {"": {"model": f"{NS}:block/{block}"}},
        })
        write(ASSETS / f"models/block/{block}.json", {
            "textures": {"particle": "minecraft:block/water_still"},
        })
    for key in list(lang):
        if any(token in key for token in ("ore_chunk_", "small_ore_chunk_", "crushed_", "rinsed_", "_concentrate", "_grinding_ball", "_chip")):
            del lang[key]
        elif key.startswith(f"block.{NS}.") and key != f"block.{NS}.oil_seep":
            del lang[key]

    item_models = ASSETS / "models/item"
    item_textures = ASSETS / "textures/item"
    for pattern in ("ore_chunk_*.json", "crushed_*.json", "rinsed_*.json", "small_ore_chunk_*.json", "*_concentrate.json", "*_grinding_ball.json", "*_chip.json"):
        for path in item_models.glob(pattern): path.unlink()
    # Curated chunk, small-chunk, crushed-feed, and concentrate sprites are reduced
    # from committed high-resolution masters and must never be replaced here.

    recipes = DATA / "recipes"
    for directory in (
            recipes / "crafting/small_chunks", recipes / "crafting/ore_reassembly",
            recipes / "crafting/immediate", recipes / "compat/create/crushing",
            recipes / "compat/create/milling/ore_chunks", recipes / "compat/create/separation",
            recipes / "compat/kaleidoscope_cookery/millstone",
            recipes / "compat/create/grinding_balls", recipes / "compat/create/rinsing",
            recipes / "compat/createsifter/sifting",
            recipes / "compat/pneumaticcraft/separation", recipes / "compat/bloodmagic/separation",
            recipes / "compat/hexerei/separation", recipes / "compat/hexerei/diamond_assay",
            recipes / "compat/ars_nouveau/separation",
            recipes / "compat/occultism/separation",
            recipes / "thermal/furnace", recipes / "thermal/blasting",
            recipes / "compat/tconstruct/melting", recipes / "compat/tconstruct/foundry",
            recipes / "compat/tconstruct/casting",
            recipes / "crafting/gem_chips"):
        reset(directory)
    processing_dir = DATA / "processing_definitions"
    reset(processing_dir)
    reset(DATA / "tags/blocks/deposit_ore_blocks")
    reset(DATA / "tags/items/crushed_feeds")
    reset(DATA / "tags/items/rinsed_feeds")
    reset(DATA / "loot_tables/blocks")
    ev_modifiers = RES / "defaultresources/excavated_variants/excavated_variants/modifiers/better_ore_geology"
    reset(ev_modifiers)
    ev_modifier_root = ev_modifiers.parent
    # Replace EV's broad default: hosted ore blocks retain mining classification, but
    # processing-facing ore item tags exclude the Realistic Ores family set.
    write(ev_modifier_root / "tag_attachment.json5", {
        "filter": "*",
        "tags": ["minecraft:blocks/mineable/pickaxe", "forge:blocks/ores", "c:blocks/ores"],
    })
    write(ev_modifier_root / "non_realistic_ore_item_tags.json5", {
        "filter": {
            "type": "not",
            "filter": {
                "type": "or",
                "filters": [f"ore:{family}" for family in FAMILIES],
            },
        },
        "tags": ["forge:items/ores", "c:items/ores"],
    })

    all_chunks, all_small, all_crushed, all_rinsed = [], [], [], []
    for index, family in enumerate(FAMILIES):
        definition = by_family[family]
        chunk, small = f"ore_chunk_{family}", f"small_ore_chunk_{family}"
        crushed, rinsed = f"crushed_{family}", f"rinsed_{family}"
        all_chunks.append(f"{NS}:{chunk}"); all_small.append(f"{NS}:{small}")
        all_crushed.append(f"{NS}:{crushed}"); all_rinsed.append(f"{NS}:{rinsed}")
        for item, suffix, label in (
                (chunk, "chunk", "Chunks of"),
                (crushed, "crushed", "Crushed"),
                (rinsed, "rinsed", "Rinsed")):
            texture = crushed if suffix == "rinsed" else item
            write(item_models / f"{item}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{texture}"}})
            require_curated_item_texture(item_textures, texture)
            material = definition['display_name'].removesuffix(' Deposit')
            lang[f"item.{NS}.{item}"] = f"{label} {material}"
        sample = f"surface_sample_{family}"
        family_name = definition["display_name"].removesuffix(" Deposit")
        lang[f"block.{NS}.{sample}"] = f"Surface Sample: {family_name}"
        write(item_models / f"{small}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"{NS}:item/{small}"},
        })
        require_curated_item_texture(item_textures, small)
        lang[f"item.{NS}.{small}"] = f"Small {definition['display_name'].removesuffix(' Deposit')} Chunk"
        write(DATA / f"loot_tables/blocks/{sample}.json", {
            "type": "minecraft:block",
            "pools": [{
                "rolls": 1.0,
                "entries": [{"type": "minecraft:item", "name": f"{NS}:{small}"}],
                "conditions": [{"condition": "minecraft:survives_explosion"}],
            }],
        })
        write(recipes / f"crafting/small_chunks/{family}.json", {"type": "minecraft:crafting_shapeless", "ingredients": [{"item": f"{NS}:{small}"}] * 9, "result": {"item": f"{NS}:{chunk}"}})
        write(recipes / f"compat/create/crushing/ore_chunks/{family}.json", {"type": "create:crushing", "conditions": [{"type": "forge:mod_loaded", "modid": "create"}], "ingredients": [{"item": f"{NS}:{chunk}"}], "processingTime": 400, "results": [{"item": f"{NS}:{crushed}", "count": 3}]})
        write(recipes / f"compat/create/milling/ore_chunks/{family}.json", {"type": "create:milling", "conditions": [{"type": "forge:mod_loaded", "modid": "create"}], "ingredients": [{"item": f"{NS}:{chunk}"}], "processingTime": 400, "results": [{"item": f"{NS}:{crushed}", "count": 2}]})
        early_mill = recipes / "compat/kaleidoscope_cookery/millstone"
        write(early_mill / f"ore_chunks/{family}.json", {
            "type": "kaleidoscope_cookery:millstone", "ingredient": {"item": f"{NS}:{chunk}"},
            "result": {"item": f"{NS}:{crushed}"},
        })
        from generate_exposure_models import loot
        core = f"core_{family}"
        lang[f"block.{NS}.{core}"] = f"{family_name} Core"
        write(DATA / f"loot_tables/blocks/{core}.json", loot(family, core))
        core_result = {"item": f"{NS}:{chunk}", "count": 3}
        write(early_mill / f"{core}.json", {
            "type": "kaleidoscope_cookery:millstone", "ingredient": {"item": f"{NS}:{core}"},
            "result": core_result,
        })
        write(recipes / f"compat/create/crushing/{core}.json", {
            "type": "create:crushing", "ingredients": [{"item": f"{NS}:{core}"}],
            "processingTime": 250, "results": [core_result],
        })
        hosted = []
        for variant in definition["variants"]:
            block, host = variant["block_id"], variant["copy_properties_from"]
            lang[f"block.{NS}.{block}"] = (
                f"{variant['host'].title()} {family_name} Margin")
            hosted.append(f"{NS}:{block}")
            write(early_mill / f"{block}.json", {
                "type": "kaleidoscope_cookery:millstone",
                "ingredient": {"type": "forge:nbt", "item": f"{NS}:{block}"},
                "results": [{"item": f"{NS}:{chunk}"}, {"item": host}],
            })
            write(DATA / f"loot_tables/blocks/{block}.json", loot(family, block))
            write(recipes / f"compat/create/crushing/{block}.json", {"type": "create:crushing", "conditions": [{"type": "forge:mod_loaded", "modid": "create"}], "ingredients": [{"type": "forge:nbt", "item": f"{NS}:{block}"}], "processingTime": 250, "results": [{"item": f"{NS}:{chunk}"}, {"item": host}]})
            write(recipes / f"crafting/ore_reassembly/{block}.json", {"type": "minecraft:crafting_shapeless", "ingredients": [{"item": f"{NS}:{chunk}"}, {"item": host}], "result": {"item": f"{NS}:{block}"}})
        write(DATA / f"tags/blocks/deposit_ore_blocks/{family}.json", {"replace": False, "values": [*hosted, f"{NS}:{core}"]})
        ev_tags = ["minecraft:blocks/mineable/pickaxe", f"{NS}:blocks/deposit_ore_blocks/{family}",
                   f"{NS}:blocks/deposit_ore_blocks"]
        if family in RADIOACTIVE_FAMILIES:
            element = RADIOACTIVE_FAMILIES[family]
            ev_tags.append(f"{NS}:blocks/radioactive_forms/{element}/hosted_ore_blocks")
        write(ev_modifiers / f"{family}.json5", {
            "filter": f"ore:{family}",
            "tags": ev_tags,
        })

        primary, coproducts = TECHNICAL_ASSAYS[family]
        processing = {
            "schema": "bc.better_ore_geology.processing.v3",
            "family": family,
            "primary": {"material": primary, "output": canonical_output(primary)},
            "stages": {"chunk": chunk, "crushed": crushed, "rinsed": rinsed},
            "routes": {
                "tech": {
                    "input_count": 4,
                    "pressure": 2.0,
                    "primary_count": 4,
                    "coproducts": [
                        {"material": material, "grade": grade, "nominal_chance": GRADE[grade]}
                        for material, grade in coproducts if material not in RETIRED_COPRODUCTS
                    ],
                },
                "hand_sifting": {"input_count": 1, "primary_units": 1},
                "dry_sifting": {"input_count": 1, "primary_units": 1},
                "waterlogged_zinc": {"input_count": 1, "grades": {"major": .125, "minor": .0625}},
                "waterlogged_brass": {"input_count": 1, "grades": {"major": .25, "minor": .125, "trace": .05, "precious": .0125}},
                "blood": {"input_count": 1, "feed": crushed, "primary_units": 1},
                "hexerei": {"input_count": 4, "feed": crushed, "primary_units": 0 if family == "tin_quartz" else 4},
                "ars": {"input_count": 1, "output": crushed, "feed_units": 2, "essence": ARS_ESSENCES[family], "chance": .25},
                "occultism": {"input_count": 1, "output": crushed, "feed_units": 1, "uses_crusher_multiplier": True},
            },
        }
        if family == "tin_quartz":
            processing["routes"]["ars"]["bonus"] = {
                "item": "ars_nouveau:source_gem", "chance": .0625,
            }
            processing["routes"]["hexerei"]["diamond_assay"] = {
                "input": f"{NS}:{crushed}", "input_count": 4,
                "selenite_count": 4, "water": 250,
                "heat": "heated", "output": f"{NS}:diamond_chip",
            }
        if family == "black_shale":
            processing["routes"]["waterlogged_zinc"]["grades"]["trace"] = .025
        if family == "highland_skarn":
            for mesh in ("zinc", "brass"):
                processing["routes"][f"waterlogged_{mesh}"]["grades"] = {}
            processing["routes"]["waterlogged_andesite"] = {
                "input_count": 1, "output": canonical_output("molybdenum"),
            }
            processing["routes"]["tech"]["coproducts"][0]["guaranteed_count"] = 1
        write(processing_dir / f"{family}.json", processing)

        write(recipes / f"compat/create/rinsing/{family}.json", {
            "type": "create:filling",
            "conditions": [{"type": "forge:mod_loaded", "modid": "create"}],
            "ingredients": [
                {"item": f"{NS}:{crushed}"},
                {"fluid": "minecraft:water", "amount": 250},
            ],
            "results": [{"item": f"{NS}:{rinsed}"}],
        })

        family_sifting = recipes / f"compat/createsifter/sifting/{family}"
        for mesh in ("string", "andesite", "zinc", "brass"):
            feed_id = f"{NS}:{crushed}"
            write(family_sifting / f"{mesh}_dry.json",
                  sifting_recipe(feed_id, mesh, [canonical_output(primary)], False))
            wet_results = [canonical_output(primary)]
            if family == "highland_skarn" and mesh == "andesite":
                wet_results = [processing["routes"]["waterlogged_andesite"]["output"]]
            elif family != "highland_skarn" and mesh == "zinc":
                wet_results += [canonical_output(material, chance=GRADE[grade] / 8)
                                for material, grade in coproducts
                                if material not in RETIRED_COPRODUCTS
                                and (grade in ("major", "minor") or family == "black_shale" and grade == "trace")]
            elif family != "highland_skarn" and mesh == "brass":
                wet_results += [canonical_output(material, chance=GRADE[grade] / 4)
                                for material, grade in coproducts if material not in RETIRED_COPRODUCTS]
            write(family_sifting / f"{mesh}_wet.json",
                  sifting_recipe(feed_id, mesh, wet_results, True))

        tech_results = [canonical_output(primary, 4)]
        tech_results += [canonical_output(material) for material, _ in coproducts
                         if material not in RETIRED_COPRODUCTS]
        write(recipes / f"compat/pneumaticcraft/separation/{family}.json", {
            "type": "pneumaticcraft:pressure_chamber",
            "conditions": [{"type": "forge:mod_loaded", "modid": "pneumaticcraft"}],
            "inputs": [{
                "type": "pneumaticcraft:stacked_item",
                "item": f"{NS}:{rinsed}",
                "count": 4,
            }],
            "pressure": 2.0,
            "results": tech_results,
        })

        write(recipes / f"compat/bloodmagic/separation/{family}.json", {
            "type": "bloodmagic:arc",
            "conditions": [{"type": "forge:mod_loaded", "modid": "bloodmagic"}],
            "input": {"item": f"{NS}:{crushed}"},
            "inputsize": 1,
            "tool": {"tag": "bloodmagic:arc/cuttingfluid"},
            "consumeingredient": False,
            "mainoutputchance": 0.0,
            "output": canonical_output(primary),
            "addedoutput": [{"type": {"item": "bloodmagic:corrupted_tinydust"}, "chance": .25, "mainchance": 0.0}],
        })

        # Tin's identical paid cauldron load is reserved for its diamond assay.
        if family != "tin_quartz":
            write(recipes / f"compat/hexerei/separation/{family}.json", {
            "type": "hexerei:mixingcauldron",
            "conditions": [{"type": "forge:mod_loaded", "modid": "hexerei"}],
            "liquid": {"fluid": "minecraft:water"},
            "ingredients": ([{"item": f"{NS}:{crushed}"}] * 4
                            + [{"item": "hexerei:selenite_shard"}] * 4),
            "output": canonical_output(primary, 4),
            "liquidOutput": {"fluid": "minecraft:water"},
            "fluidLevelsConsumed": 250,
            "heatRequirement": "heated",
        })
        if family == "tin_quartz":
            write(recipes / "compat/hexerei/diamond_assay/tin_quartz.json", {
                "type": "hexerei:mixingcauldron",
                "conditions": [{"type": "forge:mod_loaded", "modid": "hexerei"}],
                "liquid": {"fluid": "minecraft:water"},
                "ingredients": ([{"item": f"{NS}:{crushed}"}] * 4
                                + [{"item": "hexerei:selenite_shard"}] * 4),
                "output": {"item": f"{NS}:diamond_chip"},
                "liquidOutput": {"fluid": "minecraft:water"},
                "fluidLevelsConsumed": 250,
                "heatRequirement": "heated",
            })

        ars_outputs = [{"item": f"{NS}:{crushed}", "count": 2, "chance": 1.0, "maxRange": 1}, {
            "chance": .25, "count": 1, "item": ARS_ESSENCES[family], "maxRange": 1,
        }]
        if family == "tin_quartz":
            ars_outputs.append({
                "chance": .0625, "count": 1,
                "item": "ars_nouveau:source_gem", "maxRange": 1,
            })
        write(recipes / f"compat/ars_nouveau/separation/{family}.json", {
            "type": "ars_nouveau:crush",
            "conditions": [{"type": "forge:mod_loaded", "modid": "ars_nouveau"}],
            "input": {"item": f"{NS}:{chunk}"},
            "output": ars_outputs,
            "skip_block_place": False,
        })

        write(recipes / f"compat/occultism/separation/{family}.json", {
            "type": "occultism:crushing",
            "conditions": [{"type": "forge:mod_loaded", "modid": "occultism"}],
            "crushing_time": 200,
            "ignore_crushing_multiplier": False,
            "ingredient": {"item": f"{NS}:{chunk}"},
            "result": {"item": f"{NS}:{crushed}", "count": 1},
        })

        kind, output, fraction, fluid = MATERIALS[primary]
        if kind == "metal" and fraction is not None:
            for recipe_type, cooking_time in (("furnace", 240), ("blasting", 120)):
                write(recipes / f"thermal/{recipe_type}/{family}_chunk.json", {
                    "type": "minecraft:smelting" if recipe_type == "furnace" else "minecraft:blasting",
                    "ingredient": {"item": f"{NS}:{chunk}"},
                    "result": {"item": fraction, "count": 4},
                    "experience": .1,
                    "cookingtime": cooking_time,
                })
        if kind == "metal" and fluid:
            fluid_result = {"tag": fluid, "amount": 40} if fluid.startswith("forge:") else {"fluid": fluid, "amount": 40}
            temperature = HEAT.get(primary, 950)
            condition = [{"type": "forge:mod_loaded", "modid": "tconstruct"}]
            write(recipes / f"compat/tconstruct/melting/{family}_chunk.json", {"type": "tconstruct:melting", "conditions": condition, "ingredient": {"item": f"{NS}:{chunk}"}, "result": fluid_result, "temperature": temperature, "time": 120})
            if family in ("brassroot", "copper_bloom", "ghostpitch", "embercrown", "ironstone", "tin_quartz"):
                write(recipes / f"compat/tconstruct/melting/{family}_small_chunk.json", {
                    "type": "tconstruct:melting", "conditions": condition,
                    "ingredient": {"item": f"{NS}:{small}"}, "result": {**fluid_result, "amount": 4},
                    "temperature": temperature, "time": 14,
                })

    write(DATA / "loot_tables/blocks/oil_seep.json", {
        "type": "minecraft:block",
        "pools": [{
            "rolls": 1.0,
            "entries": [{"type": "minecraft:item", "name": f"{NS}:oil_seep"}],
            "conditions": [{"condition": "minecraft:survives_explosion"}],
        }],
    })
    write(DATA / "tags/items/deposit_chunks.json", {"replace": False, "values": all_chunks})
    obsolete_chunk_tag = DATA / "tags/items/ore_chunks.json"
    if obsolete_chunk_tag.exists(): obsolete_chunk_tag.unlink()
    write(DATA / "tags/items/small_ore_chunks.json", {"replace": False, "values": all_small})
    write(DATA / "tags/items/crushed_feeds.json", {"replace": False, "values": all_crushed})
    write(DATA / "tags/items/rinsed_feeds.json", {"replace": False, "values": all_rinsed})
    write(DATA / "tags/items/metal_concentrates.json", {
        "replace": False,
        "values": [f"{NS}:{material}_concentrate" for material in CONCENTRATE_MATERIALS],
    })
    reset(DATA / "tags/items/deposit_chunks")
    for family in FAMILIES:
        write(DATA / f"tags/items/deposit_chunks/{family}.json", {"replace": False, "values": [f"{NS}:ore_chunk_{family}"]})
        write(DATA / f"tags/items/crushed_feeds/{family}.json", {"replace": False, "values": [f"{NS}:crushed_{family}"]})
        write(DATA / f"tags/items/rinsed_feeds/{family}.json", {"replace": False, "values": [f"{NS}:rinsed_{family}"]})
    write(DATA / "tags/blocks/deposit_ore_blocks.json", {"replace": False, "values": [f"#{NS}:deposit_ore_blocks/{family}" for family in FAMILIES]})

    for index, material in enumerate(CONCENTRATE_MATERIALS):
        item = f"{material}_concentrate"
        write(item_models / f"{item}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{item}"}})
        require_curated_item_texture(item_textures, item)
        lang[f"item.{NS}.{item}"] = f"{material.replace('_', ' ').title()} Concentrate"
        kind, output, fraction, fluid = MATERIALS[material]
        if fraction is not None:
            for recipe_type, cooking_time in (("furnace", 240), ("blasting", 120)):
                write(recipes / f"thermal/{recipe_type}/concentrate_{material}.json", {
                    "type": "minecraft:smelting" if recipe_type == "furnace" else "minecraft:blasting",
                    "ingredient": {"item": f"{NS}:{item}"},
                    "result": {"item": fraction, "count": 4},
                    "experience": .2,
                    "cookingtime": cooking_time,
                })
        if fluid:
            result = ({"tag": fluid, "amount": 40} if fluid.startswith("forge:") else {"fluid": fluid, "amount": 40})
            temperature = HEAT.get(material, 950)
            write(recipes / f"compat/tconstruct/melting/concentrate_{material}.json", {"type": "tconstruct:melting", "conditions": [{"type": "forge:mod_loaded", "modid": "tconstruct"}], "ingredient": {"item": f"{NS}:{item}"}, "result": result, "temperature": temperature, "time": 120})

    # Owned molten reagents intentionally have no castable ingot or nugget.

    for index, (gem, output) in enumerate((("diamond", "minecraft:diamond"), ("emerald", "minecraft:emerald"), ("amethyst", "minecraft:amethyst_shard"))):
        item = f"{gem}_chip"
        write(item_models / f"{item}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{item}"}})
        require_curated_item_texture(item_textures, item)
        lang[f"item.{NS}.{item}"] = f"{gem.title()} Chip"
        write(recipes / f"crafting/gem_chips/{gem}_assemble.json", {"type": "minecraft:crafting_shapeless", "ingredients": [{"item": f"{NS}:{item}"}] * 9, "result": {"item": output}})

    write(recipes / "crafting/immediate/embercrown_magma.json", {
        "type": "minecraft:crafting_shaped",
        "pattern": ["HH", "HH"],
        "key": {"H": {"item": f"{NS}:ore_chunk_embercrown"}},
        "result": {"item": "minecraft:magma_block"},
    })
    write(RES / "data/minecraft/tags/blocks/soul_fire_base_blocks.json", {
        "replace": False,
        "values": [f"{NS}:black_shale", f"{NS}:deepslate_black_shale"],
    })

    for material in OWNED_MOLTEN_MATERIALS:
        bucket = f"molten_{material}_bucket"
        write(item_models / f"{bucket}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{bucket}"}})
        require_curated_item_texture(item_textures, bucket)
        lang[f"item.{NS}.{bucket}"] = f"Molten {material.title()} Bucket"
        lang[f"block.{NS}.molten_{material}"] = f"Molten {material.title()}"
        write(RES / f"data/forge/tags/fluids/molten_{material}.json", {
            "replace": False,
            "values": [f"{NS}:molten_{material}", f"{NS}:flowing_molten_{material}"],
        })

    # Hosted blocks are mining data, never processing-facing ore items.
    forge_item_tags = RES / "data/forge/tags/items"
    if forge_item_tags.exists():
        for path in forge_item_tags.glob("ores*.json"): path.unlink()
        ores_dir = forge_item_tags / "ores"
        if ores_dir.exists(): shutil.rmtree(ores_dir)
    hosted_item_tags = DATA / "tags/items/deposit_ore_blocks"
    if hosted_item_tags.exists(): shutil.rmtree(hosted_item_tags)
    all_hosted_item_tag = DATA / "tags/items/deposit_ore_blocks.json"
    if all_hosted_item_tag.exists(): all_hosted_item_tag.unlink()

    # Cross-mod radiation rules consume these stable categories without knowing block layouts.
    for family, element in RADIOACTIVE_FAMILIES.items():
        write(DATA / f"tags/items/radioactive_forms/{element}/small_chunks.json", {"replace": False, "values": [f"{NS}:small_ore_chunk_{family}"]})
        write(DATA / f"tags/items/radioactive_forms/{element}/full_chunks.json", {"replace": False, "values": [f"{NS}:ore_chunk_{family}"]})
        write(DATA / f"tags/items/radioactive_forms/{element}/crushed_feed.json", {"replace": False, "values": [f"{NS}:crushed_{family}"]})
        write(DATA / f"tags/items/radioactive_forms/{element}/rinsed_feed.json", {"replace": False, "values": [f"{NS}:rinsed_{family}"]})
        write(DATA / f"tags/items/radioactive_forms/{element}/concentrate.json", {"replace": False, "values": [f"{NS}:{element}_concentrate"]})
        # Alex Caves tags the shard as forge:nuggets/uranium (9 per uranium raw
        # item); neither that raw item nor thorium is a valid final ingot.
        final_forms = ["alexscaves:uranium_shard"] if element == "uranium" else []
        write(DATA / f"tags/items/radioactive_forms/{element}/final_forms.json", {"replace": False, "values": final_forms})
        blocks = [f"{NS}:{variant['block_id']}" for variant in by_family[family]["variants"]]
        write(DATA / f"tags/blocks/radioactive_forms/{element}/hosted_ore_blocks.json", {"replace": False, "values": [*blocks, f"{NS}:core_{family}"]})

    write(lang_path, dict(sorted(lang.items())))
    guard_optional_data()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--guard-optional-data", action="store_true",
                      help="Update only owned recipe conditions and optional tag references")
    mode.add_argument("--check-optional-data", action="store_true",
                      help="Check owned recipe/tag guards without writing resources")
    args = parser.parse_args()
    if args.guard_optional_data or args.check_optional_data:
        guard_optional_data(check=args.check_optional_data)
    else:
        main()
