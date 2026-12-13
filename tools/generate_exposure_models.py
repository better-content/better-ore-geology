#!/usr/bin/env python3
"""Native ore bodies: one blockstate per role and arrangement, no per-texel model geometry."""
import argparse,json
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
ASSETS=ROOT/'src/main/resources/assets/better_ore_geology'
FAMILIES=('coal_measures','ironstone','copper_bloom','tin_quartz','brassroot','highland_skarn', 'ghostpitch', 'embercrown', 'black_shale')
FACES=('north','east','south','west','up','down')

def resources(family,host):
    name=('deepslate_' if host=='deepslate' else '')+family
    variants={}
    for slot in range(6):
        role='core' if slot>=3 else 'margin'; n=slot%3
        model=f'{name}_{role}_{n}'; path=f'better_ore_geology:block/body/{name}/{role}_{n}'
        textures={'side':path,'bottom':path+('_top' if host=='deepslate' else ''),'top':path+('_top' if host=='deepslate' else '')}
        yield ASSETS/f'models/block/{model}.json', {'parent':'minecraft:block/cube_bottom_top','textures':textures}
        variants[f'ore_face={slot}']={'model':'better_ore_geology:block/'+model}
    yield ASSETS/f'blockstates/{name}.json', {'variants':variants}
    yield ASSETS/f'models/item/{name}.json', {'parent':variants['ore_face=3']['model']}
    # Explicitly preserve the state of a Silk Touch margin; ordinary core stacks need no NBT.
    block='better_ore_geology:'+name
    core={'condition':'minecraft:block_state_property','block':block,'properties':{'ore_face':{'min':'3'}}}
    silk={'condition':'minecraft:match_tool','predicate':{'enchantments':[{'enchantment':'minecraft:silk_touch','levels':{'min':1}}]}}
    choices=[{'type':'minecraft:item','name':block,'conditions':[core]},
             {'type':'minecraft:item','name':block,'conditions':[silk],'functions':[{'function':'minecraft:copy_state','block':block,'properties':['ore_face']}]},
             {'type':'minecraft:item','name':'better_ore_geology:ore_chunk_'+family}]
    yield ROOT/f'src/main/resources/data/better_ore_geology/loot_tables/blocks/{name}.json',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:alternatives','children':choices}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]}

def main():
    p=argparse.ArgumentParser();g=p.add_mutually_exclusive_group(required=True);g.add_argument('--write',action='store_true');g.add_argument('--check',action='store_true');p.add_argument('--family',choices=FAMILIES);args=p.parse_args();n=0
    for family in ([args.family] if args.family else FAMILIES):
        for host in ('stone','deepslate'):
            for path,data in resources(family,host):
                if args.write:path.write_text(json.dumps(data,indent=2)+'\n')
                elif json.loads(path.read_text())!=data:raise SystemExit('Resource drift: '+str(path))
                n+=1
        path=ROOT/f'src/main/resources/data/better_ore_geology/better_ore_geology/{family}.json'
        definition=json.loads(path.read_text()); expected=json.loads(path.read_text())
        for variant in expected['variants']:
            base='better_ore_geology:block/body/'+variant['block_id']+'/core_0'
            variant['textures']={face:base+('_top' if variant['host']=='deepslate' and face in ('up','down') else '') for face in FACES}
        if args.write:path.write_text(json.dumps(expected,indent=2)+'\n')
        elif definition!=expected:raise SystemExit('Definition drift: '+str(path))
    print(f'{n} ore body models, states, items and loot tables')
if __name__=='__main__':main()
