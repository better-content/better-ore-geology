# Ghostpitch and Embercrown

The three full-resolution PNGs are the original built-in ImageGen outputs. Black Shale and Highland Skarn from Review 07 served as style references for both block masters. The two new block masters informed the inventory master. The exact prompts, image references, tool output IDs, and file hashes are recorded in [provenance](imagegen_provenance.json). Verify the archived inputs and native art with `sha256sum -c approved-inputs.sha256` from this directory.

The block masters are 1774×887. Each left half carries mineral inclusions on a magenta background, and each right half is a continuous mineral face. The 1254×1254 inventory master has Ghostpitch and Embercrown chunks across the top, with uranium and thorium concentrates below. The generator uses the Review 07 point grid at 16×16. The first pixel column of each core master panel picked up magenta from the neighboring margin background. To avoid a purple seam, `reduction.json` moves only the first core sample column eight source pixels inward (X 895 instead of 887). The other 15 columns, masks and original masters are unchanged. The margin and inventory panels retain the Review 07 chroma key.

The native margin overlays contain 81 Ghostpitch mineral texels and 77 Embercrown mineral texels. Each core contains 26 host texels. Ghostpitch uses the archived Review 06 Hotstone v1 host mask, and Embercrown uses the archived Review 06 Evaporite Beds v2 host mask. Variant 0 preserves the archived native stone and deepslate side PNGs. Variants 1 and 2 mirror and rotate the overlay and mask together. Deepslate tops use the vanilla directional top texture. The same overlays feed Excavated Variants.

Small chunks and crushed feeds use point-sampled pieces of the inventory chunks. Rinsed feeds use the crushed sprites. The loose surface sample tiles use five shades based on each point-sampled core and keep the core's fracture or band pattern.

Rebuild and verify from the repository root with Pillow installed.

```sh
python3 -B tools/ore_body_art.py --write
python3 -B tools/ore_body_art.py --check
```
