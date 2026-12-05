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
Writes the Aether Jar's five Ponder schematics (see compat/create/JarPonder) into
src/main/resources/assets/altered_aether/ponder/:

- aether_jar_lightning.nbt (5x6x5): a jar at (2,1,2) with a lightning rod on its top.
- aether_jar_copper.nbt (7x4x7): a jar at (1,1,2) on a patch of copper set into the floor at (1..4, 0, 1..3).
- aether_jar_live_rod.nbt (5x4x5): a jar sunk into the floor's front edge at (2,0,0), so its side shows, a lightning
  rod standing up out of it.
- aether_jar_large.nbt (7x5x7): a formed 2x2x2 jar at (2..3, 1..2, 2..3), lightning rods on its back two top blocks
  at (2,3,3) and (3,3,3).
- squall_generator_charging.nbt (7x4x7): a Squall Generator at (3,2,5) on a holystone brick block, facing north (to the
  viewer) down a gap to a lightning rod at (3,2,1) on a jar at (3,1,1).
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
ROD_UP = state("minecraft:lightning_rod", facing="up", powered="false", waterlogged="false")


def b(value):
    return "true" if value else "false"


def jar(top=True, bottom=True, north=True, east=True, south=True, west=True, rod=False):
    """An upright jar block: its place in its jar (all true for a jar on its own) and whether a rod stands on it."""
    return state("altered_aether:aether_jar", charge="0", facing="up", top=b(top), bottom=b(bottom), rod=b(rod),
                 wall_north=b(north), wall_east=b(east), wall_south=b(south), wall_west=b(west))


def as_long(x, y, z):
    """BlockPos.asLong, as a signed long."""
    packed = ((x & 0x3FFFFFF) << 38) | ((z & 0x3FFFFFF) << 12) | (y & 0xFFF)
    return packed - (1 << 64) if packed >= 1 << 63 else packed


def jar_nbt(controller_offset=None, width=1, length=1):
    """A jar's block entity: a controller (no offset) of a width x width x length jar, or a member pointing at one."""
    parts = [tag(8, "id", name("altered_aether:aether_jar")), tag(3, "energy", struct.pack(">i", 0))]
    if controller_offset is not None:
        parts.append(tag(4, "controller", struct.pack(">q", as_long(*controller_offset))))
    elif width * width * length > 1:
        parts += [tag(3, "width", struct.pack(">i", width)), tag(3, "length", struct.pack(">i", length))]
    if width * width * length > 1 or controller_offset is not None:
        parts.append(tag(3, "multi_facing", struct.pack(">i", 1)))  # up
    return compound(*parts)


def plate(blocks, width):
    for x in range(width):
        for z in range(width):
            blocks[(x, 0, z)] = PLATE


# lightning: a jar with a rod on it
blocks, nbt = {}, {}
plate(blocks, 5)
blocks[(2, 1, 2)] = jar(rod=True)
nbt[(2, 1, 2)] = jar_nbt()
blocks[(2, 2, 2)] = ROD_UP
write("aether_jar_lightning.nbt", (5, 6, 5), blocks, nbt)

# copper: a jar on a patch of mixed copper set into the floor
blocks, nbt = {}, {}
plate(blocks, 7)
copper = {
    1: ["cut_copper", "cut_copper", "exposed_cut_copper", "exposed_cut_copper"],
    2: ["copper_block", "cut_copper", "waxed_cut_copper", "exposed_cut_copper"],
    3: ["copper_block", "copper_grate", "cut_copper", "weathered_cut_copper"],
}
for z, row in copper.items():
    for i, block in enumerate(row):
        props = {"waterlogged": "false"} if "grate" in block else {}
        blocks[(1 + i, 0, z)] = state("minecraft:" + block, **props)
blocks[(1, 1, 2)] = jar()
nbt[(1, 1, 2)] = jar_nbt()
write("aether_jar_copper.nbt", (7, 4, 7), blocks, nbt)

# live rod: a jar sunk into the floor, its rod standing up out of it
blocks, nbt = {}, {}
plate(blocks, 5)
blocks[(2, 0, 0)] = jar(rod=True)
nbt[(2, 0, 0)] = jar_nbt()
blocks[(2, 1, 0)] = ROD_UP
write("aether_jar_live_rod.nbt", (5, 4, 5), blocks, nbt)

# large: a formed 2x2x2 jar, rods on its back two top blocks
blocks, nbt = {}, {}
plate(blocks, 7)
corner = (2, 1, 2)
for y in range(2):
    for x in range(2):
        for z in range(2):
            pos = (corner[0] + x, corner[1] + y, corner[2] + z)
            blocks[pos] = jar(top=y == 1, bottom=y == 0, north=z == 0, south=z == 1, west=x == 0, east=x == 1,
                              rod=z == 1)
            nbt[pos] = jar_nbt(width=2, length=2) if pos == corner else jar_nbt((-x, -y, -z))
blocks[(2, 3, 3)] = ROD_UP
blocks[(3, 3, 3)] = ROD_UP
write("aether_jar_large.nbt", (7, 5, 7), blocks, nbt)

# generator: a Squall Generator facing north, to the viewer, at a rod on a jar
blocks, nbt = {}, {}
plate(blocks, 7)
blocks[(3, 1, 5)] = PLATE
blocks[(3, 2, 5)] = state("altered_aether:squall_generator", facing="north", lit="false", powered="false", heat="none")
nbt[(3, 2, 5)] = compound(tag(8, "id", name("altered_aether:squall_generator")))
blocks[(3, 1, 1)] = jar(rod=True)
nbt[(3, 1, 1)] = jar_nbt()
blocks[(3, 2, 1)] = ROD_UP
write("squall_generator_charging.nbt", (7, 4, 7), blocks, nbt)
