#!/usr/bin/env python
# Altered Aether
# Copyright (C) 2026 Linc Stoel
#
# This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
# License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later
# version.
#
# This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied
# warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.
#
# You should have received a copy of the GNU General Public License along with this program. If not, see
# <https://www.gnu.org/licenses/>.
"""
The Golem Chest Network screen's sprites drawn by script, in textures/gui/sprites/golem_network/:

- jei_sync_off: the JEI-sync button while the search goes its own way: the grey magnifier (its hand-tuned greys
  kept as they were) struck through by a slash from bottom left to top right, so "off" reads by shape and not only
  by losing the green. The slash is the faintest icon grey (4B4B4B, which ScreenPaletteTest holds at 3:1 on every
  dye's button), set apart from the lens by a one-pixel gap the button's base shows through, whatever its tint.

Usage:  python tools/textures/golem_network_gui.py [--preview out.png]
"""
import pathlib
import sys

from PIL import Image

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources/assets/altered_aether/textures/gui/sprites/golem_network"

# the magnifier as it was drawn by hand, before the slash
LENS = ["............",
        "............",
        "....###.....",
        "...#hmm#....",
        "..#hmfff#...",
        "..#mffff#...",
        "..#mffff#...",
        "...#fff#d...",
        "....###.dd..",
        ".........d..",
        "............",
        "............"]
GREYS = {"#": 0x4B, "h": 0x77, "m": 0x68, "f": 0x5D, "d": 0x52}
SLASH = 0x4B
# the slash: two pixels thick, on the diagonals x + y = 12 and 13, from (2, 10) to (10, 2)
SLASH_SUMS = (12, 13)
SLASH_SPAN = range(2, 11)


def jei_sync_off():
    img = Image.new("RGBA", (12, 12), (0, 0, 0, 0))
    for y, row in enumerate(LENS):
        for x, ch in enumerate(row):
            if ch in GREYS:
                g = GREYS[ch]
                img.putpixel((x, y), (g, g, g, 255))
    slash = {(x, s - x) for s in SLASH_SUMS for x in SLASH_SPAN if 0 <= s - x < 12 and (s - x) in SLASH_SPAN}
    # the gap: every pixel beside the slash (not diagonally) is cleared
    for x, y in slash:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (x + dx, y + dy)
            if n not in slash and 0 <= n[0] < 12 and 0 <= n[1] < 12:
                img.putpixel(n, (0, 0, 0, 0))
    for p in slash:
        img.putpixel(p, (SLASH, SLASH, SLASH, 255))
    return img


def main():
    img = jei_sync_off()
    img.save(OUT / "jei_sync_off.png")
    print("wrote", OUT / "jei_sync_off.png")
    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        base = Image.new("RGBA", (12, 12), (198, 198, 198, 255))
        base.alpha_composite(img)
        base.resize((12 * 16, 12 * 16), Image.NEAREST).save(out)
        print("preview", out)


if __name__ == "__main__":
    main()
