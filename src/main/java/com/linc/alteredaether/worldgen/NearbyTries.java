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
package com.linc.alteredaether.worldgen;

import com.linc.alteredaether.AATags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A tagged structure ({@code altered_aether:nearby_tries}) that finds no spot at the chunk its structure set chose
 * tries the chunks round it before giving up. Integrated Aether's outposts want level ground under the whole 3x3
 * chunks round their start, which only about one chunk in forty has among our islands; their own check is kept, it
 * is just asked more than once.
 *
 * <p>The tries are the chunks on a 3-chunk grid out to six from the chosen one, so their 3x3 checks tile its 15x15
 * chunks without overlapping: the nearer eight first, then the outer sixteen, each ring in an order fixed by the seed
 * and chunk. Measured on tall terrain, that takes the cells with a spot from 4% to 22%, where any chunk within five
 * would give 24%. The start stays the chosen chunk's, and its pieces (32 blocks from their own start at most) land
 * within eight chunks of it, which structure references reach. A try goes through
 * {@code findValidGenerationPoint} again, so {@link SiteClearance} judges it as well.
 */
public final class NearbyTries {
    private static final int STEP = 3;
    private static final int[][] INNER = ring(1);
    private static final int[][] OUTER = ring(2);
    private static final long SALT = 0x6E65_6172_6279L;
    /** Set while a try runs, so the try doesn't itself try round its own chunk. */
    private static final ThreadLocal<Boolean> TRYING = ThreadLocal.withInitial(() -> false);
    private static final AtomicInteger TRIED = new AtomicInteger();
    private static final AtomicInteger FOUND = new AtomicInteger();

    private NearbyTries() {
    }

    /** A spot in a chunk round the context's, for a tagged structure that found none in its own; otherwise none. */
    public static Optional<Structure.GenerationStub> retry(Structure structure, Structure.GenerationContext context) {
        if (TRYING.get() || !SiteClearance.applies(structure, context, AATags.NEARBY_TRIES)) {
            return Optional.empty();
        }
        ChunkPos chunk = context.chunkPos();
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(context.seed() ^ SALT, chunk.x, chunk.z);
        TRIED.incrementAndGet();
        TRYING.set(true);
        try {
            for (int[][] ring : new int[][][]{INNER, OUTER}) {
                for (int index : shuffled(ring.length, random)) {
                    ChunkPos at = new ChunkPos(chunk.x + ring[index][0], chunk.z + ring[index][1]);
                    Optional<Structure.GenerationStub> point = structure.findValidGenerationPoint(
                            new Structure.GenerationContext(context.registryAccess(), context.chunkGenerator(),
                                    context.biomeSource(), context.randomState(), context.structureTemplateManager(),
                                    context.seed(), at, context.heightAccessor(), context.validBiome()));
                    if (point.isPresent()) {
                        FOUND.incrementAndGet();
                        return point;
                    }
                }
            }
            return Optional.empty();
        } finally {
            TRYING.set(false);
        }
    }

    /** The grid points {@code n} steps out (the square's edge), as chunk offsets. */
    private static int[][] ring(int n) {
        java.util.List<int[]> points = new java.util.ArrayList<>();
        for (int i = -n; i <= n; i++) {
            for (int j = -n; j <= n; j++) {
                if (Math.max(Math.abs(i), Math.abs(j)) == n) {
                    points.add(new int[]{i * STEP, j * STEP});
                }
            }
        }
        return points.toArray(int[][]::new);
    }

    private static int[] shuffled(int length, WorldgenRandom random) {
        int[] order = new int[length];
        for (int i = 0; i < length; i++) {
            order[i] = i;
        }
        for (int i = length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int swap = order[i];
            order[i] = order[j];
            order[j] = swap;
        }
        return order;
    }

    /** Chunks whose own spot failed and that tried round, since the game started, for the debug tools. */
    public static int tried() {
        return TRIED.get();
    }

    /** Of {@link #tried()}, those that found a spot. */
    public static int found() {
        return FOUND.get();
    }
}
