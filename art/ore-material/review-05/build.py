"""Small native-resolution colour pass on the 20%-stone review, preserving host pixels."""
from PIL import Image, ImageDraw, ImageFont
from pathlib import Path
import json,shutil
root=Path(__file__).resolve().parent; prev=root.parent/'review-04'; ore=root.parent/'review-03';versions=('v1','v2','v3');meta=json.loads((prev/'manifest.json').read_text());names=list(meta['variants']['v1']); notes={}; changed=[]
anchors=[[(2,4),(10,7),(6,12)],[(12,3),(4,8),(10,13)],[(6,2),(12,9),(2,12)]]
for i,v in enumerate(versions):
 a=prev/v/'16x16';b=root/v/'16x16';b.mkdir(exist_ok=True,parents=True);shutil.copytree(prev/v/'host-masks',root/v/'host-masks',dirs_exist_ok=True)
 for p in a.glob('*.png'):shutil.copyfile(p,b/p.name)
 for kind in ('margin','solid'):
  f=f'coal_measures_{kind}.png';img=Image.open(a/f).convert('RGB');mask=(Image.open(ore/v/'overlays/coal_measures.png').getchannel('A') if kind=='margin' else Image.open(prev/v/'host-masks/coal_measures.png'));n=0
  for y in range(16):
   for x in range(16):
    if bool(mask.getpixel((x,y))) != (kind=='margin'):continue
    r,g,blue=img.getpixel((x,y));L=.2126*r+.7152*g+.0722*blue;sheen=6+.19*max(0,L-25);rgb=(L-.68*sheen,L+.18*sheen,L+(.36-.003*max(0,L-38))*sheen);img.putpixel((x,y),tuple(max(0,min(255,round(k))) for k in rgb));n+=1
  assert n==(meta['variants'][v]['coal_measures']['margin_ore_texels'] if kind=='margin' else 205);img.save(b/f)
 # A short two-texel weathered fracture and two isolated pin flecks. Use this variant's existing rust colours.
 f='ironstone_solid.png';im=Image.open(a/f).convert('RGB');mask=Image.open(prev/v/'host-masks/ironstone.png');spots=[];neigh=((1,0),(-1,0),(0,1),(0,-1));
 available={(x,y) for y in range(16) for x in range(16) if not mask.getpixel((x,y))};overlay=Image.open(ore/v/'overlays/ironstone.png');rust=sorted((c[:3] for c in overlay.get_flattened_data() if c[3]),key=lambda c:sum(c));
 for j,(tx,ty) in enumerate(anchors[i]):
  def around(p):return [(p[0]+dx,p[1]+dy) for dx,dy in neigh]
  candidates=[p for p in sorted(available) if p not in spots and any(q in available for q in around(p))];p=min(candidates,key=lambda p: (p[0]-tx)**2+(p[1]-ty)**2+(2 if all(q in available for q in around(p)) else 0));spots.append(p)
  if j==0:spots.append(min((q for q in around(p) if q in available and q not in spots),key=lambda q: abs(sum(im.getpixel(q))-sum(im.getpixel(p)))))
 for p,frac in zip(spots,(.68,.32,.50,.75)):im.putpixel(p,rust[round(frac*(len(rust)-1))]);
 im.save(b/f);notes[v]={'rust_texels':spots,'rust_texels_per_face':len(spots),'core_host_texels':51};assert len(set(spots))==4
 for p in sorted(a.glob('*.png')):
  orig=Image.open(p).convert('RGB');new=Image.open(b/p.name).convert('RGB');diff={k for k,(s,t) in enumerate(zip(orig.get_flattened_data(),new.get_flattened_data())) if s!=t};
  if diff:changed.append((v,p.name));
  if p.stem.endswith('_solid'):
   hm=Image.open(prev/v/'host-masks'/(p.stem[:-6]+'.png'));assert hm.histogram()[255]==51 and not any(hm.get_flattened_data()[k] for k in diff)
  if p.name=='ironstone_solid.png':assert diff=={y*16+x for x,y in spots}
  elif p.name=='coal_measures_margin.png':assert diff=={k for k,h in enumerate(Image.open(ore/v/'overlays/coal_measures.png').getchannel('A').get_flattened_data()) if h}
  elif p.name!='coal_measures_solid.png':assert p.read_bytes()==(b/p.name).read_bytes()
assert len(changed)==9;meta.update({'source':str(prev),'study':'Magnetite with dustings of rust; anthracite blue-green overtones in coal flecks and cores','retouch':notes});(root/'manifest.json').write_text(json.dumps(meta,indent=2)+'\n')
# Keep the same physical size and positions as the previous gallery to compare by eye.
sheet=Image.open(prev/'ore-art-review.png').convert('RGB');d=ImageDraw.Draw(sheet);bg='#101516';d.rectangle((0,0,1775,159),fill=bg)
def txt(x,y,s,size,col,b=False,mono=False):d.text((x,y),s,font=ImageFont.truetype('/usr/share/fonts/truetype/liberation/Liberation'+('Mono' if mono else 'Sans')+('-Bold.ttf' if b else '-Regular.ttf'),size),fill=col)
txt(40,20,'BETTER ORE GEOLOGY     /     MATERIAL STUDIES     05',19,'#e1ae78',True,True);txt(38,51,'Anthracite sheen and rust-flecked magnetite',43,'#edf0e8',True);txt(40,113,'Coal: cool blue-green mineral sheen.   Ironstone: pin flecks of rust in fresh magnetite.   All cores retain 20% vanilla stone.',22,'#a8b8b6');
for i,name in enumerate(names):
 for j,v in enumerate(versions):
  for k,typ in enumerate(('margin','solid')):
   tile=Image.open(root/v/'16x16'/f'{name}_{typ}.png');sheet.paste(tile.resize((112,112),Image.Resampling.NEAREST),(30+i%4*432+53+j*120,168+i//4*404+80+k*157))
d.rectangle((0,971,1775,1023),fill=bg);txt(40,978,'48 TEXTURES   /   3 VARIANTS PER FACE   /   16 × 16 px   /   review only',18,'#a8b8b6',mono=True);sheet.save(root/'ore-art-review.png');print('Verified 9 edited faces, 39 unchanged, 51 untouched host texels in every core.')
