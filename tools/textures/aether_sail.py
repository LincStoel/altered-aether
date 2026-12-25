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
Textures for the Aether sail (compat/AetherSail): a film of cold aercloud on a skyroot frame.

- block/aether_sail_front: the cloudy front, soft white with the faintest blue, a little see-through.
- block/aether_sail_back: the mirrored back, zanite-tinted silver with diagonal sheen.
- block/aether_sail_front_off, _back_off: the same with the film gone clear (the frame stays). Unlit sails render
  cutout, so the film must be fully clear: a faint translucent film wrote depth and hid the sails behind it.
- each of those four has a _connected sheet, 8 x 8 tiles in Create's omnidirectional connected-texture layout (as
  Create's framed glass), so a sheet of sails shows its frame only round its outer edge.
- block/aether_sail_back_s, block/aether_sail_back_connected_s: LabPBR specular maps, so shader packs that read them
  (Iris with e.g. BSL or Complementary) make the back a smooth aluminium-like mirror. The front has none.
- block/aether_sail_edge: the frame's side, seen on the panel's 2 px edges.
- item/aether_sail: the item.

The film tiles every 16 px, so it runs on unbroken across a sheet.

Usage:  python tools/textures/aether_sail.py   (overwrites only the files above)
"""
import pathlib
import random

from PIL import Image

REPO = pathlib.Path(__file__).resolve().parents[2]
TEXTURES = REPO / "src/main/resources/assets/altered_aether/textures"
BLOCK = TEXTURES / "block"
ITEM = TEXTURES / "item"

# skyroot wood, outer edge to inner: the Aether's skyroot plank colours
FRAME_DARK = (79, 77, 54)
FRAME_MID = (115, 117, 88)
FRAME_LIGHT = (123, 126, 97)

# Create's omnidirectional layout, read off its framed glass: per tile, the sides that keep a frame (T, B, L, R) and
# the inner corners that do (top-left, top-right, bottom-left, bottom-right).
LAYOUT = """
TBLR:1111 -BLR:1111 T-LR:1111 --LR:1111 ----:0000 ----:0000 ----:0000 ----:0000
TB-R:1111 -B-R:1111 T--R:1111 ---R:1111 -B-R:0111 T--R:1101 ----:0000 ----:0000
TBL-:1111 -BL-:1111 T-L-:1111 --L-:1111 -BL-:1011 T-L-:1110 ----:0000 ----:0000
TB--:1111 -B--:1111 T---:1111 ----:1111 ----:1011 ----:0111 ----:0011 ----:0000
---R:1101 ---R:0111 ---R:0101 ----:1101 ----:1001 ----:0101 ----:0001 ----:0000
--L-:1110 --L-:1011 --L-:1010 ----:1110 ----:1010 ----:0110 ----:0010 ----:0000
-B--:0111 -B--:1011 -B--:0011 ----:1100 ----:1000 ----:0100 ----:0000 ----:0000
T---:1101 T---:1110 T---:1100 ----:0000 ----:0000 ----:0000 ----:0000 ----:0000
"""


def tiles():
    rows = [line.split() for line in LAYOUT.strip().splitlines()]
    for ty, row in enumerate(rows):
        for tx, cell in enumerate(row):
            sides, corners = cell.split(":")
            yield tx, ty, set(c for c in sides if c != "-"), [c == "1" for c in corners]


def noise(seed, cells):
    """Value noise in [0, 1] that tiles every 16 px, `cells` lattice cells across."""
    rng = random.Random(seed)
    lattice = [[rng.random() for _ in range(cells)] for _ in range(cells)]

    def smooth(t):
        return t * t * (3 - 2 * t)

    out = [[0.0] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            fx, fy = x * cells / 16, y * cells / 16
            x0, y0 = int(fx), int(fy)
            tx, ty = smooth(fx - x0), smooth(fy - y0)
            x1, y1 = (x0 + 1) % cells, (y0 + 1) % cells
            a = lattice[y0][x0] + (lattice[y0][x1] - lattice[y0][x0]) * tx
            b = lattice[y1][x0] + (lattice[y1][x1] - lattice[y1][x0]) * tx
            out[y][x] = a + (b - a) * ty
    return out


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


CLOUD = [[0.6 * a + 0.4 * b for a, b in zip(ra, rb)] for ra, rb in zip(noise(11, 4), noise(12, 8))]


def front(x, y, faded):
    """The cloudy film: cold aercloud white, shading to the palest blue in its hollows."""
    n = CLOUD[y % 16][x % 16]
    colour = mix((214, 226, 240), (252, 253, 255), min(1, n * 1.3))
    alpha = 0 if faded else 226 + round(n * 24)
    return colour + (alpha,)


def sheen(x, y):
    """The mirror's sheen: diagonal bands that tile every 16 px, a bright streak and a soft one."""
    d = (x + y) % 16
    streak = max(0, 1 - abs(d - 4) / 2.0) + 0.45 * max(0, 1 - abs(d - 11) / 3.0)
    return min(1, streak)


def back(x, y, faded):
    """The mirror: silver washed with zanite's lilac, its sheen running corner to corner."""
    s = sheen(x % 16, y % 16)
    colour = mix((168, 160, 196), (240, 236, 252), s * 0.9 + 0.1 * CLOUD[y % 16][x % 16])
    return colour + (0 if faded else 255,)


def frame_at(x, y, sides, corners):
    """The frame's colour at (x, y) of a 16 px tile with frame on `sides` and inner `corners`, or None for film."""
    if "T" in sides and y <= 1:
        return FRAME_DARK if y == 0 else FRAME_MID
    if "B" in sides and y >= 14:
        return FRAME_DARK if y == 15 else FRAME_MID
    if "L" in sides and x <= 1:
        return FRAME_DARK if x == 0 else FRAME_MID
    if "R" in sides and x >= 14:
        return FRAME_DARK if x == 15 else FRAME_MID
    tl, tr, bl, br = corners
    if (tl and x <= 1 and y <= 1) or (tr and x >= 14 and y <= 1) or (bl and x <= 1 and y >= 14) \
            or (br and x >= 14 and y >= 14):
        return FRAME_LIGHT
    return None


def tile(img, ox, oy, sides, corners, film):
    for y in range(16):
        for x in range(16):
            wood = frame_at(x, y, sides, corners)
            img.putpixel((ox + x, oy + y), wood + (255,) if wood else film(x, y))


def specular(img, ox, oy, sides, corners):
    """LabPBR: red smoothness, green 232 (aluminium) on the film; the frame plain rough wood. Alpha 255: no glow."""
    for y in range(16):
        for x in range(16):
            if frame_at(x, y, sides, corners):
                img.putpixel((ox + x, oy + y), (70, 10, 0, 255))
            else:
                img.putpixel((ox + x, oy + y), (236 + round(sheen(x, y) * 14), 232, 0, 255))


def face(name, film, pbr=False):
    single = Image.new("RGBA", (16, 16))
    tile(single, 0, 0, {"T", "B", "L", "R"}, [True] * 4, film)
    single.save(BLOCK / f"aether_sail_{name}.png")
    sheet = Image.new("RGBA", (128, 128))
    for tx, ty, sides, corners in tiles():
        tile(sheet, tx * 16, ty * 16, sides, corners, film)
    sheet.save(BLOCK / f"aether_sail_{name}_connected.png")
    if pbr:
        single = Image.new("RGBA", (16, 16))
        specular(single, 0, 0, {"T", "B", "L", "R"}, [True] * 4)
        single.save(BLOCK / f"aether_sail_{name}_s.png")
        sheet = Image.new("RGBA", (128, 128))
        for tx, ty, sides, corners in tiles():
            specular(sheet, tx * 16, ty * 16, sides, corners)
        sheet.save(BLOCK / f"aether_sail_{name}_connected_s.png")


def edge():
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            # grain running along the edge, lighter along its middle
            grain = ((x * 7 + y * 3) % 5 == 0)
            img.putpixel((x, y), (FRAME_MID if grain else FRAME_LIGHT) + (255,))
    img.save(BLOCK / "aether_sail_edge.png")


def item():
    """A small framed sail: its cloudy front above the diagonal, a glimpse of the mirrored back below."""
    img = Image.new("RGBA", (16, 16))
    for y in range(1, 15):
        for x in range(1, 15):
            if x in (1, 14) or y in (1, 14):
                img.putpixel((x, y), FRAME_DARK + (255,))
            elif x in (2, 13) or y in (2, 13):
                img.putpixel((x, y), FRAME_MID + (255,))
            elif x + y < 16:
                img.putpixel((x, y), front(x, y, False)[:3] + (255,))
            else:
                img.putpixel((x, y), back(x, y, False))
    # a zanite glint where the mirror catches the light
    for x, y in ((10, 10), (11, 9), (9, 11)):
        img.putpixel((x, y), (250, 246, 255, 255))
    img.save(ITEM / "aether_sail.png")


def main():
    face("front", lambda x, y: front(x, y, False))
    face("back", lambda x, y: back(x, y, False), pbr=True)
    face("front_off", lambda x, y: front(x, y, True))
    face("back_off", lambda x, y: back(x, y, True))
    edge()
    item()


if __name__ == "__main__":
    main()
