"""Build the review gallery from v1 (unaltered) and actual V2/V3 Codex masters. No mod writes."""
from pathlib import Path
import hashlib,json,sys,shutil,importlib.util
from PIL import Image,ImageDraw,ImageFilter
root=Path(__file__).resolve().parent;prev=root.parent/'review-02';src=Path('/tmp/codex-image-check.c6qlCU/ore-review-03');spec=importlib.util.spec_from_file_location('ore_reduce',prev/'reduce.py');r=importlib.util.module_from_spec(spec);spec.loader.exec_module(r)
names=r.NAMES; versions=['v1','v2','v3']; nn=Image.Resampling.NEAREST;host=Image.open(r.HOST).convert('RGB');hashfile=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()

def refine_sparse(src,base,name,meta):
 # For an unusually sparse master, search more sampling phases on the existing art.
 # Prefer a large crop, retain original colours, and never duplicate or draw flecks.
 im=Image.open(src).convert('RGB');w,h=im.size;half=w//2;left=im.crop((0,0,half,h));alpha=Image.frombytes('L',left.size,bytes(0 if r.keyed(p) else 255 for p in left.get_flattened_data())).filter(ImageFilter.MinFilter(3));side=min(half,h);best=(abs(51-meta['ore_texels']),None,meta['ore_texels'])
 for pct in range(100,45,-2):
  s=round(side*pct/100);xs=sorted({round((half-s)*i/40) for i in range(41)},key=lambda x:abs(x-(half-s)/2));ys=sorted({round((h-s)*i/40) for i in range(41)},key=lambda y:abs(y-(h-s)/2));
  for x in xs:
   for y in ys:
    b=(x,y,x+s,y+s);n=alpha.resize((16,16),nn,box=b).histogram()[255];err=abs(51-n)
    if err<best[0]:best=(err,b,n)
    if err<=3:break
   if best[0]<=3:break
  if best[0]<=4:break
 _,b,n=best
 if b is not None:
  mask=alpha.resize((16,16),nn,box=b);pixels=im.resize((16,16),nn,box=b);overlay=Image.new('RGBA',(16,16));overlay.paste(pixels.convert('RGBA'),mask=mask);overlay.save(base/'overlays'/f'{name}.png');margin=host.copy();margin.paste(pixels,mask=mask);margin.save(base/'16x16'/f'{name}_margin.png');meta.update(margin_box=b,ore_texels=n,coverage=round(100*n/256,1))
 meta['dense_crop_search']=True

def build():
 out={}
 for v in versions:
  base=root/v; man=base/'manifest.json'; meta=json.loads(man.read_text())['textures'] if man.exists() else {}; r.ROOT=base
  for name in names:
   file=base/'masters'/f'{name}.png'; source=src/v/f'{name}.png'
   if v!='v1' and source.exists() and (not file.exists() or hashfile(source)!=hashfile(file)):shutil.copyfile(source,file)
   if not file.exists():continue
   if v=='v1':
    for sub,f in [('masters',f'{name}.png'),('16x16',f'{name}_margin.png'),('16x16',f'{name}_solid.png'),('overlays',f'{name}.png')]:assert hashfile(base/sub/f)==hashfile(prev/sub/f)
   elif name not in meta or meta[name]['master_sha256']!=hashfile(file):meta[name]=r.reduce_one(file,host)
   if v!='v1' and meta[name]['coverage']<17.6 and not meta[name].get('dense_crop_search'):refine_sparse(file,base,name,meta[name])
   ov=Image.open(base/'overlays'/f'{name}.png');rim=Image.open(base/'16x16'/f'{name}_margin.png');solid=Image.open(base/'16x16'/f'{name}_solid.png');assert all(im.size==(16,16) for im in (ov,rim,solid));mask=ov.getchannel('A');assert sum(bool(a) for a in mask.get_flattened_data())==meta[name]['ore_texels']; expected=host.copy();expected.paste(ov,mask=mask);assert expected.tobytes()==rim.tobytes()
  if v!='v1':man.write_text(json.dumps({'process':'review-02 nearest-neighbour reduction; original colours; chroma-key margin on vanilla stone','host':str(r.HOST),'host_sha256':hashfile(r.HOST),'textures':meta},indent=2)+'\n')
  out[v]=meta
 return out

def gallery(rows):
 bg='#101516';card='#1b2324';fg='#edf0e8';muted='#a8b8b6';accent='#e1ae78';im=Image.new('RGB',(1776,1024),bg);d=ImageDraw.Draw(im)
 def text(x,y,s,size,color=fg,b=False,mono=False):d.text((x,y),s,font=r.font(size,b,mono),fill=color)
 text(40,20,'BETTER ORE GEOLOGY     /     MATERIAL STUDIES     03',19,accent,True,True)
 text(38,51,'Three variants per material',43,fg,True)
 text(40,113,'Within each family: margins above, solid cores below.   V1 is the previous review; V2 and V3 are new generations.',22,muted)
 for i,name in enumerate(names):
  x=30+i%4*432;y=168+i//4*404;d.rounded_rectangle((x,y,x+418,y+386),radius=12,fill=card);text(x+16,y+16,f'{i+1:02}',18,accent,True,True);text(x+54,y+9,name.replace('_',' ').title(),29,fg,True)
  for j,v in enumerate(versions):
   a=x+53+j*120;text(a,y+51,v.upper(),15,muted,True,True)
   if name not in rows[v]:continue
   for k,typ in enumerate(('margin','solid')):
    tile=Image.open(root/v/'16x16'/f'{name}_{typ}.png').convert('RGB');top=y+80+k*157;d.rectangle((a-1,top-1,a+112,top+112),fill='#485454');im.paste(tile.resize((112,112),nn),(a,top));
   text(a,y+198,f'{rows[v][name]["coverage"]:.1f}%',15,muted,False,True)
  text(x+9,y+127,'RIM',15,accent,True,True);text(x+6,y+285,'CORE',15,accent,True,True)
 text(40,978,'48 TEXTURES   /   16 × 16 px   /   vanilla stone margin previews   /   review only — no runtime replacements',18,muted,False,True)
 im.save(root/'ore-art-review.png')

def verify(rows):
 assert all(set(rows[v])==set(names) for v in versions)
 src_ids={hashfile(p):p.name for p in Path('/home/dev/.codex-local/generated_images/01a24862-c059-7e62-9e86-77e837584d9d').glob('*.png')}; allmasters=set(); allt={}
 for v in versions:
  ids={}
  for name in names:
   h=rows[v][name]['master_sha256'];assert h not in allmasters and h in src_ids;allmasters.add(h);ids[name]=src_ids[h]
   for typ in ('margin','solid'):
    p=root/v/'16x16'/f'{name}_{typ}.png';raw=Image.open(p).convert('RGB').tobytes();assert raw not in allt, (v,name,typ,allt.get(raw));allt[raw]=str(p)
  if v!='v1':(root/v/'codex-source-ids.json').write_text(json.dumps(ids,indent=2)+'\n')
 assert len(allmasters)==24 and len(allt)==48;print('Verified 24 distinct Codex masters, 48 distinct 16×16 textures; V1 byte-identical.')
if __name__=='__main__':
 rows=build();gallery(rows);print({v:len(rows[v]) for v in versions});
 if '--verify' in sys.argv:verify(rows)
