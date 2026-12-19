#!/usr/bin/env python3
"""Copies the Immersive series jars the build compiles against into libs/ (read-only on every source).

The five sibling repositories (ImmersiveSmithing, ImmersiveTanning, ImmersiveJewelry, ImmersiveEnchanting,
ImmersiveApotheosis) have no Maven coordinate. Run their `build` first; this copies each `build/libs/immersive-<x>-<v>.jar`
into libs/ under the exact name the `local.mods` Ivy repository in build.gradle resolves. Versions come from
gradle.properties (`immersive_<x>_version`). `*.jar` under libs/ is gitignored, so a fresh clone builds without them
and simply omits the integration that could not be compiled (build.gradle warns and names this script).

  python3 tools/sync_immersive_libs.py            # copy what is missing or older
  python3 tools/sync_immersive_libs.py --check    # report only; exit 1 if anything is missing or stale
"""
import argparse
import pathlib
import shutil
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
PROJECTS = ROOT.parent
REPOS = {
    'smithing': 'ImmersiveSmithing',
    'tanning': 'ImmersiveTanning',
    'jewelry': 'ImmersiveJewelry',
    'enchanting': 'ImmersiveEnchanting',
    'apotheosis': 'ImmersiveApotheosis',
}


def properties():
    props = {}
    for line in (ROOT / 'gradle.properties').read_text().splitlines():
        if '=' in line and not line.lstrip().startswith('#'):
            key, value = line.split('=', 1)
            props[key.strip()] = value.strip()
    return props


def sources(props):
    for name, repo in REPOS.items():
        version = props[f'immersive_{name}_version']
        jar = f'immersive-{name}-{version}.jar'
        yield PROJECTS / repo / 'build' / 'libs' / jar, jar


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--check', action='store_true', help='report only; exit 1 if anything is missing or stale')
    args = parser.parse_args()
    libs = ROOT / 'libs'
    libs.mkdir(exist_ok=True)
    problems = 0
    for source, name in sources(properties()):
        target = libs / name
        if not source.is_file():
            print(f'MISSING source {source}')
            problems += 1
            continue
        stale = not target.is_file() or source.stat().st_mtime > target.stat().st_mtime + 1
        if not stale:
            print(f'ok      {name}')
        elif args.check:
            print(f'STALE   {name} (from {source})')
            problems += 1
        else:
            shutil.copy2(source, target)
            print(f'copied  {name} <- {source}')
    return 1 if problems and args.check else 0


if __name__ == '__main__':
    sys.exit(main())
