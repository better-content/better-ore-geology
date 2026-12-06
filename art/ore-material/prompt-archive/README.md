# Ore art prompt archive

These are the **verbatim prompts submitted to the image tool**, not the shorter art-direction briefs. The recorded request templates were expanded offline and compared with each completed generation event’s `revisedPrompt`. All 46 matched exactly, with the output matched by PNG SHA-256 rather than generation order. No images were regenerated.

- [Generation records](generations.json): tool, verbatim prompt file and hash, actual reference attachments and their hashes, transparency setting, output/generation IDs, master locations and SHA-256. Paths in JSON are relative to `ore-material-art/`. No seed or backend model version was recorded in the individual image calls.
- [Texture lookup](textures.json): 48 approved deposit faces + 65 approved supporting textures, each mapped to its master prompt(s). The badge atlas uses two sheets. The 42 masters behind those 113 textures are distinct from three superseded masters and the initial capability test, which are preserved below.
- The generative result is the **master**, not necessarily the final pixels. [Review 03](../review-03/README.md) records reduction and crop details; [04](../review-04/build.py), [05](../review-05/build.py) and [06](../review-06/build.py) record the stone masks, coal tint and rust changes. The IRONSTONE rust and COAL anthracite retouches were edits, **not new prompts**. The [supporting art manifest](../supporting-review-01/generation.json) records crops; its [build script](../supporting-review-01/build.py) records reduction and badge assembly.
- **For future ore art:** a master is incomplete without its exact submitted prompt, actual image references, available generation settings/IDs and output checksum. Record a provider-revised prompt separately if it differs. Preserve rejected/superseded generations distinctly; link derived textures and later manual edits rather than inventing a prompt for those edits. A brief or an output ID alone is not sufficient.

## capability-test

[nugget](prompts/capability-test/nugget.txt)

## first-pairs

[black_shale](prompts/first-pairs/black_shale.txt) · [brassroot](prompts/first-pairs/brassroot.txt) · [coal_measures](prompts/first-pairs/coal_measures.txt) · [copper_bloom](prompts/first-pairs/copper_bloom.txt) · [evaporite_beds](prompts/first-pairs/evaporite_beds.txt) · [hotstone](prompts/first-pairs/hotstone.txt) · [ironstone](prompts/first-pairs/ironstone.txt) · [tin_quartz](prompts/first-pairs/tin_quartz.txt)

## shale-revision

[black_shale_revised](prompts/shale-revision/black_shale_revised.txt)

## iron-copper-revision

[copper_bloom](prompts/iron-copper-revision/copper_bloom.txt) · [ironstone](prompts/iron-copper-revision/ironstone.txt)

## triplets

[v2-black_shale](prompts/triplets/v2-black_shale.txt) · [v2-brassroot](prompts/triplets/v2-brassroot.txt) · [v2-coal_measures](prompts/triplets/v2-coal_measures.txt) · [v2-copper_bloom](prompts/triplets/v2-copper_bloom.txt) · [v2-evaporite_beds](prompts/triplets/v2-evaporite_beds.txt) · [v2-hotstone](prompts/triplets/v2-hotstone.txt) · [v2-ironstone](prompts/triplets/v2-ironstone.txt) · [v2-tin_quartz](prompts/triplets/v2-tin_quartz.txt) · [v3-black_shale](prompts/triplets/v3-black_shale.txt) · [v3-brassroot](prompts/triplets/v3-brassroot.txt) · [v3-coal_measures](prompts/triplets/v3-coal_measures.txt) · [v3-copper_bloom](prompts/triplets/v3-copper_bloom.txt) · [v3-evaporite_beds](prompts/triplets/v3-evaporite_beds.txt) · [v3-hotstone](prompts/triplets/v3-hotstone.txt) · [v3-ironstone](prompts/triplets/v3-ironstone.txt) · [v3-tin_quartz](prompts/triplets/v3-tin_quartz.txt)

## supporting

[badges_1](prompts/supporting/badges_1.txt) · [badges_2](prompts/supporting/badges_2.txt) · [black_shale](prompts/supporting/black_shale.txt) · [brassroot](prompts/supporting/brassroot.txt) · [coal_measures](prompts/supporting/coal_measures.txt) · [copper_bloom](prompts/supporting/copper_bloom.txt) · [evaporite_beds](prompts/supporting/evaporite_beds.txt) · [hotstone](prompts/supporting/hotstone.txt) · [ironstone](prompts/supporting/ironstone.txt) · [products_1](prompts/supporting/products_1.txt) · [products_2](prompts/supporting/products_2.txt) · [products_3](prompts/supporting/products_3.txt) · [products_4](prompts/supporting/products_4.txt) · [products_5](prompts/supporting/products_5.txt) · [products_6](prompts/supporting/products_6.txt) · [products_7](prompts/supporting/products_7.txt) · [products_8](prompts/supporting/products_8.txt) · [tin_quartz](prompts/supporting/tin_quartz.txt)
