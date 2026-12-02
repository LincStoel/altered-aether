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
Writes the solar plant's three Ponder schematics (see compat/create/solar/SolarPonder) into
src/main/resources/assets/altered_aether/ponder/:

- solar_receiver.nbt (7x7x7): a one-wide receiver at (3,1..5,3), a controller under four casings, with a pipe into
  its west face and one out of its east face.
- zanite_lens.nbt (13x8x13): the receiver at (6,1..6,6), its top at y6 over a field at y1 (radius 10): lenses about
  it aimed at its top, one roofed by holystone, one behind a pane of zanite crystal glass, and one a step too high.
- steam_coil.nbt (7x4x7): a steam coil at (3,1,3) under a fluid tank with a steam engine on its east side, a pipe
  into the coil's west face and one out of its south face.
"""
import gzip
import pathlib
import struct

DATA_VERSION = 3955  # Minecraft 1.21.1
OUT = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources/assets/altered_aether/ponder"


def name(text):
    raw = text.encode("utf-8")
    return struct.pack(">H", len(raw)) + raw


def tag(kind, key, payload):
    return bytes([kind]) + name(key) + payload


def compound(*entries):
    return b"".join(entries) + b"\x00"


def int_list(values):
    return bytes([3]) + struct.pack(">i", len(values)) + b"".join(struct.pack(">i", v) for v in values)


def compound_list(items):
    return bytes([10]) + struct.pack(">i", len(items)) + b"".join(items)


def empty_list():
    return bytes([0]) + struct.pack(">i", 0)


def state(block, **properties):
    entries = [tag(8, "Name", name(block))]
    if properties:
        entries.append(tag(10, "Properties", compound(*(tag(8, k, name(v)) for k, v in sorted(properties.items())))))
    return compound(*entries)


def pipe(*open_sides):
    sides = {side: "false" for side in ("north", "south", "east", "west", "up", "down")}
    for side in open_sides:
        sides[side] = "true"
    return state("create:fluid_pipe", waterlogged="false", **sides)


def lens_nbt(target):
    """A lens's block entity, aimed at {@code target}."""
    return compound(tag(8, "id", name("altered_aether:zanite_lens")),
                    *(tag(6, key, struct.pack(">d", value)) for key, value in zip(("TargetX", "TargetY", "TargetZ"), target)))


def write(file, size, blocks, nbt=None):
    """{@code blocks} maps (x, y, z) to a block state compound; {@code nbt} maps some of them to block entity data."""
    nbt = nbt or {}
    palette = []
    entries = []
    for pos, block in sorted(blocks.items()):
        if block not in palette:
            palette.append(block)
        parts = [tag(9, "pos", int_list(list(pos))), tag(3, "state", struct.pack(">i", palette.index(block)))]
        if pos in nbt:
            parts.append(tag(10, "nbt", nbt[pos]))
        entries.append(compound(*parts))
    root = tag(10, "", compound(
        tag(3, "DataVersion", struct.pack(">i", DATA_VERSION)),
        tag(9, "size", int_list(list(size))),
        tag(9, "palette", compound_list(palette)),
        tag(9, "blocks", compound_list(entries)),
        tag(9, "entities", empty_list()),
    ))
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / file).write_bytes(gzip.compress(root))
    print(OUT / file)


PLATE = state("aether:holystone_bricks")
CONTROLLER = state("altered_aether:solar_receiver_controller", glow="0")
CASING = state("altered_aether:solar_casing", glow="0")


def plate(blocks, width):
    for x in range(width):
        for z in range(width):
            blocks[(x, 0, z)] = PLATE


# the receiver
blocks = {}
plate(blocks, 7)
blocks[(3, 1, 3)] = CONTROLLER
for y in range(2, 6):
    blocks[(3, y, 3)] = CASING
for x in (0, 1, 2):
    blocks[(x, 1, 3)] = pipe("east", "west")
for x in (4, 5, 6):
    blocks[(x, 1, 3)] = pipe("east", "west")
write("solar_receiver.nbt", (7, 7, 7), blocks)

# the lens field
blocks = {}
nbt = {}
plate(blocks, 13)
blocks[(6, 1, 6)] = CONTROLLER
for y in range(2, 7):
    blocks[(6, y, 6)] = CASING
target = (6.5, 6.5, 6.5)
LENS = state("altered_aether:zanite_lens")
lenses = [(3, 6), (9, 6), (6, 3), (6, 9), (4, 4), (8, 8), (4, 8), (8, 4), (2, 3), (10, 9), (3, 10), (10, 2)]
for x, z in lenses:
    blocks[(x, 1, z)] = LENS
    nbt[(x, 1, z)] = lens_nbt(target)
# roofed: no sky
blocks[(1, 1, 6)] = LENS
for y in (2, 3, 4):
    blocks[(1, y, 6)] = state("aether:holystone_bricks") if y == 4 else state("minecraft:air")
blocks[(1, 2, 6)] = state("aether:holystone_brick_wall", east="none", north="none", south="none", up="true",
                          waterlogged="false", west="none")
blocks[(1, 3, 6)] = state("aether:holystone_brick_wall", east="none", north="none", south="none", up="true",
                          waterlogged="false", west="none")
# behind glass: still counts
blocks[(11, 1, 6)] = LENS
nbt[(11, 1, 6)] = lens_nbt(target)
blocks[(10, 2, 6)] = state("altered_aether:zanite_crystal_glass")
# a step too high: not in the field
blocks[(6, 1, 11)] = PLATE
blocks[(6, 2, 11)] = LENS
write("zanite_lens.nbt", (13, 8, 13), blocks, nbt)

# the steam coil
blocks = {}
plate(blocks, 7)
blocks[(3, 1, 3)] = state("altered_aether:steam_coil", heat="0")
blocks[(3, 2, 3)] = state("create:fluid_tank", bottom="true", top="true", shape="window")
blocks[(4, 2, 3)] = state("create:steam_engine", face="wall", facing="east", waterlogged="false")
for x in (0, 1, 2):
    blocks[(x, 1, 3)] = pipe("east", "west")
for z in (4, 5, 6):
    blocks[(3, 1, z)] = pipe("north", "south")
write("steam_coil.nbt", (7, 4, 7), blocks)
