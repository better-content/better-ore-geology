"""Build/verify binary host overlays from selected native pixels, never from guessed grey colors."""
from pathlib import Path
import argparse,hashlib,json,io
from PIL import Image, ImageOps
from generate_exposure_models import ROOT,ASSETS,FAMILIES
ART=ROOT/'art/ore-material'; TEX=ASSETS/'textures'; HOST=ROOT/'art/host-textures/minecraft-1.20.1'
p=argparse.ArgumentParser();g=p.add_mutually_exclusive_group(required=True);g.add_argument('--write',action='store_true');g.add_argument('--check',action='store_true');args=p.parse_args()
index=json.loads((ART/'prompt-archive/textures.json').read_text());records=json.loads((ART/'prompt-archive/generations.json').read_text())
for path,record in index.items():
    assert hashlib.sha256((ART/path).read_bytes()).hexdigest()==record['sha256'],path
for generation in records.values():
    for path,digest in [(generation['prompt_file'],generation['prompt_utf8_sha256']),(generation['master_paths'][0],generation['master_sha256'])]+[(r['path'],r['sha256']) for r in generation['reference_images']]:
        assert hashlib.sha256((ART/path).read_bytes()).hexdigest()==digest,path

def emit(path,image=None,source=None):
    dest=TEX/path
    if args.write:
        dest.parent.mkdir(parents=True,exist_ok=True)
        if source:dest.write_bytes(source.read_bytes())
        else:image.save(dest)
    if source:assert dest.read_bytes()==source.read_bytes(),path
    else:
        got=Image.open(dest);assert got.size==image.size and got.mode==image.mode and got.tobytes()==image.tobytes(),path

for path in (ART/'supporting-review-01/textures').rglob('*.png'):emit(path.relative_to(ART/'supporting-review-01/textures'),source=path)
for f in FAMILIES:
    for n in range(3):
        v='v'+str(n+1);base=ART/'review-06'/v
        for kind,role in [('margin','margin'),('solid','core')]:
            src=base/'16x16'/f'{f}_{kind}.png';face=Image.open(src).convert('RGBA');overlay=face.copy()
            if role=='core':
                mask=Image.open(base/'host-masks'/f'{f}.png').convert('L');assert mask.histogram()[255]==26 and mask.histogram()[0]==230
                alpha=ImageOps.invert(mask)
            else:alpha=Image.open(ART/'review-03'/v/'overlays'/f'{f}.png').getchannel('A')
            overlay.putalpha(alpha);emit(f'block/body/overlays/{f}/{role}_{n}.png',overlay)
            for host in ['stone','deepslate','deepslate_top']:
                comp=Image.open(HOST/(host+'.png')).convert('RGBA');comp.alpha_composite(overlay)
                if host=='stone':assert comp.tobytes()==face.tobytes();emit(f'block/body/{f}/{role}_{n}.png',source=src)
                else:emit(f'block/body/deepslate_{f}/{role}_{n}'+('_top' if host.endswith('_top') else '')+'.png',comp)
print('Verified 113 approved textures, master/prompt provenance, 48 EV overlays and native composites (24 cores × 26 host pixels).')
