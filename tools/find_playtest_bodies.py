"""Read-only search of a stopped pack save. List actual ore cells, not merely palette entries.
For families using both routes, classify examples by distance to a recorded ADLODS center.
Ghostpitch and Embercrown have exclusive production routes.
"""
import argparse,collections,io,json,zlib
from pathlib import Path
import nbtlib
import numpy as np
p=argparse.ArgumentParser(description=__doc__);p.add_argument('world',type=Path);args=p.parse_args();world=args.world
families=['coal_measures','ironstone','copper_bloom','tin_quartz','brassroot','highland_skarn','ghostpitch','embercrown','black_shale'];names={'coal':'coal_measures','iron':'ironstone',**dict(zip(families,families))}
save=nbtlib.load(world/'level.dat');registry={str(r['K']) for r in save['fml']['Registries']['minecraft:block']['ids']};pairs={f:sorted(k for k in registry if k.startswith('excavated_variants:') and k.endswith('_'+f)) for f in families};clues={};level=save['Data'];spawn=tuple(int(level['Spawn'+a]) for a in 'XYZ');reports=collections.defaultdict(list);file=world/'data/large_ore_deposits.dat'
def signed(i,b):return (i+(1<<(b-1)))%(1<<b)-(1<<(b-1))
if file.exists():
    for d in nbtlib.load(file)['data'].get('generated',[]):
        name=str(d['name']).removesuffix('_echo');packed=int(d['pos']);pos=(signed(packed>>38,26),signed(packed,12),signed(packed>>12,26));
        if name in names and int(d['size'])>0:reports[names[name]].append((pos,int(d['size'])))
counts=collections.defaultdict(collections.Counter);best={};dist=lambda p,q:sum((a-b)**2 for a,b in zip(p,q));axis=np.arange(4096);chunks=0
for mca in sorted((world/'region').glob('r.*.mca')):
    raw=mca.read_bytes()
    for i in range(0,4096,4):
        off=4096*int.from_bytes(raw[i:i+3],'big');
        if not off or raw[off+4]!=2:continue
        n=int.from_bytes(raw[off:off+4],'big');data=zlib.decompress(raw[off+5:off+4+n]);
        if b'ore_face' not in data and b'surface_sample_' not in data:continue
        c=nbtlib.File.parse(io.BytesIO(data));
        if not str(c['Status']).endswith('full'):continue
        chunks+=1;cx=int(c['xPos'])*16;cz=int(c['zPos'])*16
        for sec in c['sections']:
            bs=sec.get('block_states');
            if not bs:continue
            pal=bs['palette'];ids=[]
            for j,v in enumerate(pal):
                prop=v.get('Properties',{});slot=int(prop.get('ore_face',-1));
                block=str(v['Name']);
                if block.startswith('better_ore_geology:surface_sample_'):
                    f=block.split('surface_sample_',1)[1]
                    if f in families:ids.append((j,f,-1,block))
                if slot<0:continue
                f=next((f for f in families if block.endswith(':'+f) or block.endswith('_'+f)),None)
                if f:ids.append((j,f,slot,block))
            if not ids:continue
            bits=max(4,(len(pal)-1).bit_length());per=64//bits;values=((np.asarray(bs['data'],dtype=np.int64)[axis//per]>>((axis%per)*bits))&((1<<bits)-1)) if len(pal)>1 else np.zeros(4096)
            for j,f,slot,b in ids:
                hits=np.flatnonzero(values==j)
                core = b == 'better_ore_geology:core_' + f
                if slot>=0:counts[f]['core' if core else 'margin']+=len(hits)
                for idx in hits[::max(1,len(hits)//4)]:
                    idx=int(idx);pos=(cx+idx%16,int(sec['Y'])*16+idx//256,cz+(idx//16)%16)
                    if slot<0:
                        if f not in clues or dist(pos,spawn)<dist(clues[f],spawn):clues[f]=pos
                        continue
                    near=min(reports[f],key=lambda r:dist(pos,r[0]),default=None);d=dist(pos,near[0]) if near else 10**12
                    if f=='embercrown':kind='shallow_scatter';rank=(dist(pos,spawn),);extra={}
                    elif d<=25:kind='near_adlods_center';rank=(dist(pos,spawn),d);extra={'adlods_center':near[0],'reported_size':near[1]}
                    elif f=='ghostpitch':
                        kind='adlods_body';rank=(dist(pos,spawn),d)
                        extra={'nearest_adlods_center':near[0]} if near else {}
                    elif d>48**2:kind='away_from_adlods';rank=(dist(pos,spawn),);extra={}
                    else:continue
                    key=f,kind;rank=(not core,*rank)
                    if key not in best or rank<best[key][0]:best[key]=(rank,{'pos':pos,'block':b,'slot':slot,**extra})
print(json.dumps({'seed':int(level['WorldGenSettings']['seed']),'spawn':spawn,'full_chunks_with_ore':chunks,'families':{f:{'observed':dict(counts[f]),'surface_sample':clues.get(f),'registered_ev_pairs':pairs[f],'adlods_records':len(reports[f]),**{k:r for (fam,k),(_,r) in best.items() if fam==f}} for f in families}},indent=2))
