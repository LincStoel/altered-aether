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
Writes the essence circle's three Ponder schematics, and Liquid Quintessence's one, (see compat/create/EssencePonder) into
src/main/resources/assets/altered_aether/ponder/:

- essence_circle.nbt (13x4x13): an Essence Channel at (6,2,6) and eight empty capstones level with it, each on a
  polished celezite block: north and south 4 out at (6,2,2) and (6,2,10), east and west 5 out at (11,2,6) and
  (1,2,6), the diagonals 3 out each way at (9,2,3), (9,2,9), (3,2,9) and (3,2,3).
- essence_charging.nbt (11x6x11): a Channel at (5,4,5) in a full circle of gemmed capstones on three-block pillars
  (cardinals 3 out, diagonals 2), an essence plinth under it at (5,1,5), Aether Jars with lightning rods on them at
  (8,1,1) and (0,1,4) inside the reach, and one at (0,1,0) beyond it.
- essence_infusion.nbt (11x7x11): a Channel at (5,5,5) in a full circle of capstones holding enchanted gravitite, on
  four-block pillars (cardinals 4 out, diagonals 3), and an essence plinth four blocks below it at (5,1,5).
- quintessence_generators.nbt (7x4x7): a two-layer skyroot floor with a one-wide channel cut along z=2 from x=1 to
  x=5, a notch through the floor in front of its middle (x=2..4, z=0..1) and a pillar at (3,2..3,3) to pour from.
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


def entity(block_entity, *entries):
    return compound(tag(8, "id", name(block_entity)), *entries)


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
# under the orb, whose translucent white light and rings are lost on the pale bricks
DARK_PLATE = state("aether:skyroot_planks")
PILLAR = state("altered_aether:polished_celezite")
# the orb's grade only: Ponder never runs the server side, so the scene hands it its circle as the server would
ORB_NBT = entity("altered_aether:essence_orb", tag(6, "grade", struct.pack(">d", 0.5)))


def capstone(gem="none", matched=False):
    return state("altered_aether:essence_capstone", gem=gem, matched="true" if matched else "false", near="true")


def plate(blocks, width):
    for x in range(width):
        for z in range(width):
            blocks[(x, 0, z)] = DARK_PLATE


# the circle: empty capstones, gemmed one by one in the scene
blocks = {}
nbt = {}
plate(blocks, 13)
blocks[(6, 2, 6)] = state("altered_aether:essence_channel")
nbt[(6, 2, 6)] = ORB_NBT
for x, z in [(6, 2), (6, 10), (11, 6), (1, 6), (9, 3), (9, 9), (3, 9), (3, 3)]:
    blocks[(x, 1, z)] = PILLAR
    blocks[(x, 2, z)] = capstone()
    nbt[(x, 2, z)] = entity("altered_aether:essence_capstone")
write("essence_circle.nbt", (13, 4, 13), blocks, nbt)

# charging: a full circle over a plinth and jars
blocks = {}
nbt = {}
plate(blocks, 11)
blocks[(5, 4, 5)] = state("altered_aether:essence_channel")
nbt[(5, 4, 5)] = ORB_NBT
gems = {(5, 2): "zanite", (5, 8): "zanite", (8, 5): "gravitite", (2, 5): "gravitite",
        (7, 3): "ambrosium", (7, 7): "ambrosium", (3, 7): "ambrosium", (3, 3): "ambrosium"}
for (x, z), gem in gems.items():
    for y in (1, 2, 3):
        blocks[(x, y, z)] = PILLAR
    blocks[(x, 4, z)] = capstone(gem, True)
    nbt[(x, 4, z)] = entity("altered_aether:essence_capstone")
blocks[(5, 1, 5)] = state("altered_aether:essence_plinth")
nbt[(5, 1, 5)] = entity("altered_aether:essence_plinth")
for x, z in [(8, 1), (0, 4), (0, 0)]:
    blocks[(x, 1, z)] = state("altered_aether:aether_jar", charge="0", facing="up", rod="true")
    blocks[(x, 2, z)] = state("minecraft:lightning_rod", facing="up", powered="false", waterlogged="false")
write("essence_charging.nbt", (11, 6, 11), blocks, nbt)

# infusion: an all-gravitite circle over a plinth a few blocks down
blocks = {}
nbt = {}
plate(blocks, 11)
blocks[(5, 5, 5)] = state("altered_aether:essence_channel")
nbt[(5, 5, 5)] = ORB_NBT
for x, z in [(5, 1), (8, 2), (9, 5), (8, 8), (5, 9), (2, 8), (1, 5), (2, 2)]:
    for y in (1, 2, 3, 4):
        blocks[(x, y, z)] = PILLAR
    blocks[(x, 5, z)] = capstone("gravitite", True)
    nbt[(x, 5, z)] = entity("altered_aether:essence_capstone")
blocks[(5, 1, 5)] = state("altered_aether:essence_plinth")
nbt[(5, 1, 5)] = entity("altered_aether:essence_plinth")
write("essence_infusion.nbt", (11, 7, 11), blocks, nbt)

# quintessence: a skyroot floor with a one-wide channel cut along z=2 from x=1 to x=5, a notch through both layers in
# front of its middle (x=2..4, z=0..1) so the block under (3,1,2), where the stone sets, shows from the side, and a
# two-block pillar at (3,2..3,3) behind it to pour from; the scene pours the fluids in and swaps that block
FLOOR = state("aether:skyroot_planks")
blocks = {}
for x in range(7):
    for z in range(7):
        notch = 2 <= x <= 4 and z <= 1
        if not notch:
            blocks[(x, 0, z)] = FLOOR
            if not (z == 2 and 1 <= x <= 5):
                blocks[(x, 1, z)] = FLOOR
blocks[(3, 2, 3)] = PLATE
blocks[(3, 3, 3)] = PLATE
write("quintessence_generators.nbt", (7, 4, 7), blocks)
