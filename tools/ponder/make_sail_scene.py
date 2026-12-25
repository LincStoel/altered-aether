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
Writes the Aether sail's Ponder schematic (see compat/sail/SailPonder):
src/main/resources/assets/altered_aether/ponder/aether_sail.nbt.

A 12x7x12 scene on a holystone-brick plate: a skyroot hull floating at (4..7, 2, 6..9) with its bow at (5..6, 2, 5),
a lever on the deck at (4,3,7), and a sheet of sixteen still sails across the hull at (4..7, 3..6, 8), facing north.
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
blocks = {}
nbt = {}
for x in range(12):
    for z in range(12):
        blocks[(x, 0, z)] = PLATE
for x in range(4, 8):
    for z in range(6, 10):
        blocks[(x, 2, z)] = state("aether:skyroot_planks")
for x in (5, 6):
    blocks[(x, 2, 5)] = state("aether:skyroot_planks")
for x in range(4, 8):
    for y in range(3, 7):
        blocks[(x, y, 8)] = state("altered_aether:aether_sail", facing="north", lit="false")
        nbt[(x, y, 8)] = entity("altered_aether:aether_sail")
blocks[(4, 3, 7)] = state("minecraft:lever", face="floor", facing="north", powered="false")
write("aether_sail.nbt", (12, 7, 12), blocks, nbt)
