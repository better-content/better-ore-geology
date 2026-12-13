"""Generate a disposable, *controlled* mining gallery with real vanilla /place and ADLODS commands.
Not evidence of natural scheduling or full-pack multiplayer. Never opens an existing world.
Pass the pack's ADLODS config directory, exact mod/dependency jars and an installed Forge server libraries directory.
"""
import argparse,hashlib,json,os,queue,re,shutil,socket,subprocess,threading,time
from pathlib import Path
p=argparse.ArgumentParser(description=__doc__);p.add_argument('out',type=Path);p.add_argument('--libraries',required=True,type=Path);p.add_argument('--args',default='libraries/net/minecraftforge/forge/1.20.1-47.4.22/unix_args.txt');p.add_argument('--config',required=True,type=Path);p.add_argument('--jars',nargs='+',required=True,type=Path);p.add_argument('--accept-eula',required=True,action='store_true');args=p.parse_args()
out=args.out.resolve();out.mkdir(exist_ok=False);(out/'mods').mkdir();(out/'libraries').symlink_to(args.libraries.resolve());shutil.copytree(args.config,out/'config/adlods');hashes={}
for config_name in ('fml.toml','adlods-common.toml','forgeendertech-common.toml'):
    shutil.copyfile(args.config.parent/config_name,out/'config'/config_name)
for jar in args.jars:shutil.copyfile(jar,out/'mods'/jar.name);hashes[jar.name]=hashlib.sha256(jar.read_bytes()).hexdigest()
(out/'inputs.json').write_text(json.dumps(hashes,indent=2));(out/'eula.txt').write_text('eula=true\n')
with socket.socket() as sock:sock.bind(('127.0.0.1',0));port=sock.getsockname()[1]
(out/'server.properties').write_text(f'server-ip=127.0.0.1\nserver-port={port}\nlevel-seed=831274\nonline-mode=false\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\n')
pack=out/'world/datapacks/gallery';tags=pack/'data/better_ore_geology/tags/blocks';tags.mkdir(parents=True);(pack/'pack.mcmeta').write_text(json.dumps({'pack':{'pack_format':15,'description':'Controlled two-host placement test'}}));(tags/'overworld_ore_replaceables.json').write_text('{"values":["#minecraft:stone_ore_replaceables","#minecraft:deepslate_ore_replaceables"]}')
families=['coal_measures','ironstone','copper_bloom','tin_quartz','brassroot','highland_skarn','ghostpitch','black_shale','embercrown']
names={'coal_measures':'coal','ironstone':'iron'}
dimension=pack/'data/minecraft/dimension_type/overworld.json'
dimension.parent.mkdir(parents=True)
dimension.write_text(json.dumps({
    'ambient_light':0.0, 'bed_works':True, 'coordinate_scale':1.0, 'effects':'minecraft:overworld',
    'has_ceiling':False, 'has_raids':True, 'has_skylight':True, 'height':640,
    'infiniburn':'#minecraft:infiniburn_overworld', 'logical_height':640, 'min_y':-128,
    'monster_spawn_block_light_limit':0,
    'monster_spawn_light_level':{'type':'minecraft:uniform','value':{'min_inclusive':0,'max_inclusive':7}},
    'natural':True, 'piglin_safe':False, 'respawn_anchor_works':False, 'ultrawarm':False,
}))
# The pack schedules Skarn through vanilla placement. A disabled, disposable deposit
# gives the ADLODS command a matching fixture for the alternate placement path.
skarn=out/'config/adlods/Deposits/highland_skarn.cfg'
if not skarn.exists():
    template=skarn.with_name('brassroot.cfg').read_text()
    skarn.write_text(template.replace('brassroot','highland_skarn'))
# Only the disposable fixture's altitude and dimension gates are normalized. Keep size, indicators and ore IDs.
for family in families:
    if family in {'ghostpitch','embercrown'}:continue
    name=names.get(family,family)
    cfg=out/f'config/adlods/Deposits/{name}.cfg';s=cfg.read_text();s=re.sub(r'(Altitude\s*\{)[^}]*}',r'\1\n        I:min=0\n        I:max=255\n    }',s);s=re.sub(r'(Dimensions\s*\{.*?S:whiteList <).*?>',r'\1\n            minecraft:overworld\n         >',s,flags=re.S);cfg.write_text(s)
locations=[]
def boot(round):
    proc=subprocess.Popen(['java','-Xms512M','-Xmx3G','-XX:ActiveProcessorCount=4','@'+args.args,'nogui'],cwd=out,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True);lines=queue.Queue()
    def read():
        with (out/f'boot-{round}.log').open('w',buffering=1) as log:
            for l in proc.stdout:log.write(l);lines.put(l)
    t=threading.Thread(target=read,daemon=True);t.start()
    def send(cmd):proc.stdin.write(cmd+'\n');proc.stdin.flush()
    def wait(text,seconds=180):
        end=time.monotonic()+seconds
        while time.monotonic()<end:
            if proc.poll()!=None:raise RuntimeError(f'Exited waiting for {text}')
            try:l=lines.get(timeout=.5)
            except queue.Empty:continue
            if text in l:return
        raise TimeoutError(text)
    try:
        wait('Done (');
        if round==0:
            for i,family in enumerate(families):
                for route,z in [('adlods',16),('ordinary',80)]:
                    if (family,route) in {('ghostpitch','ordinary'),('embercrown','adlods')}:continue
                    x=16+48*i
                    y={'ghostpitch':-96,'embercrown':58}.get(family,192)
                    reach=24 if family=='ghostpitch' else 15
                    send(f'forceload add {x-16} {z-16} {x+15} {z+15}');
                    # fill occurs on the server thread, after the forceload tickets go full.
                    time.sleep(.5)
                    if family in {'ghostpitch','embercrown'}:
                        surface='plains' if family=='ghostpitch' else 'stony_shore'
                        send(f'fill {x-16} 480 {z-16} {x+15} 480 {z+15} minecraft:stone');wait('Successfully filled',25)
                        send(f'fillbiome {x-16} 480 {z-16} {x+15} 480 {z+15} minecraft:{surface}');wait('Biome',25)
                    hosts={'ghostpitch':[(-16,'andesite'),(0,'deepslate')],
                           'embercrown':[(-16,'sandstone'),(0,'stone')]}.get(family,[(-16,'andesite'),(0,'stone')])
                    for dx,rock in hosts:
                        send(f'fill {x+dx} {y-reach} {z-16} {x+dx+15} {y+reach} {z+15} minecraft:{rock}');wait('Successfully filled',25)
                    if route=='adlods':
                        name=names.get(family,family)
                        send(f'lods spawn_deposit_at_pos {name} {x} {y} {z}');wait('Deposit { name: '+name+',',30)
                    else:
                        send(f'place feature better_ore_geology:{family} {x} {y} {z}');wait(f'Placed "better_ore_geology:{family}"',30)
                    locations.append({'family':family,'route':route,'center':[x,y,z],'bounds':[x-16,y-reach,z-16,x+15,y+reach,z+15]})
            (out/'locations.json').write_text(json.dumps(locations,indent=2))
        send('save-all flush');wait('Saved the game');send('stop');assert proc.wait(timeout=90)==0
    finally:
        if proc.poll() is None:
            try:send('stop');proc.wait(timeout=30)
            except (OSError,subprocess.TimeoutExpired):proc.terminate();proc.wait(timeout=30)
        t.join(3)
boot(0);boot(1)
