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
PLACEHOLDER textures for Liquid Quintessence, to be redrawn by hand: vanilla water's still, flowing and overlay
textures (and their animations) recoloured silvery white, a little more opaque than water.

- block/quintessence_still (+ .mcmeta), block/quintessence_flow (+ .mcmeta), block/quintessence_overlay

The bucket needs no texture: NeoForge's fluid container model fills it from the still texture.

Usage:  python tools/textures/quintessence.py   (overwrites all of them)
"""
import io
import pathlib
import zipfile

from PIL import Image

REPO = pathlib.Path(__file__).resolve().parents[2]
ROOT = REPO / "src/main/resources/assets/altered_aether/textures/block"
VANILLA = REPO / "build/moddev/artifacts/neoforge-21.1.264-client-extra-aka-minecraft-resources.jar"

# water's grey runs from about 157 to 255; these are the silver it maps onto, darkest to brightest
LOW = (176, 181, 196)
MID = (214, 218, 228)
HIGH = (255, 255, 255)
ALPHA = 212


def silver(grey):
    t = max(0.0, min(1.0, (grey - 157) / (255 - 157)))
    if t < 0.5:
        a, b, u = LOW, MID, t / 0.5
    else:
        a, b, u = MID, HIGH, (t - 0.5) / 0.5
    return tuple(round(x + (y - x) * u) for x, y in zip(a, b))


def recolour(img):
    out = Image.new("RGBA", img.size)
    src = img.load()
    dst = out.load()
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = src[x, y]
            dst[x, y] = silver((r + g + b) / 3) + (ALPHA if a else 0,)
    return out


def main():
    ROOT.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(VANILLA) as jar:
        for water, ours in (("water_still", "quintessence_still"), ("water_flow", "quintessence_flow"),
                            ("water_overlay", "quintessence_overlay")):
            base = "assets/minecraft/textures/block/" + water + ".png"
            recolour(Image.open(io.BytesIO(jar.read(base))).convert("RGBA")).save(ROOT / (ours + ".png"))
            try:
                (ROOT / (ours + ".png.mcmeta")).write_bytes(jar.read(base + ".mcmeta"))
            except KeyError:
                pass


if __name__ == "__main__":
    main()
