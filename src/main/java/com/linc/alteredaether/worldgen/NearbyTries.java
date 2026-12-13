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
import com.linc.alteredaether.AlteredAether;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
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
 *
 * <p>The structure set's spacing and exclusion zones were only judged at the chosen chunk, so a try is held to them
 * again first. It is skipped where its pieces could meet those of a neighbouring cell's chosen chunk or any of that
 * chunk's own tries, whichever of them generates, and where the set's exclusion zones (vanilla's and Integrated
 * API's {@code super_exclusion_zone}) forbid its chunk. Those need the level's structure state, which
 * {@link #remember} keeps by random state; without it nothing is tried.
 */
public final class NearbyTries {
    private static final int STEP = 3;
    /** The farthest a try is from its chosen chunk, along either axis. */
    private static final int REACH = 2 * STEP;
    /** Chunks a structure's pieces may reach from its start's, along either axis. */
    private static final int SPREAD = 2;
    private static final int[][] INNER = ring(1);
    private static final int[][] OUTER = ring(2);
    private static final long SALT = 0x6E65_6172_6279L;
    /** Set while a try runs, so the try doesn't itself try round its own chunk. */
    private static final ThreadLocal<Boolean> TRYING = ThreadLocal.withInitial(() -> false);
    private static final AtomicInteger TRIED = new AtomicInteger();
    private static final AtomicInteger FOUND = new AtomicInteger();
    /** Each level's structure state, by the random state its generation contexts carry. */
    private static final Map<RandomState, WeakReference<ChunkGeneratorStructureState>> STATES =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final AtomicBoolean WARNED = new AtomicBoolean();
    /** A placement type's {@code superExclusionZone()} (Integrated API's), or null. */
    private static final ClassValue<Method> SUPER_ZONE = new ClassValue<>() {
        @Override
        protected Method computeValue(Class<?> type) {
            try {
                Method method = type.getMethod("superExclusionZone");
                return method.getReturnType() == Optional.class ? method : null;
            } catch (NoSuchMethodException e) {
                return null;
            }
        }
    };

    private NearbyTries() {
    }

    /** A spot in a chunk round the context's, for a tagged structure that found none in its own; otherwise none. */
    public static Optional<Structure.GenerationStub> retry(Structure structure, Structure.GenerationContext context) {
        if (TRYING.get() || !SiteClearance.applies(structure, context, AATags.NEARBY_TRIES)) {
            return Optional.empty();
        }
        ChunkGeneratorStructureState state = state(context.randomState());
        if (state == null) {
            return Optional.empty();
        }
        List<StructurePlacement> placements = state.getPlacementsForStructure(
                context.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(structure));
        ChunkPos chunk = context.chunkPos();
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(context.seed() ^ SALT, chunk.x, chunk.z);
        TRIED.incrementAndGet();
        TRYING.set(true);
        try {
            for (int[][] ring : new int[][][]{INNER, OUTER}) {
                for (int index : shuffled(ring.length, random)) {
                    ChunkPos at = new ChunkPos(chunk.x + ring[index][0], chunk.z + ring[index][1]);
                    if (!allowed(at, chunk, placements, state, context.seed())) {
                        continue;
                    }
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

    /** Keeps a level's structure state for its tries; see the class notes. */
    public static void remember(RandomState random, ChunkGeneratorStructureState state) {
        STATES.put(random, new WeakReference<>(state));
    }

    private static ChunkGeneratorStructureState state(RandomState random) {
        WeakReference<ChunkGeneratorStructureState> state = STATES.get(random);
        return state == null ? null : state.get();
    }

    /** Whether a try at {@code at}, for the chosen chunk {@code own}, keeps to every placement of the structure. */
    private static boolean allowed(ChunkPos at, ChunkPos own, List<StructurePlacement> placements,
                                   ChunkGeneratorStructureState state, long seed) {
        for (StructurePlacement placement : placements) {
            if (placement instanceof RandomSpreadStructurePlacement spread && nearNeighbour(spread, seed, own, at)) {
                return false;
            }
            if (!placement.applyInteractionsWithOtherStructures(state, at.x, at.z) || superExcluded(placement, state, at)) {
                return false;
            }
        }
        return true;
    }

    /** Whether pieces started at {@code at} could meet those of another cell's chosen chunk, or of one of its tries. */
    private static boolean nearNeighbour(RandomSpreadStructurePlacement spread, long seed, ChunkPos own, ChunkPos at) {
        int spacing = spread.spacing();
        int reach = (REACH + REACH + SPREAD + SPREAD) / spacing + 1;
        int cellX = Math.floorDiv(own.x, spacing), cellZ = Math.floorDiv(own.z, spacing);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                ChunkPos other = spread.getPotentialStructureChunk(seed, (cellX + dx) * spacing, (cellZ + dz) * spacing);
                if (meets(at, other.x, other.z)) {
                    return true;
                }
                for (int[][] ring : new int[][][]{INNER, OUTER}) {
                    for (int[] offset : ring) {
                        if (meets(at, other.x + offset[0], other.z + offset[1])) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static boolean meets(ChunkPos at, int x, int z) {
        return Math.max(Math.abs(at.x - x), Math.abs(at.z - z)) <= SPREAD + SPREAD;
    }

    /**
     * Whether Integrated API's {@code super_exclusion_zone} forbids the chunk: any of its other sets places within
     * its chunk count. (Its {@code allowed_chunk_count} never forbids anything.) Read by reflection, as Integrated API
     * is optional; if that fails the chunk counts as forbidden.
     */
    private static boolean superExcluded(StructurePlacement placement, ChunkGeneratorStructureState state, ChunkPos at) {
        Method getter = SUPER_ZONE.get(placement.getClass());
        if (getter == null) {
            return false;
        }
        try {
            Optional<?> zone = (Optional<?>) getter.invoke(placement);
            if (zone.isEmpty()) {
                return false;
            }
            Object value = zone.get();
            @SuppressWarnings("unchecked")
            HolderSet<StructureSet> others = (HolderSet<StructureSet>) value.getClass().getMethod("otherSet").invoke(value);
            int count = (Integer) value.getClass().getMethod("chunkCount").invoke(value);
            for (Holder<StructureSet> other : others) {
                if (state.hasStructureChunkInRange(other, at.x, at.z, count)) {
                    return true;
                }
            }
            return false;
        } catch (ReflectiveOperationException | ClassCastException e) {
            if (!WARNED.getAndSet(true)) {
                AlteredAether.LOGGER.warn("Couldn't read a super exclusion zone from {}; no nearby tries for it", placement, e);
            }
            return true;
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
