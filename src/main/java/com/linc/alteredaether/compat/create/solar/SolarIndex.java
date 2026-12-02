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
package com.linc.alteredaether.compat.create.solar;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.function.LongConsumer;

/**
 * The loaded zanite lenses and solar receivers of each level, so a receiver finds its field without scanning blocks. A
 * lens joins when its block entity loads and leaves when it is removed or its chunk unloads, so only loaded lenses are
 * ever counted; a receiver joins while it is a master. Server side only.
 */
public final class SolarIndex {
    private static final Map<ResourceKey<Level>, SolarIndex> LEVELS = new HashMap<>();

    /** Lens positions by chunk. */
    private final Long2ObjectOpenHashMap<LongOpenHashSet> lenses = new Long2ObjectOpenHashMap<>();
    /** Receiver masters, with the centre of each one's column as x and z (halves kept as doubles). */
    private final Map<BlockPos, double[]> receivers = new HashMap<>();

    private SolarIndex() {
    }

    public static SolarIndex of(ServerLevel level) {
        return LEVELS.computeIfAbsent(level.dimension(), key -> new SolarIndex());
    }

    void addLens(BlockPos pos) {
        lenses.computeIfAbsent(ChunkPos.asLong(pos), key -> new LongOpenHashSet()).add(pos.asLong());
    }

    void removeLens(BlockPos pos) {
        long chunk = ChunkPos.asLong(pos);
        LongOpenHashSet set = lenses.get(chunk);
        if (set != null && set.remove(pos.asLong()) && set.isEmpty()) {
            lenses.remove(chunk);
        }
    }

    void addReceiver(BlockPos master, int width) {
        receivers.put(master.immutable(), new double[]{master.getX() + width / 2.0, master.getZ() + width / 2.0});
    }

    void removeReceiver(BlockPos master) {
        receivers.remove(master);
    }

    /** Every indexed lens whose column is within {@code radius} blocks across of {@code x, z}, as packed positions. */
    void lensesNear(double x, double z, int radius, LongConsumer action) {
        int minChunkX = ((int) Math.floor(x) - radius) >> 4;
        int maxChunkX = ((int) Math.floor(x) + radius) >> 4;
        int minChunkZ = ((int) Math.floor(z) - radius) >> 4;
        int maxChunkZ = ((int) Math.floor(z) + radius) >> 4;
        double reach = (double) radius * radius;
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                LongSet set = lenses.get(ChunkPos.asLong(cx, cz));
                if (set == null) {
                    continue;
                }
                set.forEach((long packed) -> {
                    if (horizontal(packed, x, z) <= reach) {
                        action.accept(packed);
                    }
                });
            }
        }
    }

    /**
     * The receiver nearest the lens at {@code packed} across (ties to the lowest position), within {@code radius}; a
     * lens belongs to its nearest receiver only.
     */
    BlockPos nearestReceiver(long packed, int radius) {
        BlockPos best = null;
        double bestDistance = (double) radius * radius;
        for (Map.Entry<BlockPos, double[]> entry : receivers.entrySet()) {
            double distance = horizontal(packed, entry.getValue()[0], entry.getValue()[1]);
            if (distance < bestDistance || distance == bestDistance && best != null
                    && entry.getKey().compareTo(best) < 0) {
                best = entry.getKey();
                bestDistance = distance;
            }
        }
        return best;
    }

    /** Squared distance across from the centre of the block at {@code packed} to {@code x, z}. */
    static double horizontal(long packed, double x, double z) {
        double dx = BlockPos.getX(packed) + 0.5 - x;
        double dz = BlockPos.getZ(packed) + 0.5 - z;
        return dx * dx + dz * dz;
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        LEVELS.clear();
    }
}
