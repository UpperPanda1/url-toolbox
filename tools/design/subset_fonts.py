"""Prepare the bundled fonts (design-time tool, not part of the build).

Pixelify Sans is copied whole. JetBrains Mono is subset to the scripts URLs and codes need, keeping
Greek and Cyrillic so homoglyphs render in the same face as the Latin letters they imitate, and its
programming ligatures (calt) are dropped so every URL character shows as itself
(docs/design/ui-build-plan.md §2.2).

    /tmp/ds/bin/pip install fonttools==4.69.1
    /tmp/ds/bin/python tools/design/subset_fonts.py PixelifySans[wght].ttf JetBrainsMono[wght].ttf OUT_DIR

Sources: github.com/google/fonts, ofl/pixelifysans and ofl/jetbrainsmono (OFL-1.1, no Reserved Font Name).
"""
import shutil
import sys
from pathlib import Path

from fontTools import subset

MONO_UNICODES = (
    "U+0020-007E,"  # Basic Latin
    "U+00A0-00FF,"  # Latin-1 Supplement
    "U+0100-024F,"  # Latin Extended-A and -B
    "U+0250-02FF,"  # IPA extensions and spacing modifiers
    "U+0300-036F,"  # combining diacritics (shown when a URL carries them)
    "U+0370-03FF,"  # Greek
    "U+0400-04FF,"  # Cyrillic
    "U+2000-206F,"  # general punctuation, including zero-width characters
    "U+20AC,U+2122,U+FFFD"
)


def main(pixelify: str, mono: str, out_dir: str) -> None:
    out = Path(out_dir)
    out.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(pixelify, out / "pixelify_sans.ttf")
    options = subset.Options()
    options.layout_features = ["kern", "mark", "mkmk", "ccmp", "locl"]  # no calt, no liga
    options.name_IDs = ["*"]
    options.notdef_outline = True
    options.hinting = False
    font = subset.load_font(mono, options)
    subsetter = subset.Subsetter(options)
    subsetter.populate(unicodes=subset.parse_unicodes(MONO_UNICODES))
    subsetter.subset(font)
    subset.save_font(font, str(out / "jetbrains_mono.ttf"), options)


if __name__ == "__main__":
    main(*sys.argv[1:4])
