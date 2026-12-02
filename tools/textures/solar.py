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
- block/solar_receiver_tube, _core, _plate, _plate_side: the receiver's parts (Linc's model, E:/blockbench/solar
  reciever), each tiling from block to block: copper tubes (a 3 px stripe at u 0-3, a 4 px one at u 4-8, a joint
  ring where blocks meet), a glowing zanite core, dark iron plate faces and their 2 px rims (rows 0-1 and 14-15).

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


def receiver():
    """The receiver's tiling parts; see AASolarProvider.receiver() for where each lands."""
    rng = random.Random(31)
    tube = Image.new("RGBA", (16, 16), COPPER + (255,))
    for y in range(16):
        for x0, width in ((0, 3), (4, 4)):
            for i in range(width):
                colour = COPPER_LIGHT if i == 0 else COPPER_DARK if i == width - 1 else COPPER
                if y in (0, 15):
                    colour = COPPER_LIGHT if y == 0 else COPPER_DEEP  # the joint ring where blocks meet
                elif colour == COPPER and rng.random() < 0.08:
                    colour = COPPER_DARK
                tube.putpixel((x0 + i, y), colour + (255,))
    tube.save(BLOCK / "solar_receiver_tube.png")

    core = Image.new("RGBA", (16, 16))
    glow = noise(16, 41, 4)
    for y in range(16):
        for x in range(16):
            v = glow[y][x] + 0.25 * math.sin((x + y) * math.pi / 4)
            colour = ZANITE_LIGHT if v > 0.75 else ZANITE if v > 0.35 else ZANITE_DARK
            core.putpixel((x, y), colour + (255,))
    core.save(BLOCK / "solar_receiver_core.png")

    plate = Image.new("RGBA", (16, 16), IRON + (255,))
    for y in range(16):
        for x in range(16):
            colour = IRON_DARK if rng.random() < 0.12 else IRON
            if x % 8 == 3 and y % 8 == 3:
                colour = IRON_LIGHT  # rivets, on a grid that carries on into the next block
            elif x % 8 == 4 and y % 8 == 4:
                colour = IRON_DARK
            plate.putpixel((x, y), colour + (255,))
    plate.save(BLOCK / "solar_receiver_plate.png")

    rim = Image.new("RGBA", (16, 16), IRON + (255,))
    for y in range(16):
        for x in range(16):
            colour = IRON_LIGHT if y % 2 == 0 else IRON_DARK
            rim.putpixel((x, y), colour + (255,))
    rim.save(BLOCK / "solar_receiver_plate_side.png")


def main():
    save_animated("steam_still", vapour(16, 32, 11), 3)
    save_animated("steam_flow", vapour(32, 32, 23), 2)
    receiver()


if __name__ == "__main__":
    main()
