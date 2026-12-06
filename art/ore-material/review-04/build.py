"""Preview the 24 reviewed cores with 51/256 vanilla stone texels; don't repaint the ore."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import hashlib,json,random,shutil
ROOT=Path(__file__).resolve().parent; SRC=ROOT.parent/'review-03'
VERS=('v1','v2','v3');FAMILIES=('coal_measures','ironstone','copper_bloom','tin_quartz','brassroot','evaporite_beds','hotstone','black_shale');N=51
hostpath=Path(json.loads((SRC/'v1/manifest.json').read_text())['host']);host=Image.open(hostpath).convert('RGB');assert host.size==(16,16)

def host_mask(shape,seed):
 # Keep the drawn cluster silhouettes, but phase-shift the inclusions so a core isn't a negative of its own margin.
 rng=random.Random(seed);shift=(rng.randrange(3,13),rng.randrange(3,13));occupied={((x+shift[0])%16,(y+shift[1])%16) for y in range(16) for x in range(16) if shape.getpixel((x,y))};points=[(x,y) for y in range(16) for x in range(16)];tie={p:rng.random() for p in points}
 def adjacent(p):
  x,y=p;return sum(((x+dx)%16,(y+dy)%16) in occupied for dx,dy in ((0,1),(1,0),(-1,0),(0,-1)))
 while len(occupied)>N:
  edge=[p for p in points if p in occupied and adjacent(p)<4];occupied.remove(min(edge,key=lambda p:(adjacent(p),tie[p])))
 while len(occupied)<N:
  edge=[p for p in points if p not in occupied and adjacent(p)>0];occupied.add(max(edge,key=lambda p:(adjacent(p),tie[p])))
 m=Image.new('L',(16,16));m.putdata([255 if p in occupied else 0 for p in points]);return m

rows={};seen=set()
for v in VERS:
 out=ROOT/v/'16x16';out.mkdir(parents=True,exist_ok=True);ms=ROOT/v/'host-masks';ms.mkdir(exist_ok=True);src=SRC/v;rows[v]={}
 for name in FAMILIES:
  rim=f'{name}_margin.png';solid=f'{name}_solid.png';shutil.copyfile(src/'16x16'/rim,out/rim);ore=Image.open(src/'16x16'/solid).convert('RGB');alpha=Image.open(src/'overlays'/f'{name}.png').getchannel('A');m=host_mask(alpha,name+v);mix=Image.composite(host,ore,m);mix.save(out/solid);m.save(ms/f'{name}.png');assert mix.size==(16,16) and m.histogram()[255]==N and (out/rim).read_bytes()==(src/'16x16'/rim).read_bytes();assert all(c==(h if flag else o) for c,h,o,flag in zip(mix.get_flattened_data(),host.get_flattened_data(),ore.get_flattened_data(),m.get_flattened_data()));assert mix.tobytes() not in seen;seen.add(mix.tobytes());rows[v][name]={'margin_ore_texels':alpha.histogram()[255],'core_host_texels':N,'core_original_texels':256-N,'original_core_sha256':hashlib.sha256((src/'16x16'/solid).read_bytes()).hexdigest()}
assert len(seen)==24
(ROOT/'manifest.json').write_text(json.dumps({'source':str(SRC),'host':str(hostpath),'host_sha256':hashlib.sha256(hostpath.read_bytes()).hexdigest(),'variants':rows},indent=2)+'\n')

def font(n,b=False,mono=False):return ImageFont.truetype('/usr/share/fonts/truetype/liberation/Liberation'+('Mono' if mono else 'Sans')+('-Bold.ttf' if b else '-Regular.ttf'),n)
bg='#101516';fg='#edf0e8';muted='#a8b8b6';accent='#e1ae78';im=Image.new('RGB',(1776,1024),bg);d=ImageDraw.Draw(im)
def text(x,y,s,size,color=fg,b=False,mono=False):d.text((x,y),s,font=font(size,b,mono),fill=color)
text(40,20,'BETTER ORE GEOLOGY     /     MATERIAL STUDIES     04',19,accent,True,True);text(38,51,'Cores with 20% host stone',43,fg,True);text(40,113,'Margins unchanged above.  Below: the same ore cores with 51 of 256 texels replaced by vanilla stone.',22,muted)
for i,name in enumerate(FAMILIES):
 x=30+i%4*432;y=168+i//4*404;d.rounded_rectangle((x,y,x+418,y+386),radius=12,fill='#1b2324');text(x+16,y+16,f'{i+1:02}',18,accent,True,True);text(x+54,y+9,name.replace('_',' ').title(),29,fg,True);text(x+9,y+127,'RIM',15,accent,True,True);text(x+6,y+285,'CORE',15,accent,True,True)
 for j,v in enumerate(VERS):
  a=x+53+j*120;text(a,y+51,v.upper(),15,muted,True,True)
  for k,typ in enumerate(('margin','solid')):
   tile=Image.open(ROOT/v/'16x16'/f'{name}_{typ}.png');top=y+80+k*157;d.rectangle((a-1,top-1,a+112,top+112),fill='#485454');im.paste(tile.resize((112,112),Image.Resampling.NEAREST),(a,top))
  text(a,y+197,f'{100*rows[v][name]["margin_ore_texels"]/256:.1f}% ore',14,muted,False,True)
text(40,978,'24 ORIGINAL MARGINS   /   24 STONE-BEARING CORES   /   16 × 16 px   /   review only',18,muted,False,True);im.save(ROOT/'ore-art-review.png');print('Verified all 24 margins byte-identical and all 24 cores with 51 host texels + 205 original ore texels.')
