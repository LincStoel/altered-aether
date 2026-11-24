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
The golem tablet's textures, derived from polished nadirite (rerun freely until they're touched up by hand):

- block/golem_tablet: a 32x32 sheet laid out as E:/blockbench/golem_tablet's template, one texel per model unit. The
  slab's face is smooth polished nadirite with a soft bevel and faint carved grooves where the glyphs sit (so an
  unlinked tablet isn't blank); its edges a shade darker; the frame behind it in nadirite bricks' darker stone.
- item/golem_tablet: the tablet seen from the front, for the inventory.

The regions must match the uvs in data/AAGolemProvider.tablet() (which halves these pixel boxes).

Usage:  python tools/textures/golem_tablet.py [--preview out.png]
"""
import pathlib
import random
import sys

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources/assets/altered_aether/textures"

# pixel boxes (x0, y0, x1, y1) on the 32x32 sheet
FRONT = (4, 4, 14, 16)        # the slab's face, 10x12
BACK = (14, 4, 24, 16)        # against the wall
SIDE = (2, 4, 4, 16)          # the slab's left and right edges
TOP = (4, 2, 14, 4)           # its top and bottom edges
FRAME_COL = (0, 2, 1, 14)     # the frame's sides, seen from the front
FRAME_ROW = (2, 0, 14, 1)     # its top and bottom, seen from the front
FRAME_EDGE = (1, 2, 2, 14)    # the frame's outer sides
FRAME_EDGE_ROW = (2, 1, 14, 2)  # its outer top and bottom

# glyph rows and columns on the face (as GolemTabletRenderer lays them out): grooves sit under each
COLUMNS, ROWS = 4, 5


def shade(c, d):
    return tuple(max(0, min(255, v + d)) for v in c[:3]) + (255,)


def tile(source, w, h, ox=0, oy=0, d=0):
    out = Image.new("RGBA", (w, h))
    for y in range(h):
        for x in range(w):
            out.putpixel((x, y), shade(source.getpixel(((x + ox) % 16, (y + oy) % 16)), d))
    return out


def face(polished, rng):
    w, h = FRONT[2] - FRONT[0], FRONT[3] - FRONT[1]
    img = tile(polished, w, h, 3, 2, 4)
    # a soft bevel: light from the top left
    for x in range(w):
        img.putpixel((x, 0), shade(img.getpixel((x, 0)), 12))
        img.putpixel((x, h - 1), shade(img.getpixel((x, h - 1)), -14))
    for y in range(h):
        img.putpixel((0, y), shade(img.getpixel((0, y)), 8))
        img.putpixel((w - 1, y), shade(img.getpixel((w - 1, y)), -10))
    # faint carved grooves: a short stroke or two in each glyph cell
    cell_w, cell_h = (w - 2) / COLUMNS, (h - 2) / ROWS
    for row in range(ROWS):
        for col in range(COLUMNS):
            cx = 1 + int(col * cell_w + cell_w / 2)
            cy = 1 + int(row * cell_h + cell_h / 2)
            strokes = [(0, 0)] + ([(rng.choice((-1, 1)), 0)] if rng.random() < 0.6 else []) \
                + ([(0, rng.choice((-1, 1)))] if rng.random() < 0.35 else [])
            for dx, dy in strokes:
                x, y = cx + dx, cy + dy
                if 1 <= x < w - 1 and 1 <= y < h - 1:
                    img.putpixel((x, y), shade(img.getpixel((x, y)), -16))
    return img


def paste(sheet, img, box):
    sheet.paste(img, (box[0], box[1]))


def main():
    polished = Image.open(ROOT / "block/polished_nadirite.png").convert("RGBA")
    bricks = Image.open(ROOT / "block/nadirite_bricks.png").convert("RGBA")
    rng = random.Random(20261124)

    sheet = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    front = face(polished, rng)
    paste(sheet, front, FRONT)
    paste(sheet, tile(polished, 10, 12, 7, 5, -6), BACK)
    paste(sheet, tile(polished, 2, 12, 1, 3, -10), SIDE)
    paste(sheet, tile(polished, 10, 2, 5, 9, -4), TOP)
    paste(sheet, tile(bricks, 1, 12, 2, 4, 0), FRAME_COL)
    paste(sheet, tile(bricks, 12, 1, 1, 6, 4), FRAME_ROW)
    paste(sheet, tile(bricks, 1, 12, 9, 4, -8), FRAME_EDGE)
    paste(sheet, tile(bricks, 12, 1, 3, 11, -6), FRAME_EDGE_ROW)
    sheet.save(ROOT / "block/golem_tablet.png")

    # the item: the frame, then the slab over it, as it hangs
    item = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    frame = tile(bricks, 12, 14, 2, 1, -4)
    item.paste(frame, (2, 1))
    item.paste(front, (3, 2))
    # an outline a shade darker, so it reads on any slot
    for x in range(2, 14):
        for y in (1, 14):
            item.putpixel((x, y), shade(item.getpixel((x, y)), -18))
    for y in range(1, 15):
        for x in (2, 13):
            item.putpixel((x, y), shade(item.getpixel((x, y)), -18))
    item.save(ROOT / "item/golem_tablet.png")

    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        big = Image.new("RGBA", (32 * 8 + 16 * 8 + 8, 32 * 8), (40, 40, 40, 255))
        big.paste(sheet.resize((256, 256), Image.NEAREST), (0, 0))
        big.paste(item.resize((128, 128), Image.NEAREST), (264, 0))
        big.save(out)


if __name__ == "__main__":
    main()
