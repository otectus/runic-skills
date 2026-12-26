#!/usr/bin/env python3
"""Compile native pixel drawings, update the Forge catalogue and render review sheets."""
import argparse
from collections import defaultdict
import hashlib
import json
from pathlib import Path
import re

from PIL import Image, ImageDraw

from powers import parse_registry

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
ASSETS = ROOT / 'src/main/resources/assets/runicskills'
REPORT = ROOT / 'build/reports/icons'
INDEX = HERE / 'catalogue.json'


def rows(path):
    for line in path.read_text(encoding='utf-8').splitlines():
        if line.strip() and not line.startswith('//'):
            yield line.split()


def sources():
    palette = {}
    for keys, *colors in rows(HERE / 'palette.txt'):
        for key, color in zip(keys, colors, strict=True):
            palette[key] = tuple(bytes.fromhex(color)) + (255,)
    sprites = {}
    compositions = {}
    for path in sorted(HERE.glob('*_pixels.txt')):
        for key, drawing in rows(path):
            if key in sprites:
                raise ValueError(f'Duplicate drawing {key}')
            sprites[key] = drawing.split('/')
        group = path.stem.removesuffix('_pixels')
        for key, *layers in rows(HERE / f'{group}_art.txt'):
            name = ('power' if group == 'power' else 'main', key)
            if name in compositions or not layers:
                raise ValueError(f'Invalid composition {name}')
            compositions[name] = layers
    return palette, sprites, compositions


def tile(layers, palette, sprites, size=(16, 16)):
    image = Image.new('RGBA', size)
    w, h = size
    for layer in layers:
        name, _, offset = layer.partition('@')
        name, _, tint = name.partition(':')
        drawing = sprites[name.lstrip('~')]
        width = max(map(len, drawing))
        x, y = map(int, offset.split(',')) if offset else ((w-width)//2, (h-len(drawing))//2)
        colors = dict(palette)
        for pair in filter(None, tint.split(',')):
            old, new = pair.split('=')
            for a, b in zip(old, new, strict=True):
                colors[a] = palette[b]
        points = {}
        for j, line in enumerate(drawing):
            for i, key in enumerate(line):
                if key == '.':
                    continue
                pos = (x + (width-1-i if name.startswith('~') else i), y+j)
                if not (0 <= pos[0] < w and 0 <= pos[1] < h):
                    raise ValueError(f'{layer} outside {size} at {pos}')
                points[pos] = colors[key]
        for a, b in points:
            for u, v in ((a-1,b), (a+1,b), (a,b-1), (a,b+1)):
                if 0 <= u < w and 0 <= v < h:
                    image.putpixel((u,v), palette['#'])
        for pos, color in points.items():
            image.putpixel(pos, color)
    return image


def frames(palette, sprites):
    # The 24px bevels and dimming masks are composited over the 16px art.
    # Keep the nine original alpha stencils, including the 161/255 dimmer.
    path = Path("textures/skill/icons.png")
    atlas = Image.open(ASSETS / path).convert("RGBA")
    for column, family in enumerate(("passive", "perk", "notched")):
        for row, state in enumerate(("iron", "gold", "dim")):
            left, top = column*24, row*24
            box = (left,top,left+24,top+24)
            cell = atlas.crop(box)
            alpha = cell.getchannel("A")
            for y in range(24):
                for x in range(24):
                    if not alpha.getpixel((x,y)):
                        continue
                    if row == 2:
                        key = '#'
                    else:
                        a, b = min(x,23-x), min(y,23-y)
                        lit = x+y < 23
                        ramp = ('ijkl','efgh')[row]
                        key = ramp[3 if lit else 1]
                        if min(a,b) == 0 or (a+b < 3 and column < 2):
                            key = '#'
                        elif max(a,b) in (3, 4):
                            key = ramp[2 if lit else 0]
                    cell.putpixel((x,y),palette[key])
            if state == 'dim' and family == 'perk':
                seal = tile(['tinylock'],palette,sprites,(7,9))
                cell.paste(seal,(14,12),seal)
            cell.putalpha(alpha)
            atlas.paste(cell,box)
            yield path, family+'_'+state, box, cell, atlas


def sheet(items, scale):
    columns = 5 if scale == 8 else 4
    side = max(16, max(icon.width for _, images in items for icon in images))
    tallest = max(icon.height for _, images in items for icon in images)
    width, height = (side*16+48, tallest*8+46) if scale == 8 else (248, max(52, tallest+24))
    canvas = Image.new('RGB', (columns*width, ((len(items)+columns-1)//columns)*height), '#211e22')
    draw = ImageDraw.Draw(canvas)
    for n, (name, pictures) in enumerate(items):
        x, y = n % columns * width, n // columns * height
        draw.text((x+5,y+2), name, fill='#f4deb1')
        for index, icon in enumerate(pictures):
            left = x + 6 + index * (width//2)
            source = ('Before','After')[index] if len(pictures) == 2 else 'Forge'
            top = y + (33 if scale == 8 else 18)
            draw.text((left, top-16 if scale == 8 else top+3), source, fill='#c79f6b')
            left += 0 if scale == 8 else 48
            panel = Image.new('RGB', (icon.width*scale,icon.height*scale), '#625c55')
            big = icon.resize(panel.size, Image.Resampling.NEAREST)
            panel.paste(big, mask=big)
            canvas.paste(panel, (left,top))
    return canvas


def check_registry(entries):
    registry = ROOT / 'src/main/java/com/otectus/runicskills/registry'
    for kind, pattern in [('perk', r'registerPerk\("(\w+)"'),
                          ('passive', r'(?:registerPassive\(|integrated\(\w+, )"(\w+)"'),
                          ('skill', r'SKILLS.register\("(\w+)"'),
                          ('power', None)]:
        if kind == 'power':
            expected = {name for name, tier, school in parse_registry()}
        else:
            java = registry / f'Registry{kind.title()}s.java'
            expected = set(re.findall(pattern, java.read_text(encoding='utf-8')))
        if kind == 'skill':
            expected = {f'{name} / {rank}' for name in expected for rank in range(1, 5)}
        actual = {e['id'] for e in entries if e['kind'] == kind}
        if not expected or actual != expected:
            raise ValueError(f'{kind} registry mismatch: {sorted(actual ^ expected)}')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    parser.add_argument('--sheets', action='store_true')
    parser.add_argument('--old-icons', type=Path, help='original icons directory for retired artwork')
    parser.add_argument('--before', type=Path, help='original textures directory for comparisons')
    args = parser.parse_args()
    palette, sprites, art = sources()
    entries = json.loads(INDEX.read_text(encoding='utf-8'))
    check_registry(entries)
    outputs, seen, shapes = {}, {}, {}
    groups = defaultdict(list)
    for entry in entries:
        path = Path(entry['path'])
        kind = entry['kind']
        key = entry['id'].replace(' / ', '_')
        layers = art.pop(('power' if kind == 'power' else 'main', key))
        icon = tile(layers, palette, sprites)
        digest = hashlib.sha256(icon.tobytes()).hexdigest()
        if digest in seen or not 25 <= icon.getchannel('A').histogram()[255] < 256:
            raise ValueError(f'{path} invalid coverage or duplicate of {seen.get(digest)}')
        shape = icon.getchannel('A').tobytes()
        if shape in shapes:
            raise ValueError(f'{path} repeats silhouette of {shapes[shape]}')
        shapes[shape] = path
        seen[digest] = path
        entry['pixels_sha256'] = digest
        motifs = [re.split('[:@]', s.lstrip('~'))[0] for s in layers]
        entry['concept'] = ' + '.join(name.removeprefix('p_').removeprefix('c_').replace('_', ' ')
                                      for name in motifs)
        if ASSETS / path in outputs:
            raise ValueError(f'Duplicate output {path}')
        outputs[ASSETS / path] = icon
        mirror = ROOT / 'icons' / path.parent.name / path.name
        if kind == 'perk' and mirror.exists():
            outputs[mirror] = icon
        group = path.parent.name if kind == 'perk' else {'power':'powers','passive':'passives','skill':'skills'}.get(kind,'control')
        groups[group].append((entry['id'], path, None, icon))
    # The old art library includes retired, never-packaged sources.
    for stem, *layers in rows(HERE / 'archive_art.txt'):
        path = Path('icons') / f'{stem}.png'
        icon = tile(layers, palette, sprites)
        shape = icon.getchannel('A').tobytes()
        if shape in shapes or ROOT / path in outputs:
            raise ValueError(f'Conflicting archive art {path}: {shapes.get(shape)}')
        shapes[shape] = path
        outputs[ROOT / path] = icon
        groups['archive'].append((stem, path, None, icon))
    regions = list(rows(HERE / 'atlas.tsv'))
    for path, name, left, top, width, height in regions:
        path = Path('textures') / path
        x, y, w, h = map(int, (left, top, width, height))
        icon = tile(art['main',name], palette, sprites, (w,h))
        if path.parent.name == 'skill' or name.startswith(('decrease','increase','mods','passives','sort')):
            # Solid insets sit inside existing opaque button rims.
            base = Image.new('RGBA', (w,h), palette['R' if name != 'ender_hover' else 'I'])
            base.paste(icon, mask=icon)
            icon = base
        if ASSETS / path not in outputs:
            outputs[ASSETS / path] = Image.open(ASSETS / path).convert('RGBA')
        atlas = outputs[ASSETS / path]
        if x < 0 or y < 0 or x+w > atlas.width or y+h > atlas.height:
            raise ValueError(f'{name} outside {path}')
        atlas.paste(icon, (x, y))
        groups['control'].append((f'{path.stem}/{name}', path, (x,y,x+w,y+h), icon))
    if set(art) != {('main', row[1]) for row in regions}:
        raise ValueError(f'Unmatched compositions {list(art)}')
    for path, name, box, icon, atlas in frames(palette, sprites):
        groups['frames'].append((name,path,box,icon))
        outputs[ASSETS / path] = atlas
    drift = []
    for path, image in outputs.items():
        if path.exists():
            with Image.open(path) as old:
                if old.mode == image.mode and old.size == image.size and old.tobytes() == image.tobytes():
                    continue
        drift.append(path)
        if not args.check:
            image.save(path)
    updated = json.dumps(entries, indent=2, ensure_ascii=False) + '\n'
    if updated != INDEX.read_text(encoding='utf-8'):
        drift.append(INDEX)
        if not args.check:
            INDEX.write_text(updated, encoding='utf-8')
    if args.check and drift:
        raise SystemExit(f'Drift in {len(drift)} files: {drift[:5]}')
    if args.sheets:
        REPORT.mkdir(parents=True, exist_ok=True)
        for group, collection in groups.items():
            items, current = [], []
            for name, path, box, icon in collection:
                current.append((name,[icon]))
                baseline = args.old_icons if group == 'archive' else args.before
                if baseline:
                    old = Image.open(baseline / Path(*path.parts[1:])).convert('RGBA')
                    if box:
                        old = old.crop(box)
                    if old.tobytes() == icon.tobytes():
                        raise ValueError(f'Unchanged {path} {name}')
                    items.append((name,[old,icon]))
            for scale in (1,8):
                sheet(items or current, scale).save(REPORT/f'{group}-{scale}x.png')
            if not args.check:
                sheet(current, 1).save(HERE/f'sheet_{group}.png')
    print(f'{len(entries)} icons, {len(outputs)} outputs, {len(drift)} changed')


if __name__ == '__main__':
    main()
