# Local verification

Use Java 17 and the repository wrapper. The deterministic and resource verification lane is:

```sh
# The art verifier needs Pillow. Omit -PartPython if python3 already has it.
TMPDIR="$HOME/.tmp" ./gradlew verifyFull --max-workers=2 -PartPython=/path/to/venv/bin/python
```

The selected pixels and exact prompts are in `art/ore-material/` (see `APPROVED.md` and `prompt-archive/`). Regenerate native composites, EV overlays and supporting items with `python -B tools/ore_body_art.py --write` in a Pillow environment. Regenerate role blockstates, inventory models and loot with `python3 -B tools/generate_exposure_models.py --write`. Neither generator should change a master. `generate_resources.py --surface-sample-art-only` refreshes the selected mineral-only tiles and model bindings without changing sample geometry. Do not regenerate the retired 12-slot textures over these assets.

For the two-route gallery, `tools/run_body_gallery.py --help` describes the disposable server inputs. Include the pack's ModernFix JAR: without its NightConfig fixes an isolated server can race an ADLODS config reload during startup. The two rows at Y=192 are command-generated, with controlled host rock and altitude, **not** natural finds. After shutdown run `tools/inspect_body_save.py` on each `locations.json` bounding box (Python with nbtlib). `--allow-thin` accepts a genuinely shell-only body only when every position still agrees with the six-neighbor oracle. On a stopped natural pack save, `tools/find_playtest_bodies.py WORLD` lists real packed ore states and their proximity to ADLODS generation records. Neither script writes to the save. `python tools/run_gallery_mining.py GALLERY NEW_FIXTURE --accept-eula` copies the entire stopped gallery and mines only that copy. It runs 16 parallel, 1,200-tick first-contact iron-pick trials, waits for entity-ticking chunks before timing, and counts actual item entities along a fixed two-block-high drift. Compare those rates with the full-discovery ore counts; neither includes time spent looking for a discovery. They are not a human playtest or a balance target.

`HostedFaceProbe` is client-test-only. Run `./gradlew prepareExposureLaunch`, then `python tools/run_hosted_faces.py NEW_FIXTURE`. It reads every base-mip pixel of all 1,296 baked faces on stone, deepslate, andesite and granite. One quad per face and exactly 26 substrate pixels per core are required. For the layered-host regression, add `--subwild /path/to/subwild-1.0.4-1.20.1.jar --installertools /path/to/installertools-1.4.4-fatjar.jar`. Forge remaps that pack JAR **only in the disposable fixture**; the probe then compares 3,564 additional layered faces on all three animation frames against their actual SubWild substrate and approved overlay. Both checks run at the title screen without opening a world. They are not shader or full-pack multiplayer tests.

The separate native surface-sample and deposit-boundary GameTests are available with:

```sh
TMPDIR="$HOME/.tmp" ./gradlew runGameTestServer --max-workers=2
```

`verifyFull` includes `verifyFast` and the repository's resource, texture, exposure, optional-data, and worldgen-generator checks. It does not depend on `runGameTestServer`. The latter uses a nonshipping fixture in a fresh `build/gametest/<UUID>` directory and checks its native log for four completed required tests. Synthetic regions exercise Ghostpitch’s deep ceiling beneath oceans, rivers and beaches, Embercrown’s shallow band and sediment hosts in plains, and placement across biome boundaries. These fixtures do not test ADLODS scheduling. The skarn test builds a stone target crossing Y 120, checks actual positions against the strict floor, caps an oversized budget, and rejects echo, low origin and Nether placement. The surface-sample test invokes the registered sample block's `use` method, checking denied collection, dry and waterlogged replacement, a matching dropped chunk, inventory preservation, sampled-family event, and unchanged loaded-chunk count. It does not establish natural deposit generation or client presentation. These are available owner commands; this note records no execution result.
