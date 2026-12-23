#!/usr/bin/env python3
"""Read Forge Power registrations and compile the shared icon catalogue."""
from pathlib import Path
import re


REPO = Path(__file__).resolve().parents[2]
REGISTRY = REPO / 'src/main/java/com/otectus/runicskills/registry/RegistryPowers.java'


def parse_registry():
    found = re.findall(
        r'(?:issPower|crossPower)\(\s*"([a-z0-9_]+)"\s*,\s*PowerTier\.([A-Z]+)\s*,'
        r'\s*PowerSchool\.([A-Z_]+)', REGISTRY.read_text(encoding='utf-8'))
    if not found or len(found) != len({p[0] for p in found}):
        raise ValueError('Power registrations missing or duplicated')
    return found


if __name__ == '__main__':
    from build import main
    main()
