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
- block/solar_receiver_tube, _tube_lit, _core, _plate, _plate_side: the receiver's parts (Linc's model,
  E:/blockbench/solar reciever), each tiling from block to block: zanite tubes (a 3 px stripe at u 0-3, a 4 px one at
  u 4-8, a joint ring where blocks meet), their brighter lit look (drawn full-bright while the receiver glows), a
  darker zanite core, and smoothed holystone plate faces and their 2 px rims (rows 0-1 and 14-15).
- block/zanite_lens_base: the lens's fixed base in smoothed holystone, drawn to its boxes' uvs: the 12 px plate's
  top inside a darker rim at u/v 2 and 13, its 1 px sides on row 15, the post on the plain face above.
- block/zanite_lens_frame: the turning U holder, plain smoothed holystone with no rim (its boxes' uvs cross the
  whole texture).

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


def fill(img, box, colour):
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            img.putpixel((x, y), colour + (255,))


def receiver():
    """The receiver's tiling parts; see AASolarProvider.receiver() for where each lands."""
    rng = random.Random(31)

    def tube(lit):
        # zanite gemstone shades, a step brighter when lit; each stripe shaded round like a rod
        light, base, dark, ring_top, ring_bottom, glint = (
            (GEM_WHITE, GEM_PALE, GEM_LIGHT, GEM_WHITE, GEM, GEM_WHITE) if lit
            else (GEM_LIGHT, GEM, GEM_DARK, GEM_PALE, GEM_DEEP, GEM_PALE))
        img = Image.new("RGBA", (16, 16), base + (255,))
        r = random.Random(57)
        for y in range(16):
            for x0, width in ((0, 3), (4, 4)):
                for i in range(width):
                    colour = light if i == 0 else dark if i == width - 1 else base
                    if y in (0, 15):
                        colour = ring_top if y == 0 else ring_bottom  # the joint ring where blocks meet
                    elif i == 1 and r.random() < 0.12:
                        colour = glint
                    img.putpixel((x0 + i, y), colour + (255,))
        return img

    tube(False).save(BLOCK / "solar_receiver_tube.png")
    tube(True).save(BLOCK / "solar_receiver_tube_lit.png")

    # the core: a darker zanite, faceted, never lit
    core = Image.new("RGBA", (16, 16))
    facets = noise(16, 41, 4)
    for y in range(16):
        for x in range(16):
            v = facets[y][x] + 0.25 * math.sin((x + y) * math.pi / 4)
            colour = CORE_LIGHT if v > 0.8 else CORE if v > 0.4 else CORE_DARK if v > 0.15 else CORE_DEEP
            core.putpixel((x, y), colour + (255,))
    core.save(BLOCK / "solar_receiver_core.png")

    # smoothed holystone, in the manner of vanilla smooth stone: a pale even face inside a darker 1 px rim
    plate = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            if x in (0, 15) or y in (0, 15):
                colour = HOLY_DARK
            else:
                colour = HOLY_SHADE if rng.random() < 0.18 else HOLY
                if (x in (1, 14) or y in (1, 14)) and colour == HOLY:
                    colour = HOLY_LIGHT if x == 1 or y == 1 else HOLY
            plate.putpixel((x, y), colour + (255,))
    plate.save(BLOCK / "solar_receiver_plate.png")

    # the plates' 2 px edges: the top plate shows rows 0-1, the bottom plate rows 14-15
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
    rng = random.Random(73)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            if y == 15:
                colour = HOLY_DARK if x in (2, 13) or rng.random() < 0.2 else HOLY_SHADE  # the plate's sides
            elif x in (2, 13) or y in (2, 13):
                colour = HOLY_DARK  # the plate's rim, as vanilla smooth stone's
            else:
                colour = HOLY_SHADE if rng.random() < 0.18 else HOLY
                if (x == 3 or y == 3) and 2 < x < 13 and 2 < y < 13 and colour == HOLY:
                    colour = HOLY_LIGHT
            img.putpixel((x, y), colour + (255,))
    img.save(BLOCK / "zanite_lens_base.png")


def lens_frame():
    """The lens's U holder: an even smoothed holystone face, lit a shade on its upper rows."""
    rng = random.Random(79)
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            colour = HOLY_SHADE if rng.random() < 0.18 else HOLY
            if colour == HOLY and rng.random() < 0.08:
                colour = HOLY_LIGHT
            img.putpixel((x, y), colour + (255,))
    img.save(BLOCK / "zanite_lens_frame.png")


def main():
    save_animated("steam_still", vapour(16, 32, 11), 3)
    save_animated("steam_flow", vapour(32, 32, 23), 2)
    receiver()
    lens_base()
    lens_frame()


if __name__ == "__main__":
    main()
