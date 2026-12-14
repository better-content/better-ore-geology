# Pure ore cores · review set

Art proofs only. No pack resources, recipes, block registrations or world generation were changed.

- `review.png` shows the first full-resolution master scaled down for each family and three 16×16 texture variants, enlarged without smoothing.
- `native/<family>/core_{0,1,2}.png` are the 27 RGB texture candidates. Every pixel comes from the mineral master. No substrate image or transparency mask was used; the 26-pixel host mask belongs to an older compositing stage, not the original ImageGen instructions.
- `masters/` contains the full-resolution Codex/ImageGen results. Coal Measures, Ironstone, Copper Bloom, Tin Quartz and Brassroot have three independent generations each. As in Reviews 07 and 08, Highland Skarn, Ghostpitch, Embercrown and Black Shale have one each, mirrored horizontally for variant 1 and rotated 180 degrees for variant 2.
- `originals/` contains the archived original two-panel prompt texts from better-ore-geology/art/ore-material. `prompts/` contains the single-panel prompts adapted for this review. The margin and chroma-key layout was removed. Brassroot follows the later zinc-gray palette rather than the historical yellow and Coal Measures retains an anthracite sheen. No post-generation rust or host pixels were added.
- `jobs.json` records the prompt sources and style reference sources. `refs/` contains core-side reference crops, not the margin panels. `provenance.json` records each output, its checksum, prompt and generation ID. It distinguishes reference images attached to the Codex request from those explicitly reported by ImageGen. Not all attachments were explicitly reported by the tool.
- `faces.json` links each texture to a master and reduction method. The first five families use nearest-neighbor center sampling. The other four use their archived point-grid convention, with no seam offset because the new masters have no adjacent chroma-key panel.

To rebuild the sheet and the 16×16 candidates from these masters, run `python -B proof.py --final` with Pillow 13 and Liberation fonts. This does not invoke ImageGen.
