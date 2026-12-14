"""Read a stopped four-mod test world's Forge registry and actual block-state arrays.
Usage: python check_subwild_chunks.py PATH/TO/world (requires nbtlib, numpy).
Counts below Y=48 plus Embercrown's shallow sections. Exposure counts exclude section boundary faces.
"""
from collections import Counter
from pathlib import Path
import io
import sys
import zlib

import nbtlib
import numpy as np
from generate_subwild_hosts import hosts

FAMILIES = 'ironstone copper_bloom coal_measures tin_quartz brassroot black_shale ghostpitch embercrown highland_skarn'.split()


def check(world):
    substrates = {f'{ns}_{path}': f'{ns}:{path}' for ns, path in hosts()}
    substrates.update({k: f'minecraft:{k}' for k in ['gravel', 'basalt', 'blackstone']})
    targets = {f'excavated_variants:{key}_{ore}': (block, ore)
               for key, block in substrates.items() for ore in FAMILIES}
    registry = nbtlib.load(world / 'level.dat')['fml']['Registries']['minecraft:block']['ids']
    registered = {str(entry['K']) for entry in registry}
    if any(key.startswith('excavated_variants:minecraft_farmland_') for key in registered):
        raise ValueError('Farmland must not be registered as a deposit host')
    for host in ('snow_block', 'ice', 'packed_ice', 'blue_ice'):
        if any(key.startswith(f'excavated_variants:minecraft_{host}_') for key in registered):
            raise ValueError(f'{host} must not be registered as a deposit host')
    missing = targets.keys() - registered
    if missing:
        raise ValueError(f'Missing {len(missing)} variants: {sorted(missing)[:10]}')
    print(f'{len(targets)} host/family pairs registered')
    natural, visible = Counter(), Counter()
    chunks = 0
    for path in sorted((world / 'region').glob('*.mca')):
        raw = path.read_bytes()
        for i in range(1024):
            off = int.from_bytes(raw[i*4:i*4+3], 'big') * 4096
            if not off:
                continue
            length = int.from_bytes(raw[off:off+4], 'big')
            assert raw[off+4] == 2, 'expected zlib region'
            chunk = nbtlib.File.parse(io.BytesIO(zlib.decompress(raw[off+5:off+4+length])))
            if chunk['Status'] != 'minecraft:full':
                continue
            chunks += 1
            for section in chunk['sections']:
                states = section.get('block_states')
                section_y = int(section['Y'])
                if states is None or section_y > 4:
                    continue
                palette = [str(t['Name']) for t in states['palette']]
                found = targets.keys() & set(palette)
                if section_y >= 3:
                    found = {variant for variant in found if targets[variant][1] == 'embercrown'}
                if not found:
                    continue
                bits = max(4, (len(palette)-1).bit_length())
                index = np.arange(4096, dtype=np.uint64)
                packed = np.asarray(states.get('data', [0]*256), dtype=np.uint64)
                a = ((packed[index // (64//bits)] >> (index % (64//bits)*bits)) & ((1<<bits)-1)).reshape(16,16,16)
                neighbors = [a[:-2,1:-1,1:-1], a[2:,1:-1,1:-1], a[1:-1,:-2,1:-1], a[1:-1,2:,1:-1], a[1:-1,1:-1,:-2], a[1:-1,1:-1,2:]]
                air = [i for i,k in enumerate(palette) if k in ('minecraft:air','minecraft:cave_air')]
                exposed = np.logical_or.reduce([np.isin(v,air) for v in neighbors])
                for variant in found:
                    host, ore = targets[variant]
                    value = palette.index(variant)
                    count = int(np.count_nonzero(a == value))
                    if count:
                        natural[host,ore] += count
                    if host in palette:
                        lining = np.logical_or.reduce([v == palette.index(host) for v in neighbors])
                        count = int(np.count_nonzero((a[1:-1,1:-1,1:-1] == value) & exposed & lining))
                        if count:
                            visible[host,ore] += count
    print(chunks, 'full chunks;', sum(natural.values()), 'natural blocks across', len(natural), 'pairs;', sum(visible.values()), 'exposed beside matching host across', len(visible), 'pairs')
    for ore in FAMILIES:
        print(ore, 'natural', sum(n for (h,f),n in natural.items() if f==ore), 'exposed', sum(n for (h,f),n in visible.items() if f==ore))
    if not visible['subwild:mossy_stone','ironstone']:
        raise ValueError('Did not reproduce exposed mossy-stone ironstone on the reference seed')


if __name__ == '__main__':
    check(Path(sys.argv[1]))
