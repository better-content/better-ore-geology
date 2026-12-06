# Better Ore Geology — material study 02

Only Ironstone and Copper Bloom are revised. Ironstone now contrasts an oxidized rust margin with a magnetite-rich interior; Copper Bloom contrasts a verdigris margin with warm exposed copper. `revision-brief.txt` supersedes those two entries in `brief.txt`. Study 01 is preserved alongside this directory.

Nonshipping art for review. One marginal face and one solid face per existing ore family, with no variants. `ore-art-review.png` shows the **reduced** artwork magnified 10×, not the source art. These are texture candidates, not screenshots or an installed resource pack.

- `masters/`: unmodified Codex image-generation outputs, one high-resolution two-panel sheet per family. Left: mineral flecks on a key colour. Right: full-bleed solid mineral. `brief.txt` records the art direction. The final black shale sheet was requested with denser flecks to retain about one fifth mineral after sampling.
- `16x16/`: 16 final opaque review textures, `*_margin.png` and `*_solid.png`. Margins use the same real Minecraft stone sprite so their coverage and contrast are directly comparable. No host stone is baked into the solid material.
- `overlays/`: the eight transparent 16×16 fleck layers used for the margin composites. Useful for evaluating other hosts without repainting the ore.
- `manifest.json`: hashes of the generated masters and host, source dimensions, exact crop rectangles, and mineral coverage measured from the binary overlay. Coverage is counted before compositing, not estimated visually.
- `reduce.py`: reproducible Pillow pipeline. Chroma-key and trim the narrow source fringe, square-crop, sample each face by nearest neighbour, and composite margins over vanilla stone. No dithering, smoothing, palette quantization or procedurally drawn mineral pixels. The preview enlargement is also nearest neighbour.

Run `/home/dev/mod_source/better-spicy-farmers/.venv/bin/python reduce.py` in this directory to regenerate the review from the preserved masters. The live mod, pack, and worlds were not changed.
