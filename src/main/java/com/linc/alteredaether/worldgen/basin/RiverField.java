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
package com.linc.alteredaether.worldgen.basin;

import com.linc.alteredaether.config.AACommonConfig;
import com.linc.alteredaether.worldgen.WorldgenConfig;
import com.linc.alteredaether.worldgen.CellCache;
import com.linc.alteredaether.worldgen.SiteWarmer;
import com.linc.alteredaether.worldgen.TerrainProbe;
import com.linc.alteredaether.worldgen.grove.GroveField;
import com.linc.alteredaether.worldgen.landmark.LandmarkField;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Every river in one world, as a pure function of the seed, like {@link BasinField}: up to {@link #PER_CELL} to a
 * cell of {@link #CELL}, each wholly inside it and clear of the others, its spring in the Aether Plateau, a Flower Bowl
 * or a Skyroot Meadow, planned against the terrain as it is before any basin or river is cut. The tall Aether's alone.
 *
 * <p>A spring looks round for the two directions nearest an edge or a lake, far enough apart, and sends an arm down
 * each. An arm winds as it goes and stops at the first of: the island's edge (it spills over), a big or deep lake (it
 * flows in at the lake's level), or something it must not cut through (a giant tree, a landmark, a poison pool),
 * where it widens into a pool of its own. Pools on the way take the river through at their own level.
 * {@link RiverProfile} works out each arm's levels from the ground under it.
 */
public final class RiverField {
    static final int CELL = 1536;
    /** The longest an arm may run. */
    static final int MAX_ARM = 300;
    /** The shortest an arm may run. */
    static final int MIN_ARM = 40;
    /**
     * How far a spring keeps inside its cell. A river is planned from anywhere past this, and kept only if all of it
     * (see {@link RiverSite#extent()}) lies inside its own cell, so no cell's rivers reach a neighbour's.
     */
    static final int SPRING_INSET = 64;
    /** How far inside its cell a straight scan must stay for its bearing to count. */
    private static final int SCAN_INSET = 32;
    /** The most rivers in one cell; how many are wanted is rolled per cell against the rarity. */
    static final int PER_CELL = 4;
    /** The least dry ground between two rivers of one cell, beyond their half-widths. */
    private static final double RIVER_GAP = 32;
    /** Blocks between samples down an arm. */
    static final double STEP = 4;
    /**
     * A drop this far within a step is the island's edge, or a ledge on it: the arm ends there and spills over. A
     * plateau terrace's riser (8) is less, and the arm steps down it in falls.
     */
    private static final int EDGE_DROP = 10;
    /** How far ground ahead may rise over the lowest met before the arm bends round it, and the bends it tries. */
    private static final int STEER_RISE = 6;
    private static final double[] STEER_TURNS = {30, -30, 60, -60};
    private static final double STEER_DECAY = 0.92;
    private static final double MAX_BIAS = Math.toRadians(70);
    /** Springs planned per river wanted in a cell. */
    private static final int ATTEMPTS = 16, PAIRS = 3, BEARINGS = 16, SCAN = 16, SPRING_GRID = 48;
    private static final int SCAN_REACH = 220;
    /** Set in a scan's result when the bearing ends at an edge. */
    private static final int EDGE_FLAG = 1 << 20;
    /** How many bearings apart (of {@link #BEARINGS}) the two arms must set out. */
    private static final int MIN_SEPARATION = 6;
    private static final double BASE_CHANCE = 0.8;
    private static final double MIN_HALF = 3, MAX_HALF = 8, MIN_DEPTH = 4, MAX_DEPTH = 8;
    private static final double MIN_POOL = 10, MAX_POOL = 15;
    /** How far a sample keeps from a giant, landmark or stack: room for the pool it may end in. */
    private static final double OBSTACLE_MARGIN = MAX_POOL * BasinSite.MAX_WOBBLE + 8;
    /** How far a grove biome may lie from a sample for its giants to be asked about. */
    private static final int GROVE_LOOK = 48;
    private static final long SALT = 0x5DEECE66DL * 0x2545F4914F6CDD1DL;

    static final Set<String> SPRING_BIOMES = Set.of("altered_aether:aether_plateau", "altered_aether:flower_bowl",
            "aether:skyroot_meadow");
    private static final Set<String> GROVE_BIOMES = Set.of("altered_aether:skyroot_cathedral",
            "altered_aether:nurselog_hollow", "altered_aether:shrouded_forest");

    private static final Map<ResourceKey<Level>, RiverField> FIELDS = new ConcurrentHashMap<>();

    public static void put(ResourceKey<Level> dimension, @Nullable RiverField field) {
        if (field == null) {
            FIELDS.remove(dimension);
        } else {
            FIELDS.put(dimension, field);
        }
    }

    @Nullable
    public static RiverField get(ResourceKey<Level> dimension) {
        return FIELDS.get(dimension);
    }

    private final long seed;
    private final TerrainProbe probe;
    @Nullable
    private final BasinField basins;
    @Nullable
    private final LandmarkField landmarks;
    @Nullable
    private final GroveField groves;
    private final double chance;
    private final CellCache<List<RiverSite>> rivers = new CellCache<>(1 << 9);
    private final Map<String, AtomicInteger> rejections = new ConcurrentHashMap<>();
    private final AtomicLong searchNanos = new AtomicLong(), slowestNanos = new AtomicLong();

    public RiverField(long seed, TerrainProbe probe, @Nullable BasinField basins, @Nullable LandmarkField landmarks,
                      @Nullable GroveField groves) {
        this.seed = seed;
        this.probe = probe;
        this.basins = basins;
        this.landmarks = landmarks;
        this.groves = groves;
        this.chance = WorldgenConfig.get(AACommonConfig.BASIN_ENABLED.get("river"))
                ? BASE_CHANCE / WorldgenConfig.get(AACommonConfig.BASIN_RARITY.get("river")) : 0;
    }

    // ---------------------------------------------------------------------------------------------- queries --

    /**
     * Every river reaching into the given block rectangle. Cells near it not yet searched are queued for searching in
     * the background: a search takes up to a second or so, and the first chunk to ask may well be on the serial
     * structure-start path.
     */
    public List<RiverSite> riversTouching(int minX, int minZ, int maxX, int maxZ) {
        List<RiverSite> found = new ArrayList<>(1);
        if (chance <= 0) {
            return found;
        }
        prefetchAround(minX, minZ, maxX, maxZ);
        // A river lies wholly in its own cell (see SPRING_INSET).
        for (int cx = Math.floorDiv(minX, CELL); cx <= Math.floorDiv(maxX, CELL); cx++) {
            for (int cz = Math.floorDiv(minZ, CELL); cz <= Math.floorDiv(maxZ, CELL); cz++) {
                for (RiverSite site : river(cx, cz)) {
                    if (site.x() + site.extent() >= minX && site.x() - site.extent() <= maxX
                            && site.z() + site.extent() >= minZ && site.z() - site.extent() <= maxZ) {
                        found.add(site);
                    }
                }
            }
        }
        return found;
    }

    /** Every river reaching into a chunk, by its chunk buckets. */
    public List<RiverSite> riversInChunk(int chunkX, int chunkZ) {
        List<RiverSite> found = riversTouching(chunkX << 4, chunkZ << 4, (chunkX << 4) + 15, (chunkZ << 4) + 15);
        found.removeIf(site -> !site.touchesChunk(chunkX, chunkZ));
        return found;
    }

    /**
     * Whether a point is in a river's water, asking only about rivers already found: safe on the server thread (a
     * spawn rule), where a search must never run. A cell not yet searched is searched ahead, and is dry until then.
     */
    public boolean inRiverIfKnown(int x, int y, int z) {
        if (chance <= 0) {
            return false;
        }
        int cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
        List<RiverSite> sites = rivers.getIfPresent(key(cx, cz));
        if (sites == null) {
            // not searched yet this session (its chunks were loaded from disk): search it ahead for next time
            SiteWarmer.warm(this, "river", key(cx, cz), () -> river(cx, cz));
            return false;
        }
        for (RiverSite site : sites) {
            if (site.inWater(x, y, z)) {
                return true;
            }
        }
        return false;
    }

    /** Every river in a cell, searching it here if it hasn't been. */
    public List<RiverSite> riversInCell(int cx, int cz) {
        return river(cx, cz);
    }

    public int cell() {
        return CELL;
    }

    public Map<String, Integer> rejections() {
        Map<String, Integer> out = new java.util.TreeMap<>();
        rejections.forEach((k, v) -> out.put(k, v.get()));
        return out;
    }

    public double searchMillis() {
        return searchNanos.get() / 1e6;
    }

    /** The longest any one cell's search took. */
    public double slowestMillis() {
        return slowestNanos.get() / 1e6;
    }

    private List<RiverSite> river(int cx, int cz) {
        return rivers.get(key(cx, cz), k -> {
            long start = System.nanoTime();
            try {
                return find(cx, cz);
            } finally {
                long took = System.nanoTime() - start;
                searchNanos.addAndGet(took);
                slowestNanos.accumulateAndGet(took, Math::max);
            }
        });
    }

    private static long key(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    // ------------------------------------------------------------------------------------------- prefetching --

    /** How far ahead of the chunks being asked about cells are searched in the background. */
    private static final int PREFETCH_MARGIN = 384;
    /** Per thread, the cell rectangle last prefetched round, so a run of calls in one place queues it once. */
    private static final ThreadLocal<long[]> LAST_PREFETCH =
            ThreadLocal.withInitial(() -> new long[]{Long.MIN_VALUE, 0});

    /**
     * Queues the searches of the cells near the rectangle on {@link SiteWarmer}'s thread: a search takes up to a second
     * or so, and on the shared worldgen pool it would queue ahead of the terrain the features step waits for.
     */
    private void prefetchAround(int minX, int minZ, int maxX, int maxZ) {
        int x0 = Math.floorDiv(minX - PREFETCH_MARGIN, CELL), x1 = Math.floorDiv(maxX + PREFETCH_MARGIN, CELL);
        int z0 = Math.floorDiv(minZ - PREFETCH_MARGIN, CELL), z1 = Math.floorDiv(maxZ + PREFETCH_MARGIN, CELL);
        long[] last = LAST_PREFETCH.get();
        long from = key(x0, z0), to = key(x1, z1);
        if (last[0] == from && last[1] == to) {
            return;
        }
        last[0] = from;
        last[1] = to;
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                long key = key(cx, cz);
                if (rivers.getIfPresent(key) == null) {
                    int fx = cx, fz = cz;
                    SiteWarmer.warm(this, "river", key, () -> river(fx, fz));
                }
            }
        }
    }

    /** The spring biome a search on this thread is planning from, so the report can tell the two apart. */
    private static final ThreadLocal<String> SPRING = ThreadLocal.withInitial(() -> "");

    @Nullable
    private <T> T reject(String reason) {
        rejections.computeIfAbsent(SPRING.get() + reason, k -> new AtomicInteger()).incrementAndGet();
        return null;
    }

    // ------------------------------------------------------------------------------------------- the search --

    private List<RiverSite> find(int cx, int cz) {
        RandomSource random = new XoroshiroRandomSource(BasinField.mix(seed ^ SALT) ^ BasinField.mix(cx * 0x9E3779B97F4A7C15L + cz));
        int wanted = 0;
        for (int i = 0; i < PER_CELL; i++) {
            if (random.nextDouble() < chance) {
                wanted++;
            }
        }
        long salt = random.nextLong();
        if (wanted == 0) {
            return List.of();
        }
        // The plateau, bowls and meadows are a small share of the land, so the cell is looked over on a coarse grid for
        // them (biomes are cached per quart, and cheap beside any terrain probe) and the springs picked among those spots.
        int[] bounds = {cx * CELL, cz * CELL, cx * CELL + CELL, cz * CELL + CELL};
        List<int[]> spots = new ArrayList<>();
        for (int x = bounds[0] + SPRING_INSET; x <= bounds[2] - SPRING_INSET; x += SPRING_GRID) {
            for (int z = bounds[1] + SPRING_INSET; z <= bounds[3] - SPRING_INSET; z += SPRING_GRID) {
                if (SPRING_BIOMES.contains(probe.biomeAt(x, z))) {
                    spots.add(new int[]{x, z});
                }
            }
        }
        if (spots.isEmpty()) {
            reject("spring_biome");
            return List.of();
        }
        List<RiverSite> found = new ArrayList<>(wanted);
        // Only a spring that gets as far as planning counts against the attempts: the meadows are wide, and many of
        // their spots are open sky or off the region, cheap to turn down.
        for (int attempt = 0; attempt < ATTEMPTS * wanted && found.size() < wanted && !spots.isEmpty(); ) {
            int[] spot = spots.remove(random.nextInt(spots.size()));
            int x = spot[0] + random.nextInt(SPRING_GRID) - SPRING_GRID / 2;
            int z = spot[1] + random.nextInt(SPRING_GRID) - SPRING_GRID / 2;
            if (!SPRING_BIOMES.contains(probe.biomeAt(x, z))) {
                reject("spring_biome");
                continue;
            }
            if (nearAny(found, x, z)) {
                reject("spring_taken");
                continue;
            }
            if (probe.regionWeight(x, z) < 0.99) {
                reject("spring_region");
                continue;
            }
            int ground = probe.surface(x, z);
            if (ground == Integer.MIN_VALUE) {
                reject("spring_no_ground");
                continue;
            }
            String biome = probe.biomeAt(x, z);
            SPRING.set(biome.endsWith("plateau") ? "plateau:" : biome.endsWith("meadow") ? "meadow:" : "bowl:");
            RiverSite site = plan(x, z, ground, BasinField.mix(salt + attempt++), bounds);
            if (site != null) {
                if (site.x() - site.extent() < bounds[0] || site.x() + site.extent() > bounds[2]
                        || site.z() - site.extent() < bounds[1] || site.z() + site.extent() > bounds[3]) {
                    reject("out_of_cell");
                } else if (meetsAny(found, site)) {
                    reject("rivers_meet");
                } else {
                    found.add(site);
                }
            }
            SPRING.set("");
        }
        return List.copyOf(found);
    }

    /** Whether a spot lies within reach of a river already found in the cell. */
    private static boolean nearAny(List<RiverSite> found, int x, int z) {
        int m = (int) (MAX_HALF + RIVER_GAP);
        for (RiverSite site : found) {
            if (site.touchesRect(x - m, z - m, x + m, z + m)) {
                return true;
            }
        }
        return false;
    }

    /** Whether a river's water comes within {@link #RIVER_GAP} of any river already found in the cell. */
    private static boolean meetsAny(List<RiverSite> found, RiverSite site) {
        for (RiverSite other : found) {
            if (Math.hypot(site.x() - other.x(), site.z() - other.z()) > site.extent() + other.extent()) {
                continue;
            }
            List<double[]> mine = discs(site), theirs = discs(other);
            for (double[] a : mine) {
                for (double[] b : theirs) {
                    if (Math.hypot(a[0] - b[0], a[1] - b[1]) < a[2] + b[2] + RIVER_GAP) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** A river's water as discs: every sample down its arms at its half-width, and its pools at their widest. */
    private static List<double[]> discs(RiverSite site) {
        List<double[]> out = new ArrayList<>();
        for (RiverSite.Arm arm : site.arms()) {
            for (int i = 0; i < arm.x.length; i++) {
                out.add(new double[]{arm.x[i], arm.z[i], arm.half[i]});
            }
            if (arm.pool != null) {
                out.add(new double[]{arm.pool.x(), arm.pool.z(), arm.pool.radius() * BasinSite.MAX_WOBBLE});
            }
        }
        RiverSite.Pool spring = site.spring();
        out.add(new double[]{spring.x(), spring.z(), spring.radius() * BasinSite.MAX_WOBBLE});
        return out;
    }

    @Nullable
    private RiverSite plan(int x, int z, int ground, long salt, int[] bounds) {
        // How far each bearing runs to an edge or a lake, in a straight line.
        int[] reach = new int[BEARINGS];
        boolean[] edge = new boolean[BEARINGS];
        for (int b = 0; b < BEARINGS; b++) {
            int found = scan(x, z, ground, b * Mth.TWO_PI / BEARINGS, bounds);
            edge[b] = found > 0 && (found & EDGE_FLAG) != 0;
            reach[b] = found > 0 ? found & ~EDGE_FLAG : -1;
        }
        List<int[]> pairs = new ArrayList<>();
        for (int a = 0; a < BEARINGS; a++) {
            for (int b = a + 1; b < BEARINGS; b++) {
                int apart = Math.min(b - a, BEARINGS - (b - a));
                if (apart >= MIN_SEPARATION && reach[a] >= MIN_ARM + SCAN && reach[b] >= MIN_ARM + SCAN) {
                    pairs.add(new int[]{a, b, (edge[a] ? 1 : 0) + (edge[b] ? 1 : 0), Math.min(reach[a], reach[b])});
                }
            }
        }
        if (pairs.isEmpty()) {
            return reject("no_bearings");
        }
        // Arms that spill over an edge first, as the rivers are meant to; then the pairs whose shorter arm is longest,
        // since a spring by the coast would only make a stub of a river.
        pairs.sort((p, q) -> p[2] != q[2] ? Integer.compare(q[2], p[2]) : p[3] != q[3] ? Integer.compare(q[3], p[3])
                : p[0] != q[0] ? Integer.compare(p[0], q[0]) : Integer.compare(p[1], q[1]));
        for (int p = 0; p < Math.min(PAIRS, pairs.size()); p++) {
            int[] pair = pairs.get(p);
            RiverSite site = build(x, z, ground, salt ^ (p * 0x632BE59BD9B4E019L), pair[0], pair[1]);
            if (site != null) {
                return site;
            }
        }
        return null;
    }

    /**
     * The distance along a straight bearing to where an arm would end (an edge, a lake, or something it must stop
     * short of), or -1 if there is none in reach or a wall is. A winding arm runs further than the straight line, so
     * the scan stops well short of {@link #MAX_ARM}.
     */
    private int scan(int x, int z, int ground, double angle, int[] bounds) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        int previous = ground;
        for (int d = SCAN; d <= SCAN_REACH; d += SCAN) {
            int px = x + (int) Math.round(cos * d), pz = z + (int) Math.round(sin * d);
            // An arm that would run out of its cell: the river would be thrown away whole.
            if (px < bounds[0] + SCAN_INSET || px > bounds[2] - SCAN_INSET
                    || pz < bounds[1] + SCAN_INSET || pz > bounds[3] - SCAN_INSET) {
                return -1;
            }
            if (lakeAt(px, pz) != null || obstacle(px, pz) != null) {
                return d;
            }
            int g = probe.surfaceNear(px, pz, previous, previous - EDGE_DROP, previous + RiverProfile.MAX_GORGE + 6);
            if (g == Integer.MIN_VALUE) {
                return d | EDGE_FLAG;
            }
            if (g >= previous + RiverProfile.MAX_GORGE + 6) {
                return -1;
            }
            previous = g;
        }
        return -1;
    }

    /** One arm traced and checked, before its levels are known. */
    private static final class Trace {
        final List<double[]> points = new ArrayList<>();
        final IntListLite ground = new IntListLite();
        final List<RiverProfile.Forced> forced = new ArrayList<>();
        RiverSite.End end;
        String why = "";
        int floor = Integer.MIN_VALUE;
        boolean beyond;
    }

    /** A growable int list, without pulling fastutil's into the trace's signature. */
    private static final class IntListLite {
        int[] values = new int[64];
        int size;

        void add(int v) {
            if (size == values.length) {
                values = java.util.Arrays.copyOf(values, size * 2);
            }
            values[size++] = v;
        }

        int get(int i) {
            return values[i];
        }

        int[] toArray() {
            return java.util.Arrays.copyOf(values, size);
        }
    }

    @Nullable
    private RiverSite build(int x, int z, int ground, long salt, int bearingA, int bearingB) {
        RiverSite.Arm[] arms = new RiverSite.Arm[2];
        Trace[] traces = new Trace[2];
        for (int a = 0; a < 2; a++) {
            double angle = (a == 0 ? bearingA : bearingB) * Mth.TWO_PI / BEARINGS;
            traces[a] = trace(x, z, ground, angle, BasinField.mix(salt + a + 1));
            if (traces[a] == null) {
                return null;
            }
            arms[a] = solve(traces[a], salt, a == 0 ? 1 : -1, Integer.MIN_VALUE);
            if (arms[a] == null) {
                return null;
            }
        }
        // An arm may have had to lower the spring for a staircase; both arms then start from the lower level.
        int springLevel = Math.min(arms[0].level[0], arms[1].level[0]);
        for (int a = 0; a < 2; a++) {
            if (arms[a].level[0] != springLevel) {
                arms[a] = solve(traces[a], salt, a == 0 ? 1 : -1, springLevel);
                if (arms[a] == null || arms[a].level[0] != springLevel) {
                    return reject("spring_level");
                }
            }
        }
        List<double[]> first = null;
        double[] firstHalf = null;
        for (int a = 0; a < 2; a++) {
            RiverSite.Arm arm = arms[a];
            {
            if (first != null && crowded(arm, first, firstHalf)) {
                return reject("arms_meet");
            }
            first = new ArrayList<>();
            for (int i = 0; i < arm.x.length; i++) {
                first.add(new double[]{arm.x[i], arm.z[i]});
            }
            firstHalf = arm.half;
            }
        }
        RandomSource random = new XoroshiroRandomSource(salt);
        double half = arms[0].half[0];
        RiverSite.Pool spring = new RiverSite.Pool(x, z, half + 3, arms[0].depth[0] + 1, arms[0].level[0],
                random.nextDouble() * Mth.TWO_PI, random.nextDouble() * Mth.TWO_PI);
        if (!poolHolds(spring)) {
            return reject("spring_rim");
        }
        return new RiverSite(x, z, salt, arms, spring);
    }

    /** Whether the second arm comes too close to the first anywhere past the spring's pool. */
    private static boolean crowded(RiverSite.Arm arm, List<double[]> other, double[] otherHalf) {
        double clear = arm.half[0] + 3 + 2 * MAX_HALF;
        for (int i = 0; i < arm.x.length; i++) {
            if (Math.hypot(arm.x[i] - arm.x[0], arm.z[i] - arm.z[0]) < clear) {
                continue;
            }
            for (int j = 0; j < other.size(); j++) {
                double[] q = other.get(j);
                if (Math.hypot(q[0] - arm.x[0], q[1] - arm.z[0]) < clear) {
                    continue;
                }
                if (Math.hypot(arm.x[i] - q[0], arm.z[i] - q[1]) < arm.half[i] + otherHalf[j] + 12) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Traces one arm from the spring, winding about a bearing, to where it ends. */
    @Nullable
    private Trace trace(int x, int z, int ground, double bearing, long salt) {
        RandomSource random = new XoroshiroRandomSource(salt);
        double amplitude = Math.toRadians(Mth.lerp(random.nextDouble(), 45, 65));
        double wavelength = Mth.lerp(random.nextDouble(), 70, 140);
        double phase = random.nextDouble() * Mth.TWO_PI;
        long wander = random.nextLong();
        Trace trace = new Trace();
        trace.points.add(new double[]{x + 0.5, z + 0.5});
        trace.ground.add(ground);
        double px = x + 0.5, pz = z + 0.5;
        int previous = ground, low = ground;
        BasinSite joined = null;
        int joinedFrom = -1;
        double s = 0, bias = 0;
        while (true) {
            s += STEP;
            if (s > MAX_ARM) {
                return reject("arm_long");
            }
            bias *= STEER_DECAY;
            double heading = bearing + bias + amplitude * Math.sin(Mth.TWO_PI * s / wavelength + phase)
                    + 0.35 * noise1(wander, s / 50);
            double nx = px + Math.cos(heading) * STEP, nz = pz + Math.sin(heading) * STEP;
            int bx = (int) Math.floor(nx), bz = (int) Math.floor(nz);
            int index = trace.points.size();
            // A lake ends the arm, at the lake's level.
            BasinSite lake = lakeAt(bx, bz);
            if (lake != null) {
                closePool(trace, joined, joinedFrom, index - 1);
                trace.points.add(new double[]{nx, nz});
                trace.ground.add(lake.waterLevel() + 1);
                trace.forced.add(new RiverProfile.Forced(index, index, lake.waterLevel()));
                trace.floor = lake.waterLevel();
                trace.end = RiverSite.End.LAKE;
                break;
            }
            // So does something the river mustn't cut, short of which it pools.
            String blocked = obstacle(bx, bz);
            if (blocked != null) {
                if (joined != null) {
                    return reject("pool_into_obstacle");
                }
                trace.end = RiverSite.End.POOL;
                trace.why = blocked;
                break;
            }
            int g = probe.surfaceNear(bx, bz, previous, previous - EDGE_DROP, previous + RiverProfile.MAX_GORGE + 6);
            if (g == Integer.MIN_VALUE) {
                if (joined != null) {
                    return reject("pool_at_edge");
                }
                // The edge lies somewhere in this step: find the last ground to a block, and run the carve out past it.
                double lastX = px, lastZ = pz;
                for (double t = 1; t < STEP; t += 1) {
                    double qx = px + Math.cos(heading) * t, qz = pz + Math.sin(heading) * t;
                    int q = probe.surfaceNear((int) Math.floor(qx), (int) Math.floor(qz), previous,
                            previous - EDGE_DROP, previous + RiverProfile.MAX_GORGE + 6);
                    if (q == Integer.MIN_VALUE) {
                        break;
                    }
                    lastX = qx;
                    lastZ = qz;
                    previous = Math.min(previous, q);
                }
                if (lastX != px || lastZ != pz) {
                    trace.points.add(new double[]{lastX, lastZ});
                    trace.ground.add(previous);
                }
                trace.beyond = true;
                trace.points.add(new double[]{lastX + Math.cos(heading) * (MAX_HALF + 3),
                        lastZ + Math.sin(heading) * (MAX_HALF + 3)});
                trace.ground.add(previous);
                trace.end = RiverSite.End.EDGE;
                break;
            }
            // Rising ground ahead: bend round it where the ground to one side lies lower, as water would, and keep
            // the bend for a while so the arm goes round the hill rather than back into it.
            // Where every way rises, the lowest is taken, so the arm finds the saddle or the notch in a rim.
            if (g > low + STEER_RISE) {
                double bestTurn = 0;
                for (double turn : STEER_TURNS) {
                    double th = heading + Math.toRadians(turn);
                    double tx = px + Math.cos(th) * STEP, tz = pz + Math.sin(th) * STEP;
                    int qx = (int) Math.floor(tx), qz = (int) Math.floor(tz);
                    int q = probe.surfaceNear(qx, qz, previous, previous - EDGE_DROP,
                            previous + RiverProfile.MAX_GORGE + 6);
                    if (q != Integer.MIN_VALUE && q < g && lakeAt(qx, qz) == null && obstacle(qx, qz) == null) {
                        bestTurn = turn;
                        nx = tx;
                        nz = tz;
                        bx = qx;
                        bz = qz;
                        g = q;
                        if (q <= low + STEER_RISE) {
                            break;
                        }
                    }
                }
                // Held within bounds, or a run of turns the same way would send the arm round in circles.
                bias = Mth.clamp(bias + Math.toRadians(bestTurn) * 0.6, -MAX_BIAS, MAX_BIAS);
            }
            if (g >= previous + RiverProfile.MAX_GORGE + 6) {
                return reject("arm_wall");
            }
            // Pools on the way carry the river through at their own level.
            BasinSite pool = poolAt(bx, bz);
            if (pool != joined) {
                closePool(trace, joined, joinedFrom, index - 1);
                joined = pool;
                joinedFrom = index;
            }
            trace.points.add(new double[]{nx, nz});
            trace.ground.add(g);
            px = nx;
            pz = nz;
            previous = g;
            low = Math.min(low, g);
        }
        closePool(trace, joined, joinedFrom, trace.points.size() - 1);
        if (s < MIN_ARM) {
            return reject("arm_short_" + trace.end.name().toLowerCase() + (trace.why.isEmpty() ? "" : "_" + trace.why));
        }
        return trace;
    }

    private static void closePool(Trace trace, @Nullable BasinSite pool, int from, int to) {
        if (pool != null && to >= from) {
            trace.forced.add(new RiverProfile.Forced(from, to, pool.waterLevel()));
        }
    }

    /** Levels, widths and depths for a traced arm, checked against the banks and the ground under it. */
    @Nullable
    private RiverSite.Arm solve(Trace trace, long salt, int side, int springLevel) {
        int n = trace.points.size();
        int grounded = trace.beyond ? n - 1 : n;
        int[] ground = trace.ground.toArray();
        RiverProfile profile = new RiverProfile();
        List<RiverProfile.Forced> forced = new ArrayList<>(trace.forced);
        if (springLevel != Integer.MIN_VALUE) {
            forced.addFirst(new RiverProfile.Forced(0, 0, springLevel));
        }
        RiverProfile.Result result = profile.solve(java.util.Arrays.copyOf(ground, grounded),
                forced.toArray(RiverProfile.Forced[]::new), trace.floor);
        if (result == null) {
            return reject("profile_" + profile.failure());
        }
        double[] xs = new double[n], zs = new double[n], half = new double[n], depth = new double[n];
        int[] level = java.util.Arrays.copyOf(result.level(), n);
        int[] fall = java.util.Arrays.copyOf(result.fall(), n);
        boolean[] plunge = java.util.Arrays.copyOf(result.plunge(), n);
        boolean[] levee = new boolean[n];
        if (trace.beyond) {
            level[n - 1] = level[n - 2];
        }
        double s = 0;
        for (int i = 0; i < n; i++) {
            double[] p = trace.points.get(i);
            xs[i] = p[0];
            zs[i] = p[1];
            if (i > 0) {
                s += Math.hypot(xs[i] - xs[i - 1], zs[i] - zs[i - 1]);
            }
            double w = 0.5 + 0.5 * noise1(salt ^ 0x77, side * s / 70);
            half[i] = Mth.lerp(w, MIN_HALF, MAX_HALF);
            double d = 0.5 + 0.5 * noise1(salt ^ 0x99, side * s / 55);
            depth[i] = Mth.lerp(0.6 * w + 0.4 * d, MIN_DEPTH, MAX_DEPTH);
        }
        // The banks must stand at the water, or near enough for a levee, and the island must be thick enough under it.
        int checkTo = trace.end == RiverSite.End.EDGE ? grounded - 2 : grounded;
        for (int i = 1; i < checkTo; i++) {
            int prev = Math.max(0, i - 1), next = Math.min(n - 1, i + 1);
            double dx = xs[next] - xs[prev], dz = zs[next] - zs[prev];
            double len = Math.max(1e-6, Math.hypot(dx, dz));
            double nx = -dz / len, nz = dx / len;
            for (int sideOf = -1; sideOf <= 1; sideOf += 2) {
                int bx = (int) Math.floor(xs[i] + nx * sideOf * (half[i] + 3));
                int bz = (int) Math.floor(zs[i] + nz * sideOf * (half[i] + 3));
                int bank = probe.surfaceNear(bx, bz, ground[i], level[i] - 6, ground[i] + RiverProfile.MAX_GORGE + 6);
                if (bank < level[i]) {
                    if (bank != Integer.MIN_VALUE && level[i] - bank <= 2) {
                        levee[i] = true;
                    } else if (!inPool(trace, i)) {
                        return reject("bank_low");
                    }
                }
            }
            int bed = (int) Math.floor(level[i] + 1 - depth[i]) - 4;
            if (!inPool(trace, i) && !probe.solid((int) Math.floor(xs[i]), bed, (int) Math.floor(zs[i]))) {
                return reject("thin_floor");
            }
        }
        RiverSite.Pool pool = null;
        if (trace.end == RiverSite.End.POOL) {
            RandomSource random = new XoroshiroRandomSource(salt ^ side);
            pool = new RiverSite.Pool((int) Math.floor(xs[n - 1]), (int) Math.floor(zs[n - 1]),
                    Mth.lerp(random.nextDouble(), MIN_POOL, MAX_POOL), depth[n - 1] + 2, level[n - 1],
                    random.nextDouble() * Mth.TWO_PI, random.nextDouble() * Mth.TWO_PI);
            if (!poolHolds(pool)) {
                return reject("pool_rim");
            }
        }
        return new RiverSite.Arm(xs, zs, level, fall, half, depth, plunge, levee, grounded, trace.end, pool);
    }

    private static boolean inPool(Trace trace, int i) {
        for (RiverProfile.Forced f : trace.forced) {
            if (i >= f.from() && i <= f.to()) {
                return true;
            }
        }
        return false;
    }

    /** Whether ground stands round a pool's rim to hold its water, and the island is thick enough under it. */
    private boolean poolHolds(RiverSite.Pool pool) {
        int rim = 12;
        for (int i = 0; i < rim; i++) {
            double angle = i * Mth.TWO_PI / rim;
            double r = pool.radius() * BasinSite.wobble(angle, pool.phase1(), pool.phase2()) + 2;
            int bx = pool.x() + (int) Math.round(Math.cos(angle) * r), bz = pool.z() + (int) Math.round(Math.sin(angle) * r);
            int bank = probe.surfaceNear(bx, bz, pool.level() + 1, pool.level() - 6,
                    pool.level() + RiverProfile.MAX_GORGE + 6);
            if (bank == Integer.MIN_VALUE || bank < pool.level() - 2) {
                return false;
            }
        }
        return probe.solid(pool.x(), (int) Math.floor(pool.level() + 1 - pool.depth()) - 4, pool.z());
    }

    // --------------------------------------------------------------------------------------- what's in the way --

    /** A big or deep lake whose water or banks cover a column. */
    @Nullable
    private BasinSite lakeAt(int x, int z) {
        if (basins == null) {
            return null;
        }
        int[] run = new int[2];
        for (BasinSite site : basins.sitesTouching(x, z, x, z)) {
            if (site.isLake() ? site.lakeColumn(x, z, run)
                    : site.type() == BasinType.DEEP_LAKE && site.reach(x, z) < 1.25) {
                return site;
            }
        }
        return null;
    }

    /** A pool the river may run through, under a column. */
    @Nullable
    private BasinSite poolAt(int x, int z) {
        if (basins == null) {
            return null;
        }
        for (BasinSite site : basins.sitesTouching(x, z, x, z)) {
            BasinType type = site.type();
            if ((type == BasinType.POOL || type == BasinType.CASCADING_LAKE || type == BasinType.FROZEN_POOL)
                    && site.inFootprint(x, z)) {
                return site;
            }
        }
        return null;
    }

    /**
     * Whether a giant, a landmark or a poison pool stands too near a column for the river to go on. Sea stacks stand
     * in the open air off the coasts, where a river has already spilled over the edge, so they never count.
     */
    @Nullable
    private String obstacle(int x, int z) {
        int m = (int) Math.ceil(OBSTACLE_MARGIN);
        if (landmarks != null) {
            var near = landmarks.touching(x - m, z - m, x + m, z + m);
            for (var site : near) {
                // The double atolls float in the Highlands, over anything a river does.
                if (site.type() != com.linc.alteredaether.worldgen.landmark.LandmarkType.DOUBLE_ATOLL) {
                    return "landmark_" + site.type().name().toLowerCase();
                }
            }
        }
        if (groves != null && groveNear(x, z) && !groves.touching(x - m, z - m, x + m, z + m).isEmpty()) {
            return "giant";
        }
        if (basins != null) {
            for (BasinSite site : basins.sitesTouching(x - m, z - m, x + m, z + m)) {
                if (site.type() == BasinType.POISON_POOL || site.type() == BasinType.POISON_LAKE) {
                    if (Math.hypot(x - site.x(), z - site.z()) < site.extent() + m) {
                        return "poison";
                    }
                }
            }
        }
        return null;
    }

    /** Whether a grove biome lies near enough a column for a giant's plan to reach it. */
    private boolean groveNear(int x, int z) {
        return GROVE_BIOMES.contains(probe.biomeAt(x, z))
                || GROVE_BIOMES.contains(probe.biomeAt(x + GROVE_LOOK, z))
                || GROVE_BIOMES.contains(probe.biomeAt(x - GROVE_LOOK, z))
                || GROVE_BIOMES.contains(probe.biomeAt(x, z + GROVE_LOOK))
                || GROVE_BIOMES.contains(probe.biomeAt(x, z - GROVE_LOOK));
    }

    // ----------------------------------------------------------------------------------------------- noise --

    /** Smooth 1D value noise in [-1, 1], one feature per unit. */
    private double noise1(long salt, double t) {
        int i = Mth.floor(t);
        double f = t - i;
        f = f * f * (3 - 2 * f);
        return Mth.lerp(f, lattice(salt, i), lattice(salt, i + 1));
    }

    private double lattice(long salt, int i) {
        long h = BasinField.mix(seed ^ salt ^ BasinField.mix(i * 0x9E3779B97F4A7C15L));
        return (h >>> 11) * 0x1.0p-53 * 2 - 1;
    }
}
