from PIL import Image, ImageDraw, ImageFont
from pathlib import Path
from functools import cache
import json,hashlib,sys
D=Path(__file__).parent
jobs=json.loads((D/'jobs.json').read_text())['jobs']; families=list(dict.fromkeys(j['family'] for j in jobs.values()))
W,H=2884,1280
canvas=Image.new('RGB',(W,H),'#0d1219'); draw=ImageDraw.Draw(canvas)
@cache
def font(size,style):return ImageFont.truetype('/usr/share/fonts/truetype/liberation/Liberation'+style+'.ttf',size)
def label(x,y,s,size=23,c='#dbe4ed',style='Sans-Regular',a='lm'):draw.text((x,y),s,fill=c,font=font(size,style),anchor=a)
def line(x,y,z,v,col='#35404e'):draw.line((x,y,z,v),fill=col,width=2)
NN=Image.Resampling.NEAREST; LZ=Image.Resampling.LANCZOS
ink='#f2f2ef'; orange='#f4c77b'; grey='#aabac9'; aqua='#87d8c6'; dark='#101620'
label(36,54,'Pure ore cores',54,ink,'Sans-Bold');line(447,30,447,79);label(481,57,'9 mineral families     /     3 faces each     /     16 × 16 px     /     no substrate mask',29,grey)
label(W-36,57,'BETTER ORE GEOLOGY    /    ART REVIEW',23,orange,'Mono-Bold','rm')
records=[];digests=set();masters=set()
for k,f in enumerate(families):
 x=34+(k%3)*946;y=110+(k//3)*380
 draw.rounded_rectangle((x,y,x+923,y+361),radius=14,fill='#1b232e',outline='#313f4e',width=2)
 label(x+23,y+37,'%02d'%(k+1),25,orange,'Mono-Bold');label(x+77,y+37,f.replace('_',' ').title(),35,ink,'Sans-Bold')
 # The first sample is a preview of the master; next three are the actual 16x16 pixels.
 independent=f+'_1' in jobs
 label(x+898,y+37,'3 MASTERS' if independent else '1 MASTER  /  MIRROR  /  180°',19,grey,'Mono-Bold','rm')
 for i,offset in enumerate((22,257,477,697)):
  col=x+offset; top=y+74; v=max(0,i-1);orig=v if independent else 0;key=f+'_'+str(orig); src=D/'masters'/(key+'.png');tile=None
  if src.exists():
   data=Image.open(src).convert('RGBA'); w,h=data.size
   assert data.getchannel('A').getextrema()==(255,255),(key,'nonopaque'); data=data.convert('RGB'); masters.add(key)
   side=min(w,h);left=(w-side)//2;up=(h-side)//2;data=data.crop((left,up,left+side,up+side))
   if i==0: tile=data.resize((104,104),LZ).resize((208,208),NN)
   else:
    if independent:
     native=data.resize((16,16),NN);method='center-nearest'
    else:
     native=Image.new('RGB',(16,16));native.putdata([data.getpixel((a*side//16,b*side//16)) for b in range(16) for a in range(16)]);method='point-grid'
     if v==1:native=native.transpose(Image.Transpose.FLIP_LEFT_RIGHT);method+=' / mirror'
     if v==2:native=native.transpose(Image.Transpose.ROTATE_180);method+=' / rotate 180'
    assert all(not (r>170 and b>170 and g<65) for r,g,b in native.get_flattened_data()),key
    digest=hashlib.sha256(native.tobytes()).hexdigest();assert digest not in digests,key;digests.add(digest)
    out=D/'native'/f/f'core_{v}.png'; out.parent.mkdir(exist_ok=True);native.save(out)
    records.append(dict(file=str(out.relative_to(D)),master=src.name,crop=[left,up,side,side],method=method,sha256=hashlib.sha256(out.read_bytes()).hexdigest()))
    tile=native.resize((208,208),NN)
    canvas.paste(native.resize((32,32),NN),(col+41,y+304))
  if tile: canvas.paste(tile,(col,top))
  else:
   draw.rectangle((col,top,col+207,top+207),fill=dark);label(col+104,top+105,'pending',20,grey,'Mono-Regular','mm')
  if i==0:
   label(col+104,y+321,'Master 0',23,orange,'Sans-Bold','mm');line(x+243,top,x+243,top+206)
  else:label(col+85,y+320,'core_'+str(v),21,grey,'Mono-Regular')
label(35,1261,'Left: full-resolution source reduced for display.    Right: final-size textures enlarged 13×, with 2× swatches below.',22,grey)
label(W-35,1261,f'{len(masters)} / 19 MASTERS     {len(records)} / 27 FACES',21,aqua,'Mono-Bold','rm')
canvas.save(D/'review.png',optimize=True);canvas.resize((1442,640),LZ).save(D/'review-small.png')
(D/'faces.json').write_text(json.dumps(records,indent=2));print(f'{len(masters)}/19 masters; {len(records)}/27 unique opaque faces. No host mask or compositing.')
if '--final' in sys.argv:assert len(records)==27 and len(masters)==19
