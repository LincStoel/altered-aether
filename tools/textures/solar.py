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
PLACEHOLDER textures for the solar thermal plant, to be redrawn by hand. The zanite crystal glass (and the old solar
casing) are Linc's own hand-made textures: this script never touches them.

- block/steam_still, block/steam_flow: soft white vapour drifting upward (animated).
- block/solar_receiver_tube, _tube_lit, _core, _plate/*, _plate_side: the receiver's parts (Linc's model,
  E:/blockbench/solar reciever), each tiling from block to block: zanite tubes (a 3 px stripe at u 0-3, a 4 px one at
  u 4-8, a joint ring where blocks meet), their lit look, hottest down the middle (drawn full-bright while the
  receiver glows), a darker zanite core, smoothed holystone plate faces (one for each set of outside edges, which
  carry the rim) and the plates' 2 px sides (rows 0-1 and 14-15).
- block/zanite_lens_base: the lens's fixed base in smoothed holystone, drawn to its boxes' uvs: the 12 px plate's
  top inside a darker rim at u/v 2 and 13, its 1 px sides on row 15, the dark post's top at 6-10 and sides on row 14.
- block/zanite_lens_frame: the turning U holder's part sheet; AASolarProvider.lens() has the uvs.
- block/zanite_lens_glass: the 10 px lens, at u/v 3-13.

Usage:  python tools/textures/solar.py   (overwrites only the files above)
"""
import json
import math
import pathlib
import random

from PIL import Image

REPO = pathlib.Path(__file__).resolve().parents[2]
BLOCK = REPO / "src/main/resources/assets/altered_aether/textures/block"


def noise(size, seed, cells):
    """Tileable value noise in [0, 1], `cells` lattice cells across."""
    rng = random.Random(seed)
    lattice = [[rng.random() for _ in range(cells)] for _ in range(cells)]

    def smooth(t):
        return t * t * (3 - 2 * t)

    out = [[0.0] * size for _ in range(size)]
    for y in range(size):
        for x in range(size):
            fx, fy = x * cells / size, y * cells / size
            x0, y0 = int(fx), int(fy)
            tx, ty = smooth(fx - x0), smooth(fy - y0)
            x1, y1 = (x0 + 1) % cells, (y0 + 1) % cells
            a = lattice[y0][x0] + (lattice[y0][x1] - lattice[y0][x0]) * tx
            b = lattice[y1][x0] + (lattice[y1][x1] - lattice[y1][x0]) * tx
            out[y][x] = a + (b - a) * ty
    return out


def vapour(size, frames, seed):
    """Frames of white vapour scrolling up one tile over the animation."""
    big = noise(size, seed, 4)
    fine = noise(size, seed + 1, 8)
    sheet = Image.new("RGBA", (size, size * frames))
    for f in range(frames):
        shift = f * size // frames
        for y in range(size):
            for x in range(size):
                sy = (y + shift) % size
                sx = (x + int(2 * math.sin(2 * math.pi * (y / size + f / frames)))) % size
                v = 0.65 * big[sy][sx] + 0.35 * fine[sy][(sx + shift) % size]
                shade = int(215 + 40 * v)
                alpha = int(90 + 120 * v)
                sheet.putpixel((x, f * size + y), (shade, shade, min(255, shade + 6), alpha))
    return sheet


def save_animated(name, image, frametime):
    image.save(BLOCK / f"{name}.png")
    (BLOCK / f"{name}.png.mcmeta").write_text(
        json.dumps({"animation": {"frametime": frametime}}, indent=2) + "\n", encoding="utf-8")


# the Aether's zanite gemstone palette
GEM_WHITE = (235, 230, 242)
GEM_PALE = (192, 159, 241)
GEM_LIGHT = (148, 85, 242)
GEM = (122, 54, 224)
GEM_DARK = (83, 31, 160)
GEM_DEEP = (67, 22, 134)
# the core's darker zanite
CORE_LIGHT = (83, 31, 160)
CORE = (55, 19, 110)
CORE_DARK = (42, 14, 86)
CORE_DEEP = (25, 8, 56)
# the Aether's holystone greys
HOLY_LIGHT = (204, 204, 204)
HOLY = (182, 182, 182)
HOLY_SHADE = (173, 173, 173)
HOLY_DARK = (143, 143, 143)
HOLY_DEEP = (128, 128, 128)


def fill(img, box, colour):
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            img.putpixel((x, y), colour + (255,))


def grid(rows, key):
    """A picture from rows of letters, each a colour in {@code key}; '.' is clear."""
    img = Image.new("RGBA", (len(rows[0]), len(rows)))
    for y, row in enumerate(rows):
        for x, letter in enumerate(row):
            if letter != ".":
                colour = key[letter]
                img.putpixel((x, y), colour if len(colour) == 4 else colour + (255,))
    return img


def tubes(lit):
    """The 3 px tube at u 0-3 and the 4 px one at u 4-8, a joint ring on rows 0 and 15 where blocks meet."""
    if lit:
        # hottest down the middle, so it reads as glowing and not as a white painted edge
        narrow, wide = (GEM_LIGHT, GEM_WHITE, GEM_LIGHT), (GEM_LIGHT, GEM_WHITE, GEM_PALE, GEM)
        base, ring_top, ring_bottom = GEM_LIGHT, GEM_PALE, GEM
    else:
        narrow, wide = (GEM_LIGHT, GEM, GEM_DARK), (GEM_LIGHT, GEM, GEM, GEM_DARK)
        base, ring_top, ring_bottom = GEM, GEM_PALE, GEM_DEEP
    img = Image.new("RGBA", (16, 16), base + (255,))
    for x0, shades in ((0, narrow), (4, wide)):
        for i, shade in enumerate(shades):
            fill(img, (x0 + i, 1, x0 + i + 1, 15), shade)
        fill(img, (x0, 0, x0 + len(shades), 1), ring_top)
        fill(img, (x0, 15, x0 + len(shades), 16), ring_bottom)
    if not lit:
        fill(img, (5, 6, 6, 9), GEM_PALE)  # one glint, on the wide tube only and clear of the rings
    return img


# the core shows only in the gaps between tubes: upright clusters, all darker than the tubes' own shadow (GEM_DARK)
CORE_ROWS = [
    "bccccbccccccdccc",
    "bccdcbccccccdccb",
    "cccdccccbcccdccb",
    "cccdccccbccccccb",
    "dcccccccbcbccccc",
    "dcccabccccbccccc",
    "dcccabccccbccdcc",
    "ccccabcdccccccdc",
    "ccbccbcdccccccdc",
    "ccbccccdcccaccdc",
    "ccbcccccccbacccc",
    "accccdccccbacccc",
    "acccccdcccbccccb",
    "acccccdccccccccb",
    "bcccccdccccccccb",
    "bccccccccccccccc",
]


# smoothed holystone's few darker flecks, in short level runs, clear of any rim
FLECKS = ((4, 4, 3), (10, 6, 2), (3, 9, 2), (7, 10, 3), (11, 12, 2), (8, 5, 1))


def plate(sides):
    """A plate's face whose dark rim runs only on {@code sides} (n s e w as the texture's top, bottom, right, left)."""
    img = Image.new("RGBA", (16, 16), HOLY + (255,))
    for x, y, length in FLECKS:
        fill(img, (x, y, x + length, y + 1), HOLY_SHADE)
    if "n" in sides:
        fill(img, (0, 1, 16, 2), HOLY_LIGHT)
    if "w" in sides:
        fill(img, (1, 1 if "n" in sides else 0, 2, 16), HOLY_LIGHT)
    for side, box in (("n", (0, 0, 16, 1)), ("s", (0, 15, 16, 16)), ("e", (15, 0, 16, 16)), ("w", (0, 0, 1, 16))):
        if side in sides:
            fill(img, box, HOLY_DARK)
    return img


def receiver():
    """The receiver's tiling parts; see AASolarProvider.receiver() for where each lands."""
    tubes(False).save(BLOCK / "solar_receiver_tube.png")
    tubes(True).save(BLOCK / "solar_receiver_tube_lit.png")
    grid(CORE_ROWS, {"a": CORE_DEEP, "b": CORE_DARK, "c": CORE, "d": GEM_DEEP}).save(BLOCK / "solar_receiver_core.png")

    # a plate for each set of sides that are the receiver's outside, so a wide receiver's top is one slab
    folder = BLOCK / "solar_receiver_plate"
    folder.mkdir(exist_ok=True)
    for mask in range(16):
        sides = "".join(side for i, side in enumerate("nsew") if mask >> i & 1)
        plate(sides).save(folder / f"{sides or 'open'}.png")

    # the plates' 2 px edges: the top plate shows rows 0-1, the bottom plate rows 14-15
    rng = random.Random(31)
    rim = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            colour = HOLY_LIGHT if y % 2 == 0 else HOLY_DARK
            if y % 2 == 0 and rng.random() < 0.15:
                colour = HOLY
            rim.putpixel((x, y), colour + (255,))
    rim.save(BLOCK / "solar_receiver_plate_side.png")


def lens_base():
    """The lens base; see AASolarProvider.lens() for its boxes (plate 2-14 x 0-1, post 6-10 x 1-2)."""
    img = Image.new("RGBA", (16, 16), HOLY + (255,))
    fill(img, (2, 2, 14, 14), HOLY_DARK)  # the plate's rim, as vanilla smooth stone's
    fill(img, (3, 3, 13, 13), HOLY)
    fill(img, (3, 3, 13, 4), HOLY_LIGHT)
    fill(img, (3, 3, 4, 13), HOLY_LIGHT)
    for x, y, length in ((5, 5, 3), (10, 7, 2), (4, 10, 2), (9, 11, 3)):
        fill(img, (x, y, x + length, y + 1), HOLY_SHADE)
    fill(img, (6, 6, 10, 10), HOLY_DEEP)  # the post's top; the plate under it never shows
    fill(img, (0, 14, 16, 15), HOLY_DEEP)  # the post's sides, a dark joint under the frame
    fill(img, (0, 15, 16, 16), HOLY_SHADE)  # the plate's sides
    fill(img, (2, 15, 3, 16), HOLY_DARK)
    fill(img, (13, 15, 14, 16), HOLY_DARK)
    img.save(BLOCK / "zanite_lens_base.png")


def lens_frame():
    """The lens's U holder, a part sheet: each part lit on its top and left edges, dark on its bottom and right."""
    img = Image.new("RGBA", (16, 16), HOLY + (255,))

    def part(x, y, width, height):
        fill(img, (x, y, x + width, y + height), HOLY)
        fill(img, (x + width - 1, y, x + width, y + height), HOLY_DARK)
        fill(img, (x, y + height - 1, x + width, y + height), HOLY_DARK)
        fill(img, (x, y, x + width - 1, y + 1), HOLY_LIGHT)
        fill(img, (x, y, x + 1, y + height - 1), HOLY_LIGHT)

    part(0, 0, 14, 4)  # the crossbar's top and bottom
    fill(img, (5, 1, 8, 2), HOLY_SHADE)
    fill(img, (8, 2, 10, 3), HOLY_SHADE)
    fill(img, (0, 4, 14, 5), HOLY_DARK)  # the crossbar's sides
    part(0, 5, 4, 7)  # an arm's broad faces
    fill(img, (1, 9, 3, 10), HOLY_SHADE)
    part(4, 5, 2, 7)  # an arm's narrow faces
    part(6, 5, 2, 4)  # an arm's top
    img.save(BLOCK / "zanite_lens_frame.png")


# the zanite crystal glass's own colours, read off Linc's texture
GLASS_KEY = {"a": (89, 0, 250, 102), "b": (89, 0, 250, 163), "c": (99, 13, 255, 208), "d": (125, 54, 255, 208),
             "e": (155, 100, 255, 208)}
# the 10 px lens: a rim round a smaller version of that glass's spiral
LENS_ROWS = [
    "bbbbbbbbbb",
    "bdeeeeeeeb",
    "bdcccccceb",
    "bdcaaaacdb",
    "bdcaeeecdb",
    "bdcadcdcdb",
    "bdcaaadcdb",
    "bddddddcdb",
    "bccccccadb",
    "bbbbbbbbbb",
]


def lens_glass():
    """The lens's own pane, drawn whole at u/v 3-13; Linc's zanite_crystal_glass is left alone."""
    img = Image.new("RGBA", (16, 16), GLASS_KEY["b"])
    img.paste(grid(LENS_ROWS, GLASS_KEY), (3, 3))
    img.save(BLOCK / "zanite_lens_glass.png")


def main():
    save_animated("steam_still", vapour(16, 32, 11), 3)
    save_animated("steam_flow", vapour(32, 32, 23), 2)
    receiver()
    lens_base()
    lens_frame()
    lens_glass()


if __name__ == "__main__":
    main()
