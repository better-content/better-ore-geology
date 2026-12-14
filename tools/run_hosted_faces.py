"""Read real baked atlas faces in a new title-screen-only Forge fixture. Requires prepareExposureLaunch, Java 17 and xvfb-run."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('out', type=Path)
p.add_argument('--subwild', type=Path, help='Also verify all 11 layered molten hosts. Supply the original pack JAR.')
p.add_argument('--installertools', type=Path, help='Forge installertools fat JAR with SRG_TO_MCP (tested: 1.4.4)')
a = p.parse_args()
if bool(a.subwild) != bool(a.installertools):
    p.error('supply both --subwild and --installertools, or neither')
root = Path(__file__).resolve().parents[1]
out = a.out.resolve()
out.mkdir(parents=True, exist_ok=False)
(out/'options.txt').write_text('version:3465\nonboardAccessibility:false\nfullscreen:false\n')
launch = json.loads((root/'build/exposure-launch/client.json').read_text())
cmd = launch['command'][:]
quick = cmd.index('--quickPlayMultiplayer')
del cmd[quick:quick+2]
cmd.insert(1, '-Dgeology.faceReport='+str(out/'report.txt'))
if a.subwild:
    # Production mods use SRG names. Don't inject that JAR directly into a Mojmap dev client.
    mapping, = [s for s in cmd[cmd.index('-cp')+1].split(os.pathsep) if s.endswith('-mapping.zip')]
    (out/'mods').mkdir()
    dest = out/'mods/subwild-mapped.jar'
    with (out/'remap.log').open('w') as log:
        subprocess.run(['java','-jar',a.installertools.resolve(),'--task','SRG_TO_MCP','--input',a.subwild.resolve(),
                        '--mcp',mapping,'--output',dest],check=True,stdout=log,stderr=subprocess.STDOUT,timeout=120)
    (out/'inputs.json').write_text(json.dumps({str(f):hashlib.sha256(Path(f).read_bytes()).hexdigest()
                                               for f in (a.subwild, dest, a.installertools, mapping)},indent=2))
    cmd.insert(1, '-Dgeology.checkLayered=true')
env = dict(os.environ, **launch['environment'], LIBGL_ALWAYS_SOFTWARE='1', ALSOFT_DRIVERS='null')
with (out/'client.log').open('w') as log:
    subprocess.run(['xvfb-run','-a',*cmd], cwd=out, env=env, stdout=log, stderr=subprocess.STDOUT, check=True, timeout=180)
report = (out/'report.txt').read_text()
# Nine families, three cosmetic arrangements, six faces; one additional host-free core set.
faces_per_host = 9 * 3 * 6
if (not report.startswith(f'PASS: {faces_per_host * (6 if a.subwild else 5)} baked faces')
        or f'Layered SubWild faces checked: {faces_per_host * (11 if a.subwild else 0)}.' not in report
        or 'Surface pairs: 315.' not in report):
    raise SystemExit('Incomplete pixel report: '+report)
print(report.strip())
