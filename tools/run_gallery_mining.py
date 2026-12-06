"""Time first-contact straight-drift mining for 60 game seconds on a disposable copy of a stopped two-host gallery.
Build prepareExposureLaunch first. Never point this at a player world. The gallery is read only.
"""
import argparse, json, os, shutil, socket, subprocess, sys
from pathlib import Path

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('gallery', type=Path)
p.add_argument('out', type=Path)
p.add_argument('--accept-eula', required=True, action='store_true')
a = p.parse_args()
assert (a.gallery/'locations.json').is_file() and (a.gallery/'boot-1.log').is_file()
a.out.mkdir(parents=True, exist_ok=False)
shutil.copytree(a.gallery/'world', a.out/'world')
shutil.copyfile(a.gallery/'locations.json', a.out/'COPIED-GALLERY.json')
(a.out/'eula.txt').write_text('eula=true\n')
with socket.socket() as s:
    s.bind(('127.0.0.1', 0))
    port = s.getsockname()[1]
(a.out/'server.properties').write_text(f'server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nview-distance=3\n')
launch = json.loads((Path(__file__).resolve().parents[1]/'build/exposure-launch/server.json').read_text())
cmd = [v for v in launch['command'] if not v.startswith('-Dbetter_ore_geology.exposureProbe')]
cmd.insert(1, '-Dgeology.disposableMiningTrial=true')
with (a.out/'server.log').open('w') as log:
    subprocess.run(cmd, cwd=a.out, env=dict(os.environ, **launch['environment']), check=True,
                   stdout=log, stderr=subprocess.STDOUT, timeout=240)
result = json.loads((a.out/'timed-yields.json').read_text())
assert result['ticks'] == 1200 and len(result['trials']) == 16
print(json.dumps(result, indent=2))
