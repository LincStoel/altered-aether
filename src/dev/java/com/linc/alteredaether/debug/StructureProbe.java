/*
 * Altered Aether
 * Copyright (C) 2026 Linc Stoel
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later
 * version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not, see
 * <https://www.gnu.org/licenses/>.
 */
package com.linc.alteredaether.debug;

import com.linc.alteredaether.AlteredAether;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dev: {@code -PaaProbe=x,z;x,z} prints, for each structure start near those points in the Aether (from the saved
 * chunks), its pieces, and under each piece's middle and corners: the ground the generator predicts (what a
 * structure's placement saw), the ground actually there, the structure's own lowest solid block, and the first solid
 * block under that.
 */
final class StructureProbe {
    private static final int REACH = 3;

    private StructureProbe() {
    }

    static void run(ServerLevel level, String spec) {
        List<String> lines = new ArrayList<>();
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        var randomState = level.getChunkSource().randomState();
        Map<StructureStart, String> seen = new LinkedHashMap<>();
        for (String point : spec.split(";")) {
            String[] xz = point.split(",");
            int x = Integer.parseInt(xz[0].trim()), z = Integer.parseInt(xz[1].trim());
            ChunkPos centre = new ChunkPos(new BlockPos(x, 0, z));
            for (int cx = centre.x - REACH; cx <= centre.x + REACH; cx++) {
                for (int cz = centre.z - REACH; cz <= centre.z + REACH; cz++) {
                    level.getChunk(cx, cz).getAllReferences().forEach((structure, refs) -> {
                        var key = structures.getKey(structure);
                        if (key == null || key.getNamespace().equals("minecraft") || key.getNamespace().equals(AlteredAether.MOD_ID)) {
                            return;
                        }
                        for (long ref : refs) {
                            ChunkPos at = new ChunkPos(ref);
                            StructureStart start = level.getChunk(at.x, at.z).getStartForStructure(structure);
                            if (start != null && start.isValid() && !seen.containsKey(start)) {
                                seen.put(start, key + " near " + x + "," + z);
                            }
                        }
                    });
                }
            }
        }
        seen.forEach((start, name) -> {
            BoundingBox box = start.getBoundingBox();
            lines.add(String.format("%s: start chunk %s, box %d,%d,%d .. %d,%d,%d", name, start.getChunkPos(),
                    box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()));
            for (StructurePiece piece : start.getPieces()) {
                BoundingBox b = piece.getBoundingBox();
                String element = piece instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece pool
                        ? pool.getElement().toString() : piece.getClass().getSimpleName();
                lines.add(String.format("  piece y %d..%d x %d..%d z %d..%d  %s", b.minY(), b.maxY(), b.minX(), b.maxX(),
                        b.minZ(), b.maxZ(), element.length() > 110 ? element.substring(0, 110) : element));
                for (int out : new int[]{2, 5, 9}) {
                    List<Integer> ring = new ArrayList<>();
                    for (int t = 0; t <= 4; t++) {
                        int x = b.minX() + (b.maxX() - b.minX()) * t / 4, z = b.minZ() + (b.maxZ() - b.minZ()) * t / 4;
                        ring.add(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, b.minZ() - out) - 1);
                        ring.add(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, b.maxZ() + out) - 1);
                        ring.add(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.minX() - out, z) - 1);
                        ring.add(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.maxX() + out, z) - 1);
                    }
                    lines.add(String.format("    ground %d outside the piece: %s", out, ring));
                }
                int[][] columns = {{(b.minX() + b.maxX()) / 2, (b.minZ() + b.maxZ()) / 2}, {b.minX() + 1, b.minZ() + 1},
                        {b.maxX() - 1, b.minZ() + 1}, {b.minX() + 1, b.maxZ() - 1}, {b.maxX() - 1, b.maxZ() - 1}};
                for (int[] c : columns) {
                    int predicted = generator.getBaseHeight(c[0], c[1], Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
                    int lowest = Integer.MIN_VALUE;
                    for (int y = b.minY(); y <= b.maxY(); y++) {
                        if (solid(level, c[0], y, c[1])) {
                            lowest = y;
                            break;
                        }
                    }
                    int below = level.getMinBuildHeight() - 1;
                    for (int y = (lowest == Integer.MIN_VALUE ? b.minY() : lowest) - 1; y > level.getMinBuildHeight(); y--) {
                        if (solid(level, c[0], y, c[1])) {
                            below = y;
                            break;
                        }
                    }
                    lines.add(String.format("    column %d,%d: predicted ground %d, surface now %d, structure's lowest solid %s,"
                                    + " solid under it %d", c[0], c[1], predicted,
                            level.getHeight(Heightmap.Types.WORLD_SURFACE, c[0], c[1]) - 1,
                            lowest == Integer.MIN_VALUE ? "none" : String.valueOf(lowest), below));
                }
            }
        });
        lines.forEach(line -> AlteredAether.LOGGER.info("Probe: {}", line));
    }

    /**
     * {@code -PaaProbeFind=x,z;id;id}: the nearest start of each structure from x,z, with its box, its true highest
     * and lowest blocks (a 2-block grid over the box), and the aercloud blocks within 48 of it by height.
     */
    static void find(ServerLevel level, String spec) {
        String[] parts = spec.split(";");
        String[] xz = parts[0].split(",");
        BlockPos from = new BlockPos(Integer.parseInt(xz[0].trim()), 64, Integer.parseInt(xz[1].trim()));
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for (int i = 1; i < parts.length; i++) {
            var holder = structures.getHolder(net.minecraft.resources.ResourceLocation.parse(parts[i].trim())).orElse(null);
            if (holder == null) {
                AlteredAether.LOGGER.info("Probe: no structure {}", parts[i]);
                continue;
            }
            var found = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                    net.minecraft.core.HolderSet.direct(holder), from, 100, false);
            if (found == null) {
                AlteredAether.LOGGER.info("Probe: {} not found", parts[i]);
                continue;
            }
            ChunkPos chunk = new ChunkPos(found.getFirst());
            StructureStart start = level.getChunk(chunk.x, chunk.z).getStartForStructure(holder.value());
            if (start == null || !start.isValid()) {
                AlteredAether.LOGGER.info("Probe: {} at {} has no start", parts[i], chunk);
                continue;
            }
            BoundingBox box = start.getBoundingBox();
            int top = Integer.MIN_VALUE, bottom = Integer.MAX_VALUE;
            for (int x = box.minX(); x <= box.maxX(); x++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    level.getChunk(x >> 4, z >> 4);
                    boolean inPiece = false;
                    for (StructurePiece piece : start.getPieces()) {
                        BoundingBox b = piece.getBoundingBox();
                        inPiece |= x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ();
                    }
                    if (!inPiece) {
                        continue;
                    }
                    for (int y = box.maxY(); y >= box.minY(); y--) {
                        if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) {
                            top = Math.max(top, y);
                            break;
                        }
                    }
                    for (int y = box.minY(); y <= box.maxY(); y++) {
                        if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) {
                            bottom = Math.min(bottom, y);
                            break;
                        }
                    }
                }
            }
            java.util.TreeMap<Integer, Integer> clouds = new java.util.TreeMap<>();
            java.util.TreeMap<Integer, Integer> cloudBiome = new java.util.TreeMap<>();
            for (int x = box.minX() - 48; x <= box.maxX() + 48; x += 4) {
                for (int z = box.minZ() - 48; z <= box.maxZ() + 48; z += 4) {
                    level.getChunk(x >> 4, z >> 4);
                    for (int y = level.getMinBuildHeight(); y < level.getMaxBuildHeight(); y++) {
                        BlockPos pos = new BlockPos(x, y, z);
                        String block = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                                .getKey(level.getBlockState(pos).getBlock()).getPath();
                        if (block.endsWith("aercloud")) {
                            clouds.merge(y, 1, Integer::sum);
                            if (level.getBiome(pos).unwrapKey().map(k -> k.location().getPath().contains("cloud")).orElse(false)) {
                                cloudBiome.merge(y, 1, Integer::sum);
                            }
                        }
                    }
                }
            }
            AlteredAether.LOGGER.info("Probe: {} start {}, box y {}..{} x {}..{} z {}..{}, blocks y {}..{}, {} pieces",
                    parts[i], chunk, box.minY(), box.maxY(), box.minX(), box.maxX(), box.minZ(), box.maxZ(), bottom, top,
                    start.getPieces().size());
            AlteredAether.LOGGER.info("Probe:   aercloud blocks within 48 by y: {}", clouds);
            AlteredAether.LOGGER.info("Probe:   of them in a cloud biome: {}", cloudBiome);
        }
        AlteredAether.LOGGER.info("Probe: floating heights {}", com.linc.alteredaether.worldgen.FloatingHeights.counts());
    }

    private static boolean solid(ServerLevel level, int x, int y, int z) {
        BlockState state = level.getBlockState(new BlockPos(x, y, z));
        return !state.isAir() && !state.canBeReplaced();
    }
}
