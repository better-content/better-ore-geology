#!/usr/bin/env python3
"""Native deposits: role and host are registry identities, not blockstate properties."""
import argparse
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'src/main/resources'
ASSETS = RES / 'assets/better_ore_geology'
DATA = RES / 'data/better_ore_geology'
FAMILIES = ('coal_measures', 'ironstone', 'copper_bloom', 'tin_quartz', 'brassroot',
            'highland_skarn', 'ghostpitch', 'embercrown', 'black_shale')
FACES = ('north', 'east', 'south', 'west', 'up', 'down')


def loot(family, name):
    silk = {'condition': 'minecraft:match_tool', 'predicate': {'enchantments': [
        {'enchantment': 'minecraft:silk_touch', 'levels': {'min': 1}}]}}
    intact = {'type': 'minecraft:item', 'name': 'better_ore_geology:' + name, 'conditions': [silk]}
    chunks = {'type': 'minecraft:item', 'name': 'better_ore_geology:ore_chunk_' + family}
    if name == 'core_' + family:
        chunks['functions'] = [{'function': 'minecraft:set_count',
                                'count': {'type': 'minecraft:uniform', 'min': 2, 'max': 4}}]
    return {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [
        {'type': 'minecraft:alternatives', 'children': [intact, chunks]}],
        'conditions': [{'condition': 'minecraft:survives_explosion'}]}]}


def resources(family, host):
    name = ('' if host == 'stone' else host + '_') + family
    role = 'core' if host == 'core' else 'margin'
    variants = {}
    for slot in range(3):
        model = f'{name}_{slot}' if role == 'core' else f'{name}_margin_{slot}'
        path = f'better_ore_geology:block/body/{name}/{role}_{slot}'
        end = path + ('_top' if host == 'deepslate' else '')
        yield ASSETS / f'models/block/{model}.json', {
            'parent': 'minecraft:block/cube_bottom_top', 'textures': {'side': path, 'bottom': end, 'top': end}}
        variants[f'ore_face={slot}'] = {'model': 'better_ore_geology:block/' + model}
    yield ASSETS / f'blockstates/{name}.json', {'variants': variants}
    yield ASSETS / f'models/item/{name}.json', {'parent': variants['ore_face=0']['model']}
    yield DATA / f'loot_tables/blocks/{name}.json', loot(family, name)


def main():
    parser = argparse.ArgumentParser()
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument('--write', action='store_true')
    mode.add_argument('--check', action='store_true')
    parser.add_argument('--family', choices=FAMILIES)
    args = parser.parse_args()

    def emit(path, data):
        if args.write:
            path.write_text(json.dumps(data, indent=2) + '\n')
        elif json.loads(path.read_text()) != data:
            raise SystemExit('Resource drift: ' + str(path))

    for family in ([args.family] if args.family else FAMILIES):
        for host in ('stone', 'deepslate', 'core'):
            for path, data in resources(family, host):
                emit(path, data)
        path = DATA / f'better_ore_geology/{family}.json'
        definition = json.loads(path.read_text())
        for variant in definition['variants']:
            base = 'better_ore_geology:block/body/' + variant['block_id'] + '/margin_0'
            variant['textures'] = {face: base + ('_top' if variant['host'] == 'deepslate'
                                                 and face in ('up', 'down') else '') for face in FACES}
        emit(path, definition)
        for tag in definition['tags']:
            namespace, key = tag.split(':')
            path = RES / f'data/{namespace}/tags/blocks/{key}.json'
            data = json.loads(path.read_text())
            data['values'] = sorted(set(data['values']) | {'better_ore_geology:core_' + family})
            emit(path, data)
    print('Verified native ore models, states, items, mining tags and loot tables')


if __name__ == '__main__':
    main()
