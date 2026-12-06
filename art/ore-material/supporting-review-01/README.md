# Supporting ore art — first review

Approved for use; see [approval and checksum pin](../APPROVED.md). Approval is not installation or in-game verification. The approved ore body textures in `../review-06/` are references only. The reviewed inventory is the 65 non-deposit PNGs in `better-ore-geology-0.3.0.jar`, not the old deposit renderer's 1,536 faces/overlays or the mod's audio.

## What to review

- `supporting-art-review.png`: eight family columns, products, oil seep, and all eight aspect slots. The small paired square swatches above each family are the already-approved stone margin and core; these 16 reference swatches are not counted among the 65 candidates. Sample tiles are shown flat, not as screenshots of sample models.
- Weathered surface clues, small collectible chips, larger freshly broken chunks, and broad crushed piles carry the approved mineral language across stages. Ore-body shape is not painted as a miniature vein on each item. The 20% margin / 10% host-core ratios refer to placed deposit blocks, not loose mineral items. Rinsed items still share the crushed icon; no recipe, model or registration is changed.
- Copper has a verdigris crust and native copper fracture. Ironstone has a rusty exterior and magnetite-rich fracture. Coal retains blue-green anthracite sheen. Concentrates are finer, more uniform material-specific grains. The ten concentrate sprites without a direct mod-local item-model reference are included and starred, not promoted into registered content.
- Molten metal buckets, gem chips and oil-bearing shale are included. UI badges preserve the atlas slot order; slots 1, 2 and 5 are legacy. A refreshed atlas is not an aspect-system change.

## Files

`textures/{block,item,gui}/` uses the staged JAR's texture-relative names and native dimensions: 9 opaque 16×16 block tiles, 55 transparent 16×16 item sprites, and one transparent 144×18 GUI atlas (eight 18×18 cells). `glyphs/` holds the component cells used to assemble that one atlas. `masters/` holds the unmodified high-resolution Codex outputs, `references/` the inputs, `brief.txt` the shared direction, and `layout.json` the quadrant assignments. `generation.json` records exact crop boxes; `codex-source-ids.json` identifies the real image-generation outputs. The [per-sheet prompt archive](../prompt-archive/README.md#supporting) preserves the exact submitted prompts and reference attachments; [texture lookup](../prompt-archive/textures.json) identifies the source sheet and quadrant or badge-slot range. `asset-hashes.json` fingerprints the native texture candidates.

`build.py --verify` uses Pillow, rebuilds missing outputs from the saved masters, checks paths, dimensions, transparency and uniqueness against the staged JAR and verifies master provenance. Original RGB is sampled by nearest neighbour; item backing is keyed to alpha, bounds are fitted to native inventory scale, and preview enlargement uses nearest neighbour too. No runtime, pack, or existing world edits. A contact sheet is not a client/model/UV integration test.
