# Runic icon source and validation

The Forge catalogue includes 549 perks, 41 passives, four ranks of ten skills,
115 Powers, the Powers control, the movement slow effect and the leveling book.
Each standalone image is 16×16 RGBA. The skill rank filenames keep the original
0, 8, 16 and 24 suffixes. The game selects them relative to the local skill cap.

## Authoring

Edit the native drawings in `main_pixels.txt`, `craft_pixels.txt` and
`power_pixels.txt`. Each line gives a name and slash-separated rows. A dot
skips a pixel, `#` denotes ink and `palette.txt` defines the material ramps
from dark to light. The compiler outlines each layer on its four cardinal sides.

The matching `*_art.txt` files list the layers for each ID from back to front.
For example, `~knife:ijkl=efgh@1,2` mirrors the knife, maps steel to brass and
positions the first row at x=1, y=2. Omit the position to center the drawing.
Use `atlas.tsv` for existing sprite rectangles, keeping the original UV bounds.
The frame compiler uses the existing alpha stencils in `skill/icons.png`.

The PNGs in `src/main/resources/assets/runicskills/textures/` and matching
perk copies under `icons/` are checked in. The 45 recipes in `archive_art.txt` update only retired
art under `icons/`. They have no runtime registration or texture. The old
glyph and spec libraries and JSON manifests remain historical references.
The current compiler uses `catalogue.json` for paths and checks the Java registries.

## Workflow

Run these commands at the repository root with Python 3.10+ and Pillow.
Capture the baseline before editing to include side-by-side comparisons.

```sh
mkdir -p build/icon-audit
cp -R src/main/resources/assets/runicskills/textures build/icon-audit/baseline
cp -R icons build/icon-audit/old-library
python3 tools/icongen/build.py --sheets --before build/icon-audit/baseline --old-icons build/icon-audit/old-library
python3 tools/icongen/build.py --check
python3 tools/icongen/repin_catalogue.py --check
```

The compiler writes native previews in this directory and native and 8×
nearest-neighbor sheets in `build/reports/icons/`. Omit `--before` for current
art only. Both `gen.py` and `powers.py` invoke the same full compiler.
`--check` verifies source/output agreement, registry coverage, pixel hashes,
silhouettes and bounds. Gradle checks the packaged resource inputs without Python.

## Powers control and interaction checks

The main overview has a 20×20 icon-only button inset six GUI pixels from its upper
right corner. The emblem stays 16×16 with two pixels of padding; Minecraft's GUI
scale handles integer physical scaling. A vanilla `Button` subclass supplies
keyboard activation, focus order, click sound, tooltip scheduling and localized
narration. Hover uses a pale green edge, keyboard focus a gold edge, and an
unavailable local capability dims/disables the control. Detail/title pages use
that corner for their own controls, so the Powers button appears on the overview.
Escape from a Powers panel opened this way returns to the same Skills screen.

Powers equip buttons refresh after authoritative server state changes, including
in-place capability updates. Equipped disabled entries remain removable even with
the hide option enabled. A missing-addon recovery control lists the next unavailable
id in its tooltip and frees that slot through the existing validated server path.
