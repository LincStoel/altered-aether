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
PLACEHOLDER textures for the Tempest Peaks electricity, to be redrawn by hand. The models lean on the Aether's own
aerogel, skyroot and the vanilla lightning rod for most of their look; these are only the new parts:

- block/aether_jar_foil_0..4: the copper foil round the jar's lower half, as on a real Leyden jar: plain copper when
  empty, then blending toward a glowing blue-white with more sparks at each quarter of charge (drawn full bright).
- block/creative_aether_jar_foil: the full foil, its band purple, for the creative jar.
- block/aerogel_wheel: the aerogel wheel's 24 px disc on a 32 px sheet, so its pixels are the size of any block's.

Usage:  python tools/textures/electricity.py   (overwrites all of them)
"""
import io
import json
import pathlib
import random
import zipfile

from PIL import Image

REPO = pathlib.Path(__file__).resolve().parents[2]
ROOT = REPO / "src/main/resources/assets/altered_aether/textures"
VANILLA = REPO / "build/moddev/artifacts/neoforge-21.1.268-client-extra-aka-minecraft-resources.jar"

SPARK = (255, 244, 170)
HAZE = (150, 215, 255)


def save(img, path, frames=None):
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)
    meta = path.with_suffix(".png.mcmeta")
    if frames:
        meta.write_text(json.dumps({"animation": {"frametime": frames}}, indent=2) + "\n")
    elif meta.exists():
        meta.unlink()


def jar_foil(step):
    """Vanilla's copper block, blended toward a blue-white glow by a quarter per step, with sparks."""
    with zipfile.ZipFile(VANILLA) as jar:
        copper = Image.open(io.BytesIO(jar.read("assets/minecraft/textures/block/copper_block.png"))).convert("RGBA")
    rnd = random.Random(100 + step)
    px = copper.load()
    share = 0.22 * step
    for y in range(16):
        for x in range(16):
            r, g, b, a = px[x, y]
            glow = (int(HAZE[0] * 0.9 + 25), HAZE[1], HAZE[2])
            px[x, y] = (int(r + (glow[0] - r) * share), int(g + (glow[1] - g) * share), int(b + (glow[2] - b) * share), 255)
    for _ in range(3 * step):
        x, y = rnd.randrange(16), rnd.randrange(16)
        px[x, y] = SPARK + (255,)
    return copper


def creative_foil():
    """The full jar's foil with its hue turned purple, the creative jar's band."""
    import colorsys
    img = jar_foil(4)
    px = img.load()
    for y in range(16):
        for x in range(16):
            r, g, b, a = px[x, y]
            h, l, sat = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
            r2, g2, b2 = colorsys.hls_to_rgb(0.78, min(l * 0.9, 0.85), max(sat, 0.55))
            px[x, y] = (int(r2 * 255), int(g2 * 255), int(b2 * 255), a)
    return img


# the Aether's aerogel, dark to light, and its see-through alpha
AEROGEL = [(180, 188, 219), (184, 193, 225), (192, 193, 225), (196, 203, 226), (200, 208, 231), (207, 208, 231)]
AEROGEL_ALPHA = 188


def wheel():
    """Aerogel in soft clumps, as the Aether's block, but 24 px across instead of that 16 px one stretched."""
    rng = random.Random(24)
    cells = 32 // 4
    lattice = [[rng.random() for _ in range(cells)] for _ in range(cells)]
    values = {}
    for y in range(32):
        for x in range(32):
            gx, gy = x // 4, y // 4
            tx, ty = (x % 4 + 0.5) / 4, (y % 4 + 0.5) / 4
            a, b = lattice[gy][gx], lattice[gy][(gx + 1) % cells]
            c, d = lattice[(gy + 1) % cells][gx], lattice[(gy + 1) % cells][(gx + 1) % cells]
            values[x, y] = (a + (b - a) * tx) * (1 - ty) + (c + (d - c) * tx) * ty + rng.uniform(-0.12, 0.12)
    order = sorted(values, key=values.get)
    img = Image.new("RGBA", (32, 32))
    for rank, at in enumerate(order):
        img.putpixel(at, AEROGEL[rank * len(AEROGEL) // len(order)] + (AEROGEL_ALPHA,))
    return img


def main():
    for step in range(1, 5):
        old = ROOT / f"block/aether_jar_charge_{step}.png"
        if old.exists():
            old.unlink()
    for step in range(0, 5):
        save(jar_foil(step), ROOT / f"block/aether_jar_foil_{step}.png")
    save(creative_foil(), ROOT / "block/creative_aether_jar_foil.png")
    save(wheel(), ROOT / "block/aerogel_wheel.png")


if __name__ == "__main__":
    main()
