# Black Shale and Highland Skarn

[Approved review](ore-art-review.png) and [block review](review.png) are the original sheets from the December 12 art commission. [Approved input checksums](approved-inputs.sha256) cover both sheets, the native PNGs, the full-resolution masters, the original commission briefs and provenance records, and the two binary core masks. The provenance JSON retains the exact generation prompts, references, output IDs and checksums. Its original style references are in [Review 02](../review-02/masters), and the inventory prompt reference is in the [prompt archive](../prompt-archive/prompts/supporting/black_shale.txt).

Rebuild or check the selected runtime textures from the repository root with Pillow installed.

```sh
python3 -B tools/ore_body_art.py --write
python3 -B tools/ore_body_art.py --check
```

The generator repeats the review's top-left point sampling and chroma key on the original masters. Variant 0 uses the approved PNG bytes for the stone and deepslate side faces. Variants 1 and 2 mirror and rotate the mineral texels and masks before compositing them onto their host. Each core mask is the 26-texel layout used in the approved review. The deepslate end faces use the vanilla directional top texture.

The selected chunks and concentrates use the original 16×16 PNGs. Small chunks are point-sampled from the approved chunk silhouette. Crushed feeds use smaller pieces of the same silhouette and share their icons with rinsed feeds. The loose surface sample tiles use colors and patterns drawn from the approved cores and margin flecks. The molybdenum bucket uses the existing bucket silhouette with a slate-blue liquid surface.
