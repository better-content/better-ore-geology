"""Reduce actual two-panel Codex masters; no pixel synthesis, palette swaps, filtering or dithering."""
from pathlib import Path
import hashlib,json
from PIL import Image,ImageDraw,ImageFont,ImageFilter
ROOT=Path(__file__).resolve().parent
NAMES=['coal_measures','ironstone','copper_bloom','tin_quartz','brassroot','evaporite_beds','hotstone','black_shale']
HOST=Path('/home/dev/mod_source/better-ore-geology/art/host-textures/minecraft-1.20.1/stone.png')
NN=Image.Resampling.NEAREST

def keyed(p):
 r,g,b=p[:3];return min(r,b)>95 and min(r,b)>1.55*g+12 and abs(r-b)<115

def reduce_one(src,host):
 im=Image.open(src).convert('RGB');w,h=im.size;assert w>=1024 and h>=512
 half=w//2;side=min(half,h);best=None
 # Discard only the narrow antialiased chroma fringe at source resolution. No changes to RGB.
 left=im.crop((0,0,half,h));alpha=Image.frombytes('L',left.size,bytes(0 if keyed(p) else 255 for p in left.get_flattened_data())).filter(ImageFilter.MinFilter(3))
 # Prefer the full panel; if necessary reframe the generated art slightly to land near 20%.
 # Always sample exactly one original pixel per texel. Never recolour/delete mineral to fit a quota.
 for scale in (1,.985,.96,.93,.88,.82,.74,.66,.60,.55,.50):
  s=int(side*scale)
  for dx in (0,.125,.25,.375,.5,.625,.75,.875,1):
   for dy in (0,.125,.25,.375,.5,.625,.75,.875,1):
    x=round((half-s)*dx);y=round((h-s)*dy);box=(x,y,x+s,y+s);sample=im.resize((16,16),NN,box=box);flags=[a!=0 for a in alpha.resize((16,16),NN,box=box).get_flattened_data()];n=sum(flags)
    # Within +/-2 texels of 1/5, do not distort framing to force a particular count.
    score=max(0,abs(n-51)-2)+6*(1-scale)+.04*(abs(dx-.5)+abs(dy-.5));
    if best is None or score<best[0]:best=(score,box,sample,flags,n)
  if best[0]<.06:break
 _,box,mar,flags,n=best
 # Refine the sampling grid around the best crop, without changing any source colour.
 if abs(n-51)>3:
  bx,by,x1,_=box;s=x1-bx
  for dx in range(-24,25,3):
   for dy in range(-24,25,3):
    x=max(0,min(half-s,bx+dx));y=max(0,min(h-s,by+dy));candidate=(x,y,x+s,y+s);f=[a!=0 for a in alpha.resize((16,16),NN,box=candidate).get_flattened_data()];k=sum(f)
    if abs(k-51)<abs(n-51):box,mar,flags,n=candidate,im.resize((16,16),NN,box=candidate),f,k
 if not 39<=n<=65:raise ValueError(f'{src.stem}: margin contains {n}/256 mineral texels; inspect sheet')
 overlay=Image.new('RGBA',(16,16));overlay.putdata([(*p,255) if on else (0,0,0,0) for p,on in zip(mar.get_flattened_data(),flags)]);margin=host.copy();margin.paste(overlay,mask=overlay.getchannel('A'))
 x=half+(w-half-side)//2;y=(h-side)//2;rbox=(x,y,x+side,y+side);solid=im.resize((16,16),NN,box=rbox)
 if any(keyed(p) for p in solid.get_flattened_data()):raise ValueError(f'{src.stem}: magenta in solid panel; inspect crop')
 name=src.stem;overlay.save(ROOT/f'overlays/{name}.png');margin.save(ROOT/f'16x16/{name}_margin.png');solid.save(ROOT/f'16x16/{name}_solid.png');
 return dict(master=src.name,master_sha256=hashlib.sha256(src.read_bytes()).hexdigest(),size=[w,h],margin_box=box,solid_box=rbox,ore_texels=n,coverage=round(100*n/256,1))

def font(n,b=False,mono=False):return ImageFont.truetype('/usr/share/fonts/truetype/liberation/Liberation'+('Mono' if mono else 'Sans')+('-Bold.ttf' if b else '-Regular.ttf'),n)

def gallery(rows):
 w,h=1536,876;bg='#101516';card='#1b2324';fg='#eff0e7';muted='#a5b5b4';accent='#e1ae78';im=Image.new('RGB',(w,h),bg);d=ImageDraw.Draw(im)
 def txt(x,y,s,sz=19,color=fg,b=False,mono=False):d.text((x,y),s,font=font(sz,b,mono),fill=color)
 txt(40,24,'BETTER ORE GEOLOGY    /    MATERIAL STUDIES     02',19,accent,True,True);txt(38,56,'Eight ores, margin and solid',47,fg,True);txt(40,122,'Left: exposed flecks on vanilla stone.   Right: freshly broken core.   Ironstone and Copper Bloom revised; six families unchanged.',22,muted)
 for i,name in enumerate(NAMES):
  col=i%4;row=i//4;x=32+col*370;y=176+row*322;d.rounded_rectangle((x,y,x+359,y+298),radius=12,fill=card);txt(x+17,y+18,f'{i+1:02}',20,accent,True,True);txt(x+57,y+11,name.replace('_',' ').title(),30,fg,True)
  if name not in rows:
   txt(x+19,y+140,'Awaiting original master…',18,muted);continue
  for j,typ in enumerate(('margin','solid')):
   a=x+16+j*170;b=y+66;tile=Image.open(ROOT/f'16x16/{name}_{typ}.png');d.rectangle((a-1,b-1,a+160,b+160),fill='#53605d');im.paste(tile.resize((160,160),NN),(a,b));txt(a,y+242,typ.upper(),16,muted,True,True)
  rim,core={'ironstone':('rust','Magnetite'), 'copper_bloom':('verdigris','Native copper')}.get(name,('flecks','Full material'))
  txt(x+16,y+265,f'{rows[name]["coverage"]:.1f}% {rim}',17,fg);txt(x+186,y+265,core,17,fg)
 txt(40,833,'REVIEW ONLY     •     1 pair per family     •     no variants     •     no runtime assets replaced',18,muted,False,True)
 im.save(ROOT/'ore-art-review.png')

def main():
 host=Image.open(HOST).convert('RGB');assert host.size==(16,16);rows={}
 for name in NAMES:
  p=ROOT/'masters'/(name+'.png');
  if p.exists():rows[name]=reduce_one(p,host)
 (ROOT/'manifest.json').write_text(json.dumps({'process':'split, square crop, centre-sampled NEAREST, chroma key on margin only; final stone composite','host':str(HOST),'host_sha256':hashlib.sha256(HOST.read_bytes()).hexdigest(),'textures':rows},indent=2)+'\n');gallery(rows);print({k:r['coverage'] for k,r in rows.items()})
if __name__=='__main__':main()
