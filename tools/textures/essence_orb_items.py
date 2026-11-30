"""Draws the creative orb items' icons: a bright sphere of light with a ring round it (gold for a Wellspring, as the
orb renderer's ring; pale icy blue for a Channel). Run from the repo root."""
import math
from PIL import Image

OUT = "src/main/resources/assets/altered_aether/textures/item/"
RINGS = {"essence_channel": (190, 228, 255), "essence_wellspring": (255, 201, 74)}

for name, ring in RINGS.items():
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r = math.hypot(dx, dy)
            # the ring: a tilted ellipse band
            e = math.hypot(dx / 7.2, dy / 2.6)
            ring_a = max(0.0, 1 - abs(e - 1) * 5) * (0.55 if dy < 0 and r < 4.2 else 1.0)
            core = max(0.0, 1 - r / 4.6)
            glow = max(0.0, 1 - r / 7.5) ** 2 * 0.5
            a = min(1.0, core * 1.6 + glow + ring_a * 0.9)
            if a <= 0.02:
                continue
            w = min(1.0, core * 1.8)
            c = [ring[i] * (1 - w) + 255 * w for i in range(3)] if ring_a > core else [
                255 - (255 - ring[i]) * (1 - w) * 0.6 for i in range(3)]
            px[x, y] = (round(c[0]), round(c[1]), round(c[2]), round(a * 255))
    im.save(OUT + name + ".png")
