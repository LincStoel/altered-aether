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

- solar_receiver.nbt (7x7x7): a 2x2x3 receiver at (2..3, 2..4, 2..3), a pipe up into its bottom at (2,1,2) from the
  west, and one out of its top at (3,5,3) to the east.
- zanite_lens.nbt (13x8x13): the receiver at (6,1..6,6), its top at y6 over a field at y1 (radius 10): lenses about
  it aimed at its top, one roofed by holystone, one behind a pane of zanite crystal glass, and one a step too high.
- steam_boiler.nbt (9x6x9): a 3x3x4 fluid tank boiler at (3..5, 2..5, 4..6) over nine blaze burners at y1, a steam
  engine on its north face at (4,3,3) driving a shaft along x at (2..6,3,1), and a pipe into its west face from
  (0..2,3,5).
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


def receiver_state(x, y, z, width, layers):
    """A receiver block's state for its place in the receiver, as SolarReceiverBlock.shaped sets it."""
    b = lambda v: "true" if v else "false"
    return state("altered_aether:solar_receiver", glow="0", bottom=b(y == 0), top=b(y == layers - 1),
                 north=b(z == 0), south=b(z == width - 1), west=b(x == 0), east=b(x == width - 1))


def receiver(blocks, nbt, corner, width, layers):
    """A formed receiver: Ponder never works receivers out, so each block carries its master, as a joined one would."""
    cx, cy, cz = corner
    for y in range(layers):
        for x in range(width):
            for z in range(width):
                pos = (cx + x, cy + y, cz + z)
                lead = pos == corner
                blocks[pos] = receiver_state(x, y, z, width, layers)
                nbt[pos] = compound(tag(8, "id", name("altered_aether:solar_receiver")),
                                    tag(11, "Master", struct.pack(">i", 3) + b"".join(struct.pack(">i", v) for v in corner)),
                                    tag(3, "Width", struct.pack(">i", width if lead else 0)),
                                    tag(3, "Layers", struct.pack(">i", layers if lead else 0)))


def plate(blocks, width):
    for x in range(width):
        for z in range(width):
            blocks[(x, 0, z)] = PLATE


# the receiver
blocks = {}
nbt = {}
plate(blocks, 7)
receiver(blocks, nbt, (2, 2, 2), 2, 3)
blocks[(2, 1, 2)] = pipe("up", "west")
for x in (0, 1):
    blocks[(x, 1, 2)] = pipe("east", "west")
blocks[(3, 5, 3)] = pipe("down", "east")
for x in (4, 5, 6):
    blocks[(x, 5, 3)] = pipe("east", "west")
write("solar_receiver.nbt", (7, 7, 7), blocks, nbt)

# the lens field
blocks = {}
nbt = {}
plate(blocks, 13)
receiver(blocks, nbt, (6, 1, 6), 1, 6)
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

# the steam boiler
def xyz(pos):
    return compound(*(tag(3, k, struct.pack(">i", v)) for k, v in zip("XYZ", pos)))


blocks = {}
nbt = {}
plate(blocks, 9)
for x in (3, 4, 5):
    for z in (4, 5, 6):
        blocks[(x, 1, z)] = state("create:blaze_burner", blaze="smouldering", facing="north")
# a 3x3x4 tank, joined as Create joins one: the low corner leads; LastKnownPos lets Create shift it if placed elsewhere
corner = (3, 2, 4)
for y in range(4):
    for x in range(3):
        for z in range(3):
            pos = (corner[0] + x, corner[1] + y, corner[2] + z)
            blocks[pos] = state("create:fluid_tank", bottom="true" if y == 0 else "false",
                                top="true" if y == 3 else "false", shape="plain")
            parts = [tag(8, "id", name("create:fluid_tank")), tag(10, "LastKnownPos", xyz(pos))]
            if pos == corner:
                parts += [tag(3, "Size", struct.pack(">i", 3)), tag(3, "Height", struct.pack(">i", 4)),
                          tag(1, "Window", bytes([0])),
                          tag(10, "Boiler", compound(tag(3, "Engines", struct.pack(">i", 1))))]
            else:
                parts.append(tag(10, "Controller", xyz(corner)))
            nbt[pos] = compound(*parts)
# the engine on the north face; its shaft two blocks out, across its facing
blocks[(4, 3, 3)] = state("create:steam_engine", face="wall", facing="north", waterlogged="false")
for x in range(2, 7):
    blocks[(x, 3, 1)] = state("create:shaft", axis="x", waterlogged="false")
blocks[(4, 3, 1)] = state("create:powered_shaft", axis="x", waterlogged="false")
nbt[(4, 3, 1)] = compound(tag(8, "id", name("create:powered_shaft")), tag(8, "EngineType", name("create:steam_engine")),
                          tag(10, "EnginePos", xyz((0, 0, 2))), tag(5, "EnginePower", struct.pack(">f", 0.0)),
                          tag(3, "Direction", struct.pack(">i", -1)))
for x in (0, 1, 2):
    blocks[(x, 3, 5)] = pipe("east", "west")
write("steam_boiler.nbt", (9, 6, 9), blocks, nbt)
