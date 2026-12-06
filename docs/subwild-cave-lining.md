# SubWild cave-wall deposit compatibility

SubWild's lining blocks can host the eight ordinary Better Ore Geology deposit families through Excavated Variants (EV). This changes which block represents a deposit, not the ore's placement count or Y range. Keep `Generate SubWild Ores = false` in Better Content. The substrate lookup is global: a shared vanilla material can match outside a SubWild cave too. This is not retrogen. Back up a world before upgrading; do not remove the host definitions from a save containing those block IDs.

`tools/generate_subwild_hosts.py` owns the optional host resource for SubWild 1.0.4. It covers the hot, molten, mossy and wet full lining variants and the vanilla materials used by the cave themes. It excludes farmland, decorations, partial patches and native SubWild ores. The current set is 82 hosts × 8 deposit families (656 pairs). Removing farmland retires eight EV block IDs; back up any save previously opened with the farmland-host build before updating. Ordinary EV stone hosts continue to work; gravel, basalt and blackstone reuse existing IDs and types. A private type pairs the new substrates only with the eight geological deposits. The upstream EV `mod_id` gate is `subwild`.

## Repeat the dedicated-server check

1. Run `python tools/generate_subwild_hosts.py --check` and `./gradlew test stageRuntimeJar`. Use the reobfuscated runtime JAR. Start a disposable Forge 47.4.22 normal Overworld on seed `831274`, using only the geology JAR, SubWild 1.0.4, Excavated Variants 3.0.9 and Dynamic Asset Generator 4.2.2 (and their bundled libraries). Copy the pack's SubWild config and `defaultresources`. Use a new empty world, with no test placements or player edits.
2. After spawn generation, `save-all flush`, `stop`, then `python tools/check_subwild_chunks.py /path/to/world` with `numpy` and `nbtlib` installed. It checks the saved Forge block registry for every pair and counts actual decoded blocks, not section palette membership. The stricter count requires an ore below Y=48 with an air face and a face touching the matching substrate; section-boundary examples may be undercounted.
3. For optional absence, boot without SubWild in a **separate fresh world** and inspect the saved registry. Do not remove mods from the positive-control save.

## Local exact-artifact results (not a friends' playtest)

- Before farmland was excluded, 664 requested pairs registered (83 hosts × 8 families). In 529 full chunks of the ordinary Overworld: 14,134 hosted blocks across 167 pairs; 1,170 exposed alongside the matching substrate across 123 pairs. Seven families were observed exposed. Do not infer that every host occurs on this seed.
- The normal world's bottom is -64, above hotstone's home band (-128 through -72). A second diagnostic world extended the vanilla Overworld dimension and noise settings to min_y=-144 / height=464 without altering the ore's placements. It contained 462 naturally hosted hotstone blocks. None met the air-plus-matching-neighbor check in that sample.
- A third fresh server without SubWild started and saved: no EV `subwild_` block variants or sample optional vanilla terracotta host variant were registered. Dedicated-server checks don't validate client models, shader rendering, or whole-pack compatibility.
