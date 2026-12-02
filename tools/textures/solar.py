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
- block/steam_coil_side: a copper-rimmed casing with three copper tubes wound across it.
- block/solar_receiver: a 48 px sheet on the box UV of Linc's model (E:/blockbench/solar reciever): dark iron plates,
  copper tubes, and a glowing zanite core.

Usage:  python tools/textures/solar.py   (overwrites only the files above)
"""
import json
import math
import pathlib
import random

from PIL import Image

REPO = pathlib.Path(__file__).resolve().parents[2]
BLOCK = REPO / "src/main/resources/assets/altered_aether/textures/block"

COPPER_LIGHT = (231, 140, 98)
COPPER = (200, 101, 64)
COPPER_DARK = (150, 72, 46)
COPPER_DEEP = (104, 50, 34)
INTERIOR = (58, 52, 48)
INTERIOR_DARK = (40, 36, 34)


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


def coil_side():
    img = Image.new("RGBA", (16, 16), INTERIOR + (255,))
    rng = random.Random(7)
    for y in range(1, 15):
        for x in range(1, 15):
            if rng.random() < 0.2:
                img.putpixel((x, y), INTERIOR_DARK + (255,))
    # the casing's copper rim, lit from the top left
    for i in range(16):
        img.putpixel((i, 0), COPPER_LIGHT + (255,))
        img.putpixel((0, i), COPPER_LIGHT + (255,))
        img.putpixel((i, 15), COPPER_DEEP + (255,))
        img.putpixel((15, i), COPPER_DEEP + (255,))
    img.putpixel((15, 0), COPPER + (255,))
    img.putpixel((0, 15), COPPER + (255,))
    # three tubes, each a highlight row over a shadow row, with a bolt at each end
    for top in (3, 7, 11):
        for x in range(1, 15):
            img.putpixel((x, top), COPPER_LIGHT + (255,) if x % 4 else COPPER + (255,))
            img.putpixel((x, top + 1), COPPER_DARK + (255,))
        for x in (1, 14):
            img.putpixel((x, top), COPPER_DEEP + (255,))
            img.putpixel((x, top + 1), COPPER_DEEP + (255,))
    img.save(BLOCK / "steam_coil_side.png")


IRON_LIGHT = (122, 126, 138)
IRON = (86, 90, 102)
IRON_DARK = (58, 61, 72)
ZANITE_LIGHT = (232, 170, 255)
ZANITE = (178, 98, 222)
ZANITE_DARK = (120, 56, 168)


def fill(img, box, colour):
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            img.putpixel((x, y), colour + (255,))


def tube(img, box, rng):
    """A copper tube strip: a highlight column at the left of each face, shadow at the right, a few dents."""
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            colour = COPPER
            if (x - x0) % 3 == 0:
                colour = COPPER_LIGHT
            elif (x - x0) % 3 == 2:
                colour = COPPER_DARK
            if y == y0 or y == y1 - 1:
                colour = COPPER_DEEP
            elif rng.random() < 0.06:
                colour = COPPER_DARK
            img.putpixel((x, y), colour + (255,))


def receiver():
    """Laid out on the model's box UV (48 px): see the uv rectangles in AASolarProvider.receiver()."""
    rng = random.Random(31)
    img = Image.new("RGBA", (48, 48), (0, 0, 0, 0))
    # plates: their faces (u 0-16, v 17-33) and their 2 px edges (u 0-16, v 33-35)
    for y in range(17, 33):
        for x in range(16):
            edge = x in (0, 15) or y in (17, 32)
            colour = IRON_LIGHT if x == 0 or y == 17 else IRON_DARK if edge else IRON
            if not edge and rng.random() < 0.12:
                colour = IRON_DARK
            if not edge and (x - 1) % 5 == 0 and (y - 18) % 5 == 0:
                colour = IRON_LIGHT  # rivets
            img.putpixel((x, y), colour + (255,))
    for y in range(33, 35):
        for x in range(16):
            img.putpixel((x, y), (IRON_LIGHT if y == 33 else IRON_DARK) + (255,))
    # tubes: the corner posts (u 15-27) and the side posts (u 0-14), with their ends above (v 0-3)
    tube(img, (0, 3, 14, 15), rng)
    tube(img, (15, 3, 27, 15), rng)
    fill(img, (0, 0, 14, 3), COPPER_DEEP)
    fill(img, (15, 0, 27, 3), COPPER_DEEP)
    # the core (u 29-41, v 3-15): zanite, brightest in the middle, faint swirl
    for y in range(3, 15):
        for x in range(29, 41):
            dx, dy = x - 34.5, y - 8.5
            r = math.hypot(dx, dy)
            angle = math.atan2(dy, dx)
            swirl = math.sin(angle * 2 + r * 0.9)
            v = max(0.0, 1 - r / 7) + 0.18 * swirl
            colour = ZANITE_LIGHT if v > 0.75 else ZANITE if v > 0.35 else ZANITE_DARK
            img.putpixel((x, y), colour + (255,))
    img.save(BLOCK / "solar_receiver.png")


def main():
    save_animated("steam_still", vapour(16, 32, 11), 3)
    save_animated("steam_flow", vapour(32, 32, 23), 2)
    coil_side()
    receiver()


if __name__ == "__main__":
    main()
