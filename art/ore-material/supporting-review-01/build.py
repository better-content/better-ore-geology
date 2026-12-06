"""Prepare/present 65 supporting texture candidates (no edits to runtime resources)."""
import hashlib,io,json,os,shutil,sys,zipfile
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont,ImageFilter
ROOT=Path(__file__).resolve().parent;SOURCE=Path('/tmp/codex-image-check.c6qlCU/supporting-art-01/masters');APPROVED=ROOT.parent/'review-06';JAR=Path('/home/dev/better-content-modpack/mods/better-ore-geology-0.3.0.jar');NS='assets/better_ore_geology/';T=ROOT/'textures';GL=ROOT/'glyphs';SPECS=json.loads((ROOT/'layout.json').read_text());FAM=list(SPECS)[:8];NN=Image.Resampling.NEAREST;H=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()

def key(rgb):
 r,g,b=rgb[:3];return min(r,b)>105 and min(r,b)>1.6*g+19 and abs(r-b)<92 and max(r,b)>150

def outpath(id): return GL/(id+'.png') if id.startswith('slot_') else T/(id+'.png')
def dims(id):
 if id.startswith('slot_'):return 16,16,18
 if '/small_ore_chunk_' in id:return 8,8,16
 if '/ore_chunk_' in id:return 13,12,16
 if '/crushed_' in id:return 12,8,16
 if id.endswith('_concentrate'):return 11,8,16
 if id.endswith('_chip'):return 9,8,16
 if id.endswith('_bucket'):return 14,14,16
 raise ValueError(id)

def extract(path,cells):
 im=Image.open(path).convert('RGBA');w,h=im.size;assert w>=960 and h>=960,(path,im.size);records=[]
 for i,id in enumerate(cells):
  x=i%2;y=i//2;b=(x*w//2,y*h//2,(x+1)*w//2,(y+1)*h//2);cell=im.crop(b);cw,ch=cell.size;ins=round(min(cw,ch)*.024);cell=cell.crop((ins,ins,cw-ins,ch-ins));cw,ch=cell.size;rgb=cell.convert('RGB');dest=outpath(id);dest.parent.mkdir(exist_ok=True,parents=True)
  if id.startswith('block/'):
   # Surface samples and the oil seep use opaque cropped UVs on actual model geometry.
   crop=None
   for scale in (1,.96,.92,.86,.80,.72,.64,.55):
    s=round(min(cw,ch)*scale);xx=(cw-s)//2;yy=(ch-s)//2;box=(xx,yy,xx+s,yy+s);tile=rgb.resize((16,16),NN,box=box);a=cell.getchannel('A').resize((16,16),NN,box=box)
    if min(a.getextrema())==255 and not any(key(p) for p in tile.get_flattened_data()):crop=box;break
   if crop is None:raise ValueError(f'{id}: missing full-bleed generated tile')
  else:
   # Remove the flat chroma backing, retain hard pixel edges, and sample original RGB only.
   mask=Image.frombytes('L',(cw,ch),bytes(0 if p[3]<128 or key(p) else 255 for p in cell.get_flattened_data())).filter(ImageFilter.MinFilter(3));low=mask.resize((96,96),NN);pts={(k%96,k//96) for k,a in enumerate(low.get_flattened_data()) if a};assert pts,(id,'blank generated sprite');groups=[]
   while pts:
    p=pts.pop();comp=[p];q=[p]
    while q:
     xx,yy=q.pop()
     for dx,dy in ((1,0),(-1,0),(0,1),(0,-1),(1,1),(-1,1),(1,-1),(-1,-1)):
      v=xx+dx,yy+dy
      if v in pts:pts.remove(v);comp.append(v);q.append(v)
    groups.append(comp)
   # Reject fragments from another quadrant's boundary, not detached grains inside the cell.
   valid=[c for c in groups if len(c)>=3 and (max(x for x,y in c)-min(x for x,y in c)>=1) and (max(y for x,y in c)-min(y for x,y in c)>=1) and any(5<=x<=90 and 5<=y<=90 for x,y in c)];assert valid,(id,'no central content')
   pts=[p for c in valid for p in c];xx=[p[0] for p in pts];yy=[p[1] for p in pts];crop=(max(0,int((min(xx)-.5)*cw/96)),max(0,int((min(yy)-.5)*ch/96)),min(cw,round((max(xx)+1.5)*cw/96)),min(ch,round((max(yy)+1.5)*ch/96)))
   if mask.histogram()[255]/(cw*ch)>.88:raise ValueError(f'{id}: not a keyed sprite')
   mw,mh,canvas=dims(id);ww=crop[2]-crop[0];hh=crop[3]-crop[1];scale=min(mw/ww,mh/hh);sz=(max(1,round(ww*scale)),max(1,round(hh*scale)));fg=rgb.resize(sz,NN,box=crop);alpha=mask.resize(sz,NN,box=crop);tile=Image.new('RGBA',(canvas,canvas));tile.paste(fg,((canvas-sz[0])//2,(canvas-sz[1])//2),alpha);assert tile.getchannel('A').histogram()[255]>=8,(id,'unreadably small output')
  tile.save(dest);records.append({'asset':id,'quadrant':i,'source_crop_px':[crop[0]+b[0]+ins,crop[1]+b[1]+ins,crop[2]+b[0]+ins,crop[3]+b[1]+ins],'size':tile.size,'opaque_texels':tile.convert('RGBA').getchannel('A').histogram()[255]})
 return {'original_sha256':H(path),'size':im.size,'cells':records}

def loadjar():
 with zipfile.ZipFile(JAR) as z:
  prefix=NS+'textures/';targets={p[len(prefix):-4] for p in z.namelist() if p.startswith(prefix) and p.endswith('.png') and (p.startswith(prefix+'item/') or p.startswith(prefix+'gui/') or p.startswith(prefix+'block/surface_sample_') or p==prefix+'block/oil_bearing_shale.png')};refs={json.loads(z.read(p)).get('textures',{}).get('layer0','') for p in z.namelist() if p.startswith(NS+'models/item/') and p.endswith('.json')};return targets,refs

def assemble():
 track=ROOT/'generation.json';rows=json.loads(track.read_text()) if track.exists() else {}; (ROOT/'masters').mkdir(exist_ok=True)
 for name,ids in SPECS.items():
  path=ROOT/'masters'/(name+'.png');source=SOURCE/path.name
  if source.exists() and (not path.exists() or H(path)!=H(source)):shutil.copyfile(source,path)
  if path.exists() and (name not in rows or rows[name]['original_sha256']!=H(path) or any(not outpath(i).exists() for i in ids)):
   rows[name]=extract(path,ids);track.write_text(json.dumps(rows,indent=2)+'\n')
 if all(outpath('slot_'+str(i)).exists() for i in range(8)):
  atlas=Image.new('RGBA',(144,18));
  for i in range(8):atlas.paste(Image.open(outpath('slot_'+str(i))),(18*i,0))
  p=outpath('gui/aspect_badges');p.parent.mkdir(exist_ok=True);atlas.save(p)
 return rows

def gallery(directrefs):
 im=Image.new('RGB',(1824,1130),'#101617');d=ImageDraw.Draw(im);fg='#edf0e7';muted='#a9b9b8';gold='#e2af7b';froot='/usr/share/fonts/truetype/liberation/Liberation'
 def text(x,y,s,n=20,color=fg,bold=False,mono=False,anchor=None):d.text((x,y),s,fill=color,font=ImageFont.truetype(froot+('Mono' if mono else 'Sans')+('-Bold.ttf' if bold else '-Regular.ttf'),n),anchor=anchor)
 def tile(id,cx,cy,scale):
  p=outpath(id)
  if p.exists():
   t=Image.open(p).convert('RGBA');t=t.resize((t.width*scale,t.height*scale),NN)
   if id.startswith('item/'):
    # Neutral inventory well makes dark carbon and pale salt readable against the same ground.
    d.rounded_rectangle((cx-39,cy-36,cx+39,cy+36),radius=4,fill='#50595a')
   im.paste(t,(cx-t.width//2,cy-t.height//2),t)
 text(30,15,'BETTER ORE GEOLOGY    /    SUPPORTING ART    01',18,gold,True,True);text(28,45,'From deposit to inventory',40,fg,True);text(30,101,'Approved margin/core pairs are reference swatches. Everything below them is new review art, shown at game resolution enlarged by nearest neighbour.',20,muted)
 for i,f in enumerate(FAM):
  x=216+198*i;d.rounded_rectangle((x,148,x+184,550),radius=10,fill='#1b2324');cx=x+92;text(cx,159,f.replace('_',' ').title(),23,fg,True,anchor='mt')
  for k,kind in enumerate(('margin','solid')):
   t=Image.open(APPROVED/'v1/16x16'/f'{f}_{kind}.png').convert('RGB').resize((32,32),NN);im.paste(t,(cx-35+37*k,195))
  for j,id in enumerate(SPECS[f]):tile(id,cx,270+j*79,4 if j==0 else 5)
 for y,txt in [(197,'BLOCK REFERENCE'),(257,'SAMPLE TILE'),(336,'SMALL CHUNK'),(415,'FULL CHUNK'),(494,'CRUSHED / RINSED')]:text(28,y,txt,17,gold,True,True)
 text(28,570,'Concentrates and salt',29,fg,True);text(348,579,'* Packaged artwork with no direct item-model layer0 reference in the staged JAR.',18,muted)
 cc=sorted([i for ids in SPECS.values() for i in ids if i.endswith('_concentrate')]);
 for i,id in enumerate(cc):
  cx=82+(i%13)*138;y=649+(i//13)*110;tile(id,cx,y,5);label=id.split('/')[1].removesuffix('_concentrate').replace('_',' ').title();text(cx,y+38,label+(' *' if 'better_ore_geology:'+id not in directrefs else ''),16,fg,anchor='mt')
 d.line((28,833,1796,833),fill='#3a4948',width=1);text(28,853,'Gem chips, buckets and seep',27,fg,True);text(958,853,'Aspect badges',27,fg,True);text(1184,862,'Five active slots; three legacy slots retained.',18,muted)
 for i,(id,lab) in enumerate([('item/amethyst_chip','Amethyst chip'),('item/diamond_chip','Diamond chip'),('item/emerald_chip','Emerald chip'),('item/molten_thorium_bucket','Thorium bucket'),('item/molten_titanium_bucket','Titanium bucket'),('block/oil_bearing_shale','Oil-bearing shale')]):
  cx=94+i*151;tile(id,cx,958,5);text(cx,1012,lab,18,fg,anchor='mt')
 for i,name in enumerate(['Power','Legacy 1','Legacy 2','Motion','Endurance','Legacy 5','Renewal','Control']):
  cx=1000+i*105;tile('slot_'+str(i),cx,955,4);text(cx,1012,name,16,muted if 'Legacy' in name else fg,anchor='mt')
 text(30,1080,'65 TEXTURES   /   55 ITEM SPRITES   +   9 BLOCK FACES   +   1 EIGHT-SLOT BADGE ATLAS     •     REVIEW ONLY',18,gold,True,True);im.save(ROOT/'supporting-art-review.png')

def verify(rows,targets):
 actual={str(p.relative_to(T))[:-4] for p in T.rglob('*.png')};assert actual==targets and len(targets)==65,(actual^targets,len(actual));assert set(rows)==set(SPECS) and len(rows)==18
 rawbase=Path('/home/dev/.codex-local/generated_images/01a24862-c059-7e62-9e86-77e837584d9d');rawhash={H(p):p.name for p in rawbase.glob('*.png')};byid={};unique=set();manifest={}
 with zipfile.ZipFile(JAR) as z:
  for id in sorted(actual):
   im=Image.open(outpath(id)).convert('RGBA');old=Image.open(io.BytesIO(z.read(NS+'textures/'+id+'.png'))).convert('RGBA');assert im.size==old.size and im.tobytes()!=old.tobytes();assert im.tobytes() not in unique;unique.add(im.tobytes());col=im.get_flattened_data();assert not any(key(p) for p in col if p[3]),id
   if id.startswith('item/'):assert im.getchannel('A').getextrema()==(0,255); bb=im.getbbox();assert bb and bb[0]>0 and bb[1]>0 and bb[2]<16 and bb[3]<16,(id,bb)
   if id.startswith('block/'):assert im.getchannel('A').getextrema()==(255,255)
   manifest[id]=H(outpath(id))
 for name,r in rows.items():
  assert r['original_sha256'] in rawhash;byid[name]=rawhash[r['original_sha256']]
 assert len(set(byid.values()))==18;assert len({Image.open(outpath('slot_'+str(i))).tobytes() for i in range(8)})==8
 (ROOT/'asset-hashes.json').write_text(json.dumps(manifest,indent=2)+'\n');(ROOT/'codex-source-ids.json').write_text(json.dumps(byid,indent=2)+'\n');print('Verified all 65 source-relative PNG paths and native dimensions; no unchanged or duplicate texture; 18 distinct Codex originals.')
if __name__=='__main__':
 rows=assemble();targets,refs=loadjar();gallery(refs);print('sheets:',len(rows),'of 18');
 if '--verify' in sys.argv:verify(rows,targets)
