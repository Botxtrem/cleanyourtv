#!/usr/bin/env python3
"""Builds the static Outfit weights the launcher ships.

The upstream launcher uses one variable font (tools/fonts/outfit-variable.ttf) and four XML font
families that pick a weight with android:fontVariationSettings. That needs Android 8.0 (API 26) for
the family and Android 9 (API 28) for the weight axis, so on the Fire OS 5 port (API 22) every
label would fall back to the system font.

This script writes the same four weights as static TrueType files, which every Android version
reads from res/font: outfit_extralight.ttf (200), outfit_light.ttf (300), outfit_regular.ttf (400)
and outfit_medium.ttf (500). The XML families are then unnecessary and are not shipped.

    python3 tools/make-font-instances.py [tools/fonts/outfit-variable.ttf]

Needs fontTools:  pip install fonttools brotli
"""

import os
import sys

try:
    from fontTools.ttLib import TTFont
    from fontTools.varLib import instancer
except ImportError:
    sys.exit("fontTools is missing: pip install fonttools brotli")

WEIGHTS = {
    "outfit_extralight": 200,
    "outfit_light": 300,
    "outfit_regular": 400,
    "outfit_medium": 500,
}


def main() -> int:
    here = os.path.dirname(os.path.abspath(__file__))
    font_dir = os.path.join(here, "..", "app", "src", "main", "res", "font")
    source = sys.argv[1] if len(sys.argv) > 1 else os.path.join(here, "fonts", "outfit-variable.ttf")
    if not os.path.isfile(source):
        sys.exit("no such font: " + source)
    for name, weight in WEIGHTS.items():
        font = TTFont(source)
        instancer.instantiateVariableFont(font, {"wght": weight}, inplace=True, updateFontNames=False)
        out = os.path.join(font_dir, name + ".ttf")
        font.save(out)
        font.close()
        print("%-18s wght %d -> %s (%d KB)" % (
            name, weight, os.path.relpath(out, here), os.path.getsize(out) // 1024))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
