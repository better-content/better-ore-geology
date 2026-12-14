"""Check a bounded, isolated ore body in saved FULL Anvil chunks (requires nbtlib).
Usage: inspect_body_save.py WORLD FAMILY xmin ymin zmin xmax ymax zmax
The box must enclose a single entire body; don't combine overlapping occurrences.
"""
import argparse,collections,functools,io,json,zlib
from pathlib import Path
import nbtlib
p=argparse.ArgumentParser(description=__doc__);p.add_argument('--cells',action='store_true',help='Include coordinates and persisted slots for cutaway diagrams.');p.add_argument('--allow-thin',action='store_true',help='Allow zero interior cells if the six-neighbor oracle agrees.');p.add_argument('--split', type=int, help='Check exact left/right margin hosts at gallery center X.');p.add_argument('world',type=Path);p.add_argument('family');p.add_argument('bounds',type=int,nargs=6);args=p.parse_args()
@functools.lru_cache(None)
def chunk(cx,cz):
    with (args.world/'region'/f'r.{cx//32}.{cz//32}.mca').open('rb') as f:
        f.seek(4*(cx%32+32*(cz%32))); sector=int.from_bytes(f.read(3),'big');assert sector;f.seek(4096*sector);size=int.from_bytes(f.read(4),'big');assert f.read(1)==b'\x02';tag=nbtlib.File.parse(io.BytesIO(zlib.decompress(f.read(size-1))))
    assert str(tag['Status']).endswith('full');out={}
    for s in tag['sections']:
        if 'block_states' not in s:continue
        states=s['block_states'];pal=[(str(v['Name']),int(v.get('Properties',{}).get('ore_face',-1))) for v in states['palette']];out[int(s['Y'])]=(pal,max(4,(len(pal)-1).bit_length()),tuple(map(int,states.get('data',()))))
    return out
x0,y0,z0,x1,y1,z1=args.bounds;cells={};counts=collections.Counter()
for x in range(x0,x1+1):
    for z in range(z0,z1+1):
        sections=chunk(x//16,z//16)
        for y in range(y0,y1+1):
            if y//16 not in sections:continue
            pal,bits,arr=sections[y//16];idx=(y%16)*256+(z%16)*16+x%16;per=64//bits;name,slot=pal[0 if len(pal)==1 else (arr[idx//per]>>((idx%per)*bits))&((1<<bits)-1)]
            if slot>=0 and name.split(':')[1].endswith(args.family):
                assert slot < 3, (name, slot)
                core = name == 'better_ore_geology:core_' + args.family
                if args.split is not None and not core:
                    left = 'sandstone' if args.family == 'embercrown' else 'andesite'
                    right = 'deepslate_' if args.family == 'ghostpitch' else ''
                    prefix = f'excavated_variants:{left}_' if x < args.split else f'better_ore_geology:{right}'
                    assert name == prefix + args.family, (x, y, z, name, prefix + args.family)
                cells[x,y,z] = (slot, core)
                counts[(name,'core' if core else 'margin')] += 1
directions = [(1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)]
wrong = [p for p, (_, core) in cells.items() if core != all(
    (p[0]+dx,p[1]+dy,p[2]+dz) in cells for dx,dy,dz in directions)]
example = next((p for p, (_, core) in cells.items() if core), None)
print(json.dumps({**({'cells': [[*p,slot,core] for p,(slot,core) in cells.items()]} if args.cells else {}),
                  'count':len(cells), 'by_block_and_role':{' '.join(k):v for k,v in counts.items()},
                  'classification_errors':len(wrong), 'example_core':example}, indent=2))
assert cells and not wrong and (args.allow_thin or example is not None)
