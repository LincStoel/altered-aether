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
The golem tablet screen's small sprites (placeholders, rerun freely until redrawn by hand), in
textures/gui/sprites/golem_tablet/:

- chain_link: an upright iron chain link (5x10), drawn across the gap between two chained cards at both ends.
- stuck: a red exclamation in a dark chip (7x7): the chest holds items with nowhere to go.
- in_use: a small padlock (7x7): open in someone's hands, so the golems leave it alone.
- cut_off: a gravitite golem's face in dark grey (5x7): no golem can get at it. Its band, face and eye greys come
  from the golem's own head texture (the front of its head box), made grey and darkened.
- revert: a counter-clockwise arrow (12x12 icon on the screen's button base).

Usage:  python tools/textures/golem_tablet_gui.py [--preview out.png]
"""
import pathlib
import sys

from PIL import Image

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources/assets/altered_aether/textures/gui/sprites/golem_tablet"

_ = None
DARK = (40, 40, 44, 255)
IRON_D = (96, 100, 108, 255)
IRON = (168, 172, 180, 255)
IRON_L = (222, 226, 232, 255)
RED = (214, 52, 52, 255)
RED_L = (255, 120, 110, 255)
GOLD = (222, 180, 70, 255)
GOLD_L = (250, 222, 120, 255)
WHITE = (240, 240, 240, 255)


def draw(rows, palette):
    h, w = len(rows), len(rows[0])
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            c = palette.get(ch)
            if c:
                img.putpixel((x, y), c)
    return img


SPRITES = {
    "chain_link": (["  #  ".replace(" ", "."),
                    ".#l#.",
                    "#l.d#",
                    "#l.d#",
                    "#l.d#",
                    "#l.d#",
                    "#l.d#",
                    "#l.d#",
                    ".#d#.",
                    "..#.."],
                   {"#": DARK, "l": IRON_L, "d": IRON_D, ".": None}),
    "stuck": ([".###.",
               "#rRr#",
               "#rRr#",
               "#rRr#",
               "#rrr#",
               "#rRr#",
               ".###."],
              {"#": DARK, "r": RED, "R": WHITE, ".": None}),
    "in_use": (["..#..",
                ".#.#.",
                ".#.#.",
                "#####",
                "#gGg#",
                "#ggg#",
                "#####"],
               {"#": DARK, "g": GOLD, "G": GOLD_L, ".": None}),
    "cut_off": ([".###.",
                 "#bbb#",
                 "#fff#",
                 "#efe#",
                 "#fff#",
                 "#fff#",
                 ".###."],
                None),  # palette from the golem's face: see golem_face()
    "revert": (["............",
                "...#........",
                "..##........",
                ".#######....",
                "..##....#...",
                "...#.....#..",
                "..........#.",
                "..........#.",
                ".........#..",
                ".....####...",
                "............",
                "............"],
               {"#": WHITE, ".": None}),
}


GOLEM = OUT.parents[2] / "entity/mobs/gravitite_golem/gravitite_golem.png"
#: The front of the golem's head box (GravititeGolemModel: texOffs 42,3, 12x14x10), and in it the gem band's rows,
#: plain face and eyes.
HEAD_FRONT = (52, 13, 64, 27)
BAND_ROWS, FACE_BOX, EYES = (4, 5), (3, 9, 9, 13), ((1, 8), (2, 8), (9, 8), (10, 8))
#: How much darker than the golem's own greys the icon is.
DARKEN = 0.55


def golem_face():
    """The cut-off icon's palette: the golem's band, face and eyes, grey and darkened, in a dark outline."""
    head = Image.open(GOLEM).convert("RGBA").crop(HEAD_FRONT)

    def grey(pixels):
        pixels = list(pixels)
        lum = sum(0.299 * r + 0.587 * g + 0.114 * b for r, g, b, _ in pixels) / len(pixels)
        v = round(lum * DARKEN)
        return v, v, v, 255

    band = grey(head.getpixel((x, y)) for y in BAND_ROWS for x in range(head.width))
    x0, y0, x1, y1 = FACE_BOX
    face = grey(head.getpixel((x, y)) for y in range(y0, y1) for x in range(x0, x1))
    eyes = grey(head.getpixel(p) for p in EYES)
    return {"#": DARK, "b": band, "f": face, "e": eyes, ".": None}


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    images = {}
    for name, (rows, palette) in SPRITES.items():
        img = draw(rows, palette if palette is not None else golem_face())
        img.save(OUT / f"{name}.png")
        images[name] = img
    if "--preview" in sys.argv:
        out = sys.argv[sys.argv.index("--preview") + 1]
        big = Image.new("RGBA", (16 * 8 * len(images), 16 * 8), (120, 120, 120, 255))
        for i, img in enumerate(images.values()):
            big.paste(img.resize((img.width * 8, img.height * 8), Image.NEAREST), (i * 128, 0),
                      img.resize((img.width * 8, img.height * 8), Image.NEAREST))
        big.save(out)


if __name__ == "__main__":
    main()
