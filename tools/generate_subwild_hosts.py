"""Emit optional EV host declarations for SubWild 1.0.4's cave surface palettes.

Intentionally exclude speleothems, patches, stairs, slabs, ore blocks and fluids.
The pack's existing EV entries own ordinary stone, gravel, basalt, etc.; never
register a second stone ID for those blocks. Keep the private type off other ores.
"""
from pathlib import Path
import argparse
import json

ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / 'src/main/resources/defaultresources/excavated_variants/excavated_variants/variants/better_ore_geology_subwild.json5'
TYPE = 'better_ore_geology_subwild_lining'


def hosts():
    rock = 'andesite basalt blackstone diorite granite obsidian red_sandstone sandstone smooth_red_sandstone smooth_sandstone stone'.split()
    for prefix, materials in [('hot', rock), ('molten', rock), ('mossy', rock + ['dirt', 'gravel', 'red_sand', 'sand']), ('wet', 'andesite diorite granite obsidian stone'.split())]:
        for material in materials:
            yield 'subwild', prefix + '_' + material
    for material in '''cobblestone cobbled_deepslate mossy_cobblestone obsidian magma_block
        dirt coarse_dirt podzol mycelium moss_block clay sand red_sand
        smooth_sandstone smooth_red_sandstone terracotta prismarine'''.split():
        yield 'minecraft', material
    for color in 'light_gray orange white red brown yellow'.split():
        yield 'minecraft', color + '_terracotta'
    for coral in 'brain bubble fire horn tube'.split():
        for prefix in ['', 'dead_']:
            yield 'minecraft', prefix + coral + '_coral_block'


def render():
    rows = []
    for namespace, path in sorted(hosts()):
        rows.append(dict(id=f'{namespace}_{path}', block_id=f'{namespace}:{path}',
                         lang={'en_us': path.replace('_', ' ').title()}, types=[TYPE]))
    # Reuse the existing IDs (including pack gravel), retaining their other ore types.
    for path, original in [('gravel', 'gravel'), ('basalt', 'nether'), ('blackstone', 'nether')]:
        rows.append(dict(id=path, block_id='minecraft:' + path,
                         lang={'en_us': path.title()}, types=[original, TYPE]))
    # mod_id gates the whole group, including the vanilla substrates, on SubWild.
    return json.dumps(dict(mod_id='subwild', provided_stones=rows, provided_ores=[]), indent=2) + '\n'


def surface_resources():
    # Private EV type shared only by our nine families. Do not gate grass on either optional mod.
    regolith = 'beige_limestone conglomerate dolomite gabbro granodiorite grey_limestone kimberlite limestone mudstone phyllite quartzite rhyolite sandstone siltstone slate stone white_granite'.split()
    rows = [rock + suffix for rock in regolith for suffix in ('_regolith', '_grassy_regolith')]
    assert len(set(rows)) == 34
    for namespace, paths in [('unearthed', rows), ('minecraft', ['grass_block'])]:
        stones = [dict(id=f'{namespace}_{path}', block_id=f'{namespace}:{path}',
                       lang={'en_us': path.replace('_', ' ').title()}, types=[TYPE]) for path in paths]
        yield OUTPUT.with_name(f'better_ore_geology_{namespace}_surface.json5'), dict(
            mod_id=namespace, provided_stones=stones, provided_ores=[])
    tag = ROOT / 'src/main/resources/data/better_ore_geology/tags/blocks/surface_margin_hosts.json'
    values = ['minecraft:dirt', 'minecraft:coarse_dirt', 'minecraft:grass_block',
              dict(id='subwild:mossy_dirt', required=False)]
    values.extend(dict(id='unearthed:' + path, required=False) for path in rows)
    yield tag, dict(replace=False, values=values)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    check = parser.parse_args().check
    for path, data in [(OUTPUT, json.loads(render())), *surface_resources()]:
        text = json.dumps(data, indent=2) + '\n'
        if check:
            if path.read_text() != text:
                raise SystemExit(f'Stale generated resource: {path}')
        else:
            path.write_text(text)
