"""Review 06: shrink existing stone inclusions, keeping previously exposed mineral art untouched."""
from pathlib import Path
import json, random, shutil
from PIL import Image, ImageDraw, ImageFont
root=Path(__file__).resolve().parent;prev=root.parent/'review-05';bare=root.parent/'review-03';meta=json.loads((prev/'manifest.json').read_text());host=Image.open(meta['host']).convert('RGB');versions=('v1','v2','v3');names=list(meta['variants']['v1']);sheet=Image.open(prev/'ore-art-review.png').convert('RGB')
def anthracite(rgb):
 r,g,b=rgb;L=.2126*r+.7152*g+.0722*b;s=6+.19*max(0,L-25);return tuple(max(0,min(255,round(k))) for k in (L-.68*s,L+.18*s,L+(.36-.003*max(0,L-38))*s))
def smaller(coords,seed):
 rng=random.Random(seed);rank={p:rng.random() for p in sorted(coords)};neighbors=lambda p:{((p[0]+dx)%16,(p[1]+dy)%16) for dx,dy in ((0,1),(0,-1),(1,0),(-1,0))};todo=set(coords);groups=[]
 while todo:
  group={min(todo)};front=group.copy()
  while front:front=set().union(*(neighbors(p) for p in front)) & (todo-group);group.update(front)
  groups.append(group);todo-=group
 sizes=[len(g)*26//51 for g in groups];order=sorted(range(len(groups)),key=lambda i:(len(groups[i])*26%51,rank[min(groups[i])]),reverse=True)
 for i in order[:26-sum(sizes)]:sizes[i]+=1
 keep=set()
 for g,n in zip(groups,sizes):
  k=set()
  while len(k)<n:
   p=max(g-k,key=lambda p:(len(neighbors(p)&k),len(neighbors(p)&g),rank[p]));k.add(p)
  keep|=k
 assert len(keep)==26 and keep<=coords;return keep
for j,v in enumerate(versions):
 out=root/v/'16x16';ms=root/v/'host-masks';out.mkdir(parents=True,exist_ok=True);ms.mkdir(exist_ok=True)
 for i,name in enumerate(names):
  f=f'{name}_solid.png';rim=f'{name}_margin.png';shutil.copyfile(prev/v/'16x16'/rim,out/rim);assert (out/rim).read_bytes()==(prev/v/'16x16'/rim).read_bytes();old=Image.open(prev/v/'16x16'/f).convert('RGB');m=Image.open(prev/v/'host-masks'/f'{name}.png');original=Image.open(bare/v/'16x16'/f).convert('RGB');new=old.copy();coords={(x,y) for y in range(16) for x in range(16) if m.getpixel((x,y))};assert len(coords)==51;keep=smaller(coords,v+name);mask=Image.new('L',(16,16))
  for p in keep:mask.putpixel(p,255);assert new.getpixel(p)==host.getpixel(p)
  for p in coords-keep:
   rgb=original.getpixel(p);new.putpixel(p,anthracite(rgb) if name=='coal_measures' else rgb)
  if name=='ironstone':assert all(tuple(p) not in coords and new.getpixel(tuple(p))==old.getpixel(tuple(p)) for p in meta['retouch'][v]['rust_texels'])
  if name=='coal_measures':assert all(new.getpixel((x,y))==anthracite(original.getpixel((x,y))) for y in range(16) for x in range(16) if (x,y) not in keep)
  assert mask.histogram()[255]==26;mask.save(ms/f'{name}.png');new.save(out/f);sheet.paste(new.resize((112,112),Image.Resampling.NEAREST),(30+i%4*432+53+j*120,168+i//4*404+237));meta['variants'][v][name].update(core_host_texels=26,core_original_texels=230)
 meta['retouch'][v]['core_host_texels']=26
meta.update(source=str(prev),study='10% host cores — shrink existing stone patches, retain rust flecks and anthracite');(root/'manifest.json').write_text(json.dumps(meta,indent=2)+'\n');draw=ImageDraw.Draw(sheet);draw.rectangle((0,0,1775,159),fill='#101516');
def text(x,y,s,n,col,face):draw.text((x,y),s,font=ImageFont.truetype('/usr/share/fonts/truetype/liberation/Liberation'+face+'.ttf',n),fill=col)
text(40,20,'BETTER ORE GEOLOGY     /     MATERIAL STUDIES     06',19,'#e1ae78','Mono-Bold');text(38,51,'Cores with 10% host stone',43,'#edf0e8','Sans-Bold');text(40,113,'Same margins above.  Below: 26 stone texels per core, with the anthracite sheen and magnetite rust flecks intact.',22,'#a8b8b6','Sans-Regular');sheet.save(root/'ore-art-review.png');print('Verified 24 cores at 26/256 and 24 unchanged margins.')
