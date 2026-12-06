"""Diagram of actual saved gallery cells, not a Minecraft screenshot. Requires nbtlib and Pillow."""
import json,subprocess,sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

gallery=Path(sys.argv[1]);out=Path(sys.argv[2]);rows=json.loads((gallery/'locations.json').read_text());families=list(dict.fromkeys(r['family'] for r in rows));im=Image.new('RGB',(1040,1180),'#11171b');d=ImageDraw.Draw(im)
def text(x,y,msg,size,color):
    font=ImageFont.load_default(size=size);d.text((x,y),msg,font=font,fill=color)
text(22,11,'Ore geology  /  saved-world cutaways',31,'#eef3f3');text(22,57,'All other rock omitted. Gray = margin, gold = core. Each pair keeps the same zoom and viewing angle.',16,'#c2d4d7');text(205,97,'Ordinary',20,'#eef3f3');text(580,97,'ADLODS',20,'#eef3f3')
for r in rows:
    data=json.loads(subprocess.check_output([sys.executable,Path(__file__).with_name('inspect_body_save.py'),'--allow-thin','--cells',gallery/'world',r['family'],*map(str,r['bounds'])]));cells=data['cells'];cy=145+families.index(r['family'])*128
    ordinary=r['route']=='ordinary';cx=203 if ordinary else 585;ox,oy,oz=r['center'];cells=[(x-ox,y-oy,z-oz,s) for x,y,z,s in cells];coords={(x,y,z) for x,y,z,_ in cells};cut=sorted(x+z for x,y,z,s in cells if s>=3);plane=cut[len(cut)//2] if cut else 0
    if ordinary:text(20,cy+27,r['family'].replace('_',' ').title(),18,'#e0e8e9')
    def project(x,y,z):return (x-z,(x+z)*.50-y*1.10)
    points=[project(x,y,z) for x,y,z,_ in cells];xs,ys=zip(*points);scale=min(8,142/(max(xs)-min(xs)+3),93/(max(ys)-min(ys)+3));
    for half in (False,True):
        clipped=[p for p in cells if not half or p[0]+p[2]<=plane];occupied={v[:3] for v in clipped};left=cx+(170 if half else 0)
        def screen(x,y,z):
            a,b=project(x,y,z);return (left+76+scale*(a-(min(xs)+max(xs))/2),cy+52+scale*(b-(min(ys)+max(ys))/2))
        for x,y,z,slot in sorted(clipped,key=lambda p:sum(p[:3])):
            shades=('#858f95','#525c63','#65737a') if slot<3 else ('#ffcf6e','#bf7831','#de9b43');faces=[((0,1,0),[(0,1,0),(1,1,0),(1,1,1),(0,1,1)]),((0,0,1),[(0,1,1),(1,1,1),(1,0,1),(0,0,1)]),((1,0,0),[(1,1,0),(1,0,0),(1,0,1),(1,1,1)])]
            for ((dx,dy,dz),corners),tint in zip(faces,shades):
                if (x+dx,y+dy,z+dz) not in occupied:d.polygon([screen(x+a,y+b,z+c) for a,b,c in corners],fill=tint)
        text(left+5,cy+98,'cut to interior' if half else f'{len(cells)} blocks',12,'#aebfc4')
im.save(out)
