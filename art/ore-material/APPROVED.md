# Approved ore textures

## Substrate-free cores — Review 09 — approved and integrated

The user approved all 27 [core faces](review-09/faces.json), three for each of nine families. See the [full sheet](review-09/review.png) and [comparison with existing margins](review-09/margin-core-pairs.png). The [generation records](review-09/provenance.json) link the selected artwork to its prompts, references and 19 masters. The new cores use no host mask. `tools/ore_body_art.py` installs them byte-for-byte under `textures/block/body/core_<family>/`. This supersedes earlier **core** selections and their host masks, not the approved margins or supporting items.

## Supporting Review 01 — approved for use

The user clarified that “they’re fantastic” meant **use the supporting textures**. The selected set is all 65 PNGs in `supporting-review-01/textures/`. [Asset checksums](supporting-review-01/asset-hashes.json), verified at approval; SHA-256 of that manifest: `04d79782a745525691b1f0cc1928e3bad60f528bc53ef961119688cea19a3edf`. This selection is separate from the deposit faces; neither selection by itself proves runtime rendering.

**Later Brassroot palette edit:** The six selected Brassroot deposit faces and four supporting sprites now use a cool zinc-gray tint, including the former pink flecks. Mineral silhouettes, transparency, and host masks are unchanged. The linked manifests reflect the retint; the approval-time digest, review sheets, generation prompts, and generation masters describe the original palette.

## Deposit faces — Review 06

The user selected [Review 06](review-06/ore-art-review.png) as the ore texture set: **“these are going to be our textures.”** The selected deliverables are the 48 native 16×16 PNGs in `review-06/v{1,2,3}/16x16/`: three margins and three cores (`*_solid.png`) for each of eight families. Earlier sheets are references, not alternate approved sets.

Margins are host-dominant with mineral flecks; each core has 26 of 256 texels of host stone. Preserve the verdigris margin and fresh copper core, rusty ironstone margin and magnetite core with four rust texels, and subtle anthracite sheen on coal. For alternate hosts, preserve the selected mineral pixels rather than reverting to older overlay colours.

[Checksums of the selected PNGs](review-06/approved-textures.sha256) pin the exact artwork. Verify from `review-06/` with `sha256sum -c approved-textures.sha256`. The [prompt archive](prompt-archive/README.md) is part of the art source: it links each selected face to its exact generation prompt, input references, and master, with later pixel edits recorded separately. This is an art selection, not a record of runtime integration or release.

## Black Shale and Highland Skarn

[Review 07](review-07/README.md) supplies the active Black Shale and Highland Skarn block and inventory art. The earlier Black Shale and Evaporite Beds artwork and its prompt archive document the prior selections.

## Ghostpitch and Embercrown

[Review 08](review-08/README.md) supplies the active Ghostpitch and Embercrown block and inventory art, including uranium and thorium concentrates. The Hotstone art remains in its historical archives. The other seven active body families retain their earlier selections.
