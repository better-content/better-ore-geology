"""Build or verify native ore textures from selected art and archived masters."""

import argparse
import hashlib
import json
from pathlib import Path

from PIL import Image, ImageColor, ImageOps

from generate_exposure_models import ASSETS, FAMILIES, ROOT

ART = ROOT / 'art/ore-material'
TEX = ASSETS / 'textures'
HOSTS = ROOT / 'art/host-textures/minecraft-1.20.1'
REVIEW = ART / 'review-07'
RADIOACTIVE_REVIEW = ART / 'review-08'
SUPPORTING = ART / 'supporting-review-01/textures'
REVIEW_ITEMS = {
    REVIEW: ({'black_shale': 'black_shale_chunk', 'highland_skarn': 'skarn_chunk'},
             ('tungsten_concentrate', 'molybdenum_concentrate')),
    RADIOACTIVE_REVIEW: ({'ghostpitch': 'ghostpitch_chunk', 'embercrown': 'embercrown_chunk'},
                         ('uranium_concentrate', 'thorium_concentrate')),
}
REVISED = {family: review for review, (chunks, _) in REVIEW_ITEMS.items() for family in chunks}
HOST_STYLES = ('stone', 'deepslate', 'deepslate_top')
SIZE = 16
TRANSPARENT = (0, 0, 0, 0)
RETIRED_FAMILIES = ('evaporite_beds', 'hotstone')
RETIRED_CONCENTRATE = 'rock_salt_concentrate'
CANONICAL = ROOT / 'src/test/resources/canonical_ore_texture_hashes.json'


def read_json(path):
    return json.loads(path.read_text(encoding='utf-8'))


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def verify_provenance():
    index = read_json(ART / 'prompt-archive/textures.json')
    records = read_json(ART / 'prompt-archive/generations.json')
    for path, record in index.items():
        assert sha256(ART / path) == record['sha256'], path
    for generation in records.values():
        sources = [(generation['prompt_file'], generation['prompt_utf8_sha256']),
                   (generation['master_paths'][0], generation['master_sha256'])]
        sources.extend((r['path'], r['sha256']) for r in generation['reference_images'])
        for path, digest in sources:
            assert sha256(ART / path) == digest, path

    for review in REVIEW_ITEMS:
        for line in (review / 'approved-inputs.sha256').read_text().splitlines():
            digest, path = line.split('  ', 1)
            assert sha256(review / path) == digest, path
    for generation in read_json(REVIEW / 'imagegen_provenance.json')['generations']:
        path = REVIEW / generation['filename']
        assert sha256(path) == generation['sha256'], path
        assert list(Image.open(path).size) == generation['native_dimensions_px'], path
    items = read_json(REVIEW / 'items-provenance.json')
    final = items['final_output']
    assert list(Image.open(REVIEW / final['path']).size) == final['dimensions_px'], final['path']
    for source in [final, *items['references']]:
        path = Path(source['path'])
        if path.is_absolute():
            path = ART / 'prompt-archive/prompts/supporting' / path.name
        else:
            path = REVIEW / path
        assert sha256(path) == source['sha256'], path

    for generation in read_json(RADIOACTIVE_REVIEW / 'imagegen_provenance.json')['generations']:
        for artifact in (generation['output'], generation['prompt'], *generation['references']):
            path = RADIOACTIVE_REVIEW / artifact['path']
            assert sha256(path) == artifact['sha256'], path
        output = generation['output']
        assert list(Image.open(RADIOACTIVE_REVIEW / output['path']).size) == output['dimensions_px']


def emit(dest, write, *, image=None, source=None):
    if write:
        dest.parent.mkdir(parents=True, exist_ok=True)
        if source:
            dest.write_bytes(source.read_bytes())
        elif not dest.exists() or read_pixels(dest) != image.tobytes():
            image.save(dest)
    if source:
        assert dest.read_bytes() == source.read_bytes(), dest
    else:
        assert_pixels(dest, image)


def read_pixels(path):
    with Image.open(path) as image:
        assert image.size == (SIZE, SIZE), path
        return image.convert('RGBA').tobytes()


def assert_pixels(path, expected):
    assert read_pixels(path) == expected.tobytes(), path


def review_tile(master, column, row, rows=1, *, first_column_inset=0):
    """Keep the review's point grid, skipping any recorded panel bleed at its left edge."""
    width, height = master.width // 2, master.height // rows
    assert 0 <= first_column_inset < width // SIZE
    tile = Image.new('RGBA', (SIZE, SIZE))
    tile.putdata([
        master.getpixel((column * width + max(first_column_inset, x * width // SIZE),
                         row * height + y * height // SIZE))
        for y in range(SIZE) for x in range(SIZE)
    ])
    return tile


def key_magenta(tile):
    keyed = []
    for y in range(SIZE):
        for x in range(SIZE):
            r, g, b, a = tile.getpixel((x, y))
            chroma_key = r > 125 and b > 125 and min(r, b) > g * 1.5 + 20
            keyed.append(TRANSPARENT if chroma_key else (r, g, b, a))
    tile.putdata(keyed)
    return tile


def revised_overlays(family):
    review = REVISED[family]
    master = Image.open(review / f'{family}.png').convert('RGBA')
    assert master.width == 2 * master.height, family
    margin = key_magenta(review_tile(master, 0, 0))
    reduction = read_json(review / 'reduction.json')[family]
    assert margin.getchannel('A').histogram()[255] == reduction['mineral_texels_margin'], family

    core = review_tile(master, 1, 0, first_column_inset=reduction.get('core_first_column_inset_px', 0))
    host_mask = Image.open(review / 'host-masks' / f'{family}.png').convert('L')
    core.putalpha(ImageOps.invert(host_mask))
    return {'margin': margin, 'core': core}


def archived_overlay(family, role, variant):
    version = f'v{variant + 1}'
    base = ART / 'review-06' / version
    kind = 'solid' if role == 'core' else 'margin'
    source = base / '16x16' / f'{family}_{kind}.png'
    overlay = Image.open(source).convert('RGBA')
    if role == 'core':
        alpha = ImageOps.invert(Image.open(base / 'host-masks' / f'{family}.png').convert('L'))
    else:
        alpha = Image.open(ART / 'review-03' / version / 'overlays' / f'{family}.png').getchannel('A')
    overlay.putalpha(alpha)
    return overlay, source


def body_textures(write):
    hosts = {style: Image.open(HOSTS / f'{style}.png').convert('RGBA') for style in HOST_STYLES}
    hashes = {}
    for family in FAMILIES:
        if family in REVISED:
            revised = revised_overlays(family)
        hashes[family] = {}
        for role in ('margin', 'core'):
            silhouettes = set()
            for variant, transform in enumerate((None, Image.Transpose.FLIP_LEFT_RIGHT,
                                                  Image.Transpose.ROTATE_180)):
                if family in REVISED:
                    overlay = revised[role] if transform is None else revised[role].transpose(transform)
                    stone_source = None
                else:
                    overlay, stone_source = archived_overlay(family, role, variant)

                alpha = overlay.getchannel('A')
                transparent, opaque = alpha.histogram()[0], alpha.histogram()[255]
                assert transparent + opaque == SIZE * SIZE, (family, role, variant)
                if role == 'core':
                    assert transparent == 26, (family, variant)
                assert alpha.tobytes() not in silhouettes, (family, role, variant)
                silhouettes.add(alpha.tobytes())
                slot = f'{role}_{variant}'
                emit(TEX / f'block/body/overlays/{family}/{slot}.png', write, image=overlay)
                for host, base in hosts.items():
                    composite = base.copy()
                    composite.alpha_composite(overlay)
                    family_dir = family if host == 'stone' else f'deepslate_{family}'
                    suffix = '_top' if host == 'deepslate_top' else ''
                    dest = TEX / f'block/body/{family_dir}/{slot}{suffix}.png'
                    source = stone_source if host == 'stone' else None
                    if family in REVISED and variant == 0 and host != 'deepslate_top':
                        source = REVISED[family] / f'native/{family}_{host}_{role}.png'
                    if source:
                        assert_pixels(source, composite)
                    emit(dest, write, image=composite, source=source)
                    key = f'{host.removesuffix("_top")}_{slot}{suffix}'
                    hashes[family][key] = sha256(dest)
    if write:
        CANONICAL.write_text(json.dumps(hashes, indent=2) + '\n')
    else:
        assert read_json(CANONICAL) == hashes, CANONICAL


def chip_sprite(chunk, size):
    return chunk.crop(chunk.getbbox()).resize(size, Image.Resampling.NEAREST)


def supporting_textures(write):
    replaced_families = (*REVISED, *RETIRED_FAMILIES)
    revised_concentrates = {name for _, concentrates in REVIEW_ITEMS.values() for name in concentrates}
    for path in SUPPORTING.rglob('*.png'):
        if (path.stem == RETIRED_CONCENTRATE or path.stem in revised_concentrates
                or path.stem.endswith(replaced_families)):
            continue
        emit(TEX / path.relative_to(SUPPORTING), write, source=path)

    for review, (chunks, concentrates) in REVIEW_ITEMS.items():
        reviewed_inventory(review, chunks, concentrates, write)

    bucket = Image.open(SUPPORTING / 'item/molten_titanium_bucket.png').convert('RGBA')
    # Tint the exposed metal inside the rim to match the slate-blue fluid.
    for y, left, right in ((3, 6, 10), (4, 3, 13), (5, 4, 12)):
        for x in range(left, right):
            r, g, b, a = bucket.getpixel((x, y))
            bucket.putpixel((x, y), (r * 4 // 5, g * 9 // 10, b, a))
    emit(TEX / 'item/molten_molybdenum_bucket.png', write, image=bucket)


def reviewed_inventory(review, chunks, concentrates, write):
    master = Image.open(review / 'items.png').convert('RGBA')
    assert master.width == master.height and master.width % 2 == 0, review
    sprites = {name: key_magenta(review_tile(master, index % 2, index // 2, rows=2))
               for index, name in enumerate((*chunks.values(), *concentrates))}
    palettes = read_json(ROOT / 'tools/ore_art_manifest.json')
    sample_patterns = read_json(ROOT / 'tools/surface_sample_art.json')
    concentrate_palettes = read_json(ROOT / 'tools/concentrate_art_manifest.json')
    for family, art in chunks.items():
        chunk = sprites[art]
        source = review / f'native/{art}.png'
        assert_pixels(source, chunk)
        emit(TEX / f'item/ore_chunk_{family}.png', write, source=source)

        small = Image.new('RGBA', (SIZE, SIZE))
        small.alpha_composite(chip_sprite(chunk, (7, 6)), (5, 7))
        emit(TEX / f'item/small_ore_chunk_{family}.png', write, image=small)

        crushed = Image.new('RGBA', (SIZE, SIZE))
        crushed.alpha_composite(chip_sprite(chunk, (5, 4)), (6, 6))
        crushed.alpha_composite(chip_sprite(chunk, (4, 4)).transpose(Image.Transpose.FLIP_LEFT_RIGHT), (3, 9))
        crushed.alpha_composite(chip_sprite(chunk, (3, 3)), (10, 10))
        emit(TEX / f'item/crushed_{family}.png', write, image=crushed)

        colors = [ImageColor.getcolor(color, 'RGBA') for color in palettes[family]['palette']]
        pattern = sample_patterns[family]
        assert len(pattern) == SIZE and all(len(row) == SIZE for row in pattern), family
        assert set(''.join(pattern)) == set(map(str, range(len(colors)))), family
        sample = Image.new('RGBA', (SIZE, SIZE))
        sample.putdata([colors[int(cell)] for row in pattern for cell in row])
        path = f'block/surface_sample_{family}.png'
        source = review / 'textures' / path
        emit(source, write, image=sample)
        emit(TEX / path, write, source=source)

    for name in concentrates:
        source = review / f'native/{name}.png'
        sprite = sprites[name]
        assert_pixels(source, sprite)
        palette = concentrate_palettes[name.removesuffix('_concentrate')]['palette']
        reviewed_colors = {pixel for _, pixel in sprite.getcolors(SIZE * SIZE) if pixel[3]}
        assert all(ImageColor.getcolor(color, 'RGBA') in reviewed_colors for color in palette), name
        emit(TEX / f'item/{name}.png', write, source=source)


def retired_textures():
    return [p for p in TEX.rglob('*.png')
            if p.stem == RETIRED_CONCENTRATE
            or any(part.removesuffix('.png').endswith(RETIRED_FAMILIES)
                   for part in p.relative_to(TEX).parts)]


def verify_runtime_inventory():
    assert not (retired := retired_textures()), retired
    body = TEX / 'block/body'
    expected = {
        body / folder / f'{role}_{variant}{suffix}.png'
        for family in FAMILIES
        for folder, suffix in ((family, ''), (f'deepslate_{family}', ''),
                               (f'deepslate_{family}', '_top'), (f'overlays/{family}', ''))
        for variant in range(3) for role in ('margin', 'core')
    }
    assert set(body.rglob('*.png')) == expected, 'unexpected body texture inventory'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument('--write', action='store_true', help='rebuild selected native art')
    mode.add_argument('--check', action='store_true', help='verify runtime art and source provenance')
    args = parser.parse_args()
    assert REVISED.keys() <= set(FAMILIES) and not set(RETIRED_FAMILIES).intersection(FAMILIES), FAMILIES
    verify_provenance()
    body_textures(args.write)
    supporting_textures(args.write)
    if args.write:
        for path in retired_textures():
            path.unlink()
    verify_runtime_inventory()
    print(f'Verified master/prompt provenance, supporting art, {len(FAMILIES) * 6} EV overlays '
          f'and {len(FAMILIES) * 3} cores with 26 host pixels each.')


if __name__ == '__main__':
    main()
