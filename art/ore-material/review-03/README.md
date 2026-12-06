# Ore material study 03 — three variants

One family has three marginal textures and three solid textures: 8 × 2 × 3 = 48 review textures. V1 is the previously reviewed art **including the revised Ironstone and Copper Bloom pairs**. V2 and V3 are independent Codex image generations using each family's V1 as the visual reference; not rotations, recolourings, or shuffled pixels. No blocks, models, worldgen settings or installed assets are changed.

- `ore-art-review.png` — full sheet. Columns inside each card are V1/V2/V3; the top row is the margin on canonical vanilla stone, the bottom row the solid core. Percentages are actual opaque mineral texels divided by 256.
- `v1/`, `v2/`, `v3/` — each contains `16x16/` (the sixteen final faces), `overlays/` (the eight transparent margin layers for other hosts), `masters/` (the eight high-resolution two-panel originals), `manifest.json` (inputs, crops, checksums and coverage) and `codex-source-ids.json` (original image-generation output IDs).
- `brief.txt` — instructions for the new generations. `build.py` reuses the study 02 nearest-neighbour reducer; source colour is sampled without painting new mineral pixels. Both the master and each 16×16 output are checked for duplicates. V1 is verified against study 02 byte for byte.

These are art candidates, not an installed pack or a test of runtime variant selection.
