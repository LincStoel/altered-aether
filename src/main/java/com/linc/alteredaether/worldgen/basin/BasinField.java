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
import com.linc.alteredaether.worldgen.AABiomes;
import com.linc.alteredaether.worldgen.CellCache;
import com.linc.alteredaether.worldgen.SiteWarmer;
import com.linc.alteredaether.worldgen.TerrainProbe;
import com.linc.alteredaether.worldgen.density.RegionBinding;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Every basin and atoll in one world, as a pure function of the seed: the carve density function, the atoll density
 * function and the basin fill feature all ask this field, so they agree on where the water is without any of them
 * writing outside its own chunk.
 *
 * <p>Sites sit on jittered grids, at most one per cell, kept far enough from the cell's edge that neighbours never
 * overlap. A candidate becomes a site only if it passes validation against the terrain as it is before any basin is
 * cut: the right biome, ground at the centre, a rim that is solid at the water line all the way round, and enough
 * island under the floor. Validation samples the exact, uninterpolated terrain, so it gives the same answer whichever
 * chunk asks first, and the result is cached.
 */
public final class BasinField {
    /** Grid cell for lakes and pools, in blocks. Big enough that the largest lake and its banks fit with room to move. */
    static final int CELL = 96;
    /** Atoll cells are this times the configured atoll size: room for a wide ring. */
    static final int ATOLL_CELL = 320;
    /**
     * Cells of the second, finer atoll grid, for small single atolls in the gaps the big ones leave. A small atoll
     * stands only clear of every big one, and trims less of the land around it. Wide enough past a small atoll's
     * extent (32 to 43 blocks) that each can drift well off its cell's centre, so they don't read as a grid.
     */
    static final int MINOR_CELL = 136;
    /** Double atolls are landmarks, on a grid of their own this times the configured atoll size. */
    static final int DOUBLE_CELL = 1024;
    /** Cells of the big lakes' grid: room for a lake's widest outline and its banks, with some left to drift in. */
    static final int LAKE_CELL = 384;
    /** Bearings round a big lake where its rim is read, and points out from its centre where the ground under it is. */
    private static final int LAKE_RIM = 24, LAKE_INTERIOR = 5;
    /** How far above the water a big lake planes the ground, and how high its rim may stand, in tall-Aether blocks. */
    private static final int LAKE_PLANE = 40, LAKE_RIM_HILL = 20;
    /** Spots tried per lake cell, and how much smaller than its rolled outline the last one tries the lake. */
    private static final int LAKE_ATTEMPTS = 24;
    private static final double LAKE_SHRINK = 0.45;
    /**
     * Rim bearings a big lake may have with no ground, where it runs past the island's edge (the fill builds ground
     * under it and a lip to hold it there), and the share of its water (one in this many) that may lie past the edge.
     */
    private static final int LAKE_OPEN_RIM = 8, LAKE_VOID_SHARE = 4;
    /** How far under the rim's middling height a rim point may drop before it counts as a spill, in tall blocks. */
    private static final int LAKE_STEP_DOWN = 8;
    /** The chance a double-atoll cell holds one, before the landmark rarity multiplier. */
    private static final double DOUBLE_CHANCE = 0.33;
    /**
     * The Highlands' floor, under which none of them is built, and the highest an atoll's top may stand, in the tall
     * Aether: the only one with atolls.
     */
    private static final int HIGHLANDS_FLOOR = RegionBinding.MAIN_TOP, HIGHLANDS_CEILING = 232;
    /** Spots tried per cell before it is left dry. */
    private static final int ATTEMPTS = 10;
    /** Rim directions, in sixteenths of a turn, in the order they're checked. */
    private static final int[] RIM_ORDER = {0, 4, 8, 12, 2, 6, 10, 14, 1, 3, 5, 7, 9, 11, 13, 15};
    private static final String FROZEN_CRAGS = AABiomes.FROZEN_CRAGS.location().toString();
    /** Basin types that come from the small grid, in the order they're rolled: the rare one gets first refusal. */
    private static final BasinType[] SMALL = {BasinType.DEEP_LAKE, BasinType.POOL, BasinType.CASCADING_LAKE,
            BasinType.FROZEN_POOL, BasinType.POISON_POOL};
    private static final long BASIN_SALT = 0x5DEECE66DL, ATOLL_SALT = 0x2545F4914F6CDD1DL,
            MINOR_SALT = 0x9E3779B97F4A7C15L, DOUBLE_SALT = 0x6A09E667F3BCC909L, LAKE_SALT = 0x3243F6A8885A308DL;
    /** The chance a fine-grid cell holds a small atoll, as a share of the atoll lagoon's own chance. */
    private static final double MINOR_ATOLL_CHANCE = 0.1;
    /** Spots tried per atoll cell: the Highlands' biomes are big but patchy, and a miss leaves a whole cell empty. */
    private static final int ATOLL_ATTEMPTS = 24;

    private static final Map<ResourceKey<Level>, BasinField> FIELDS = new ConcurrentHashMap<>();

    public static void put(ResourceKey<Level> dimension, @Nullable BasinField field) {
        if (field == null) {
            FIELDS.remove(dimension);
        } else {
            FIELDS.put(dimension, field);
        }
    }

    @Nullable
    public static BasinField get(ResourceKey<Level> dimension) {
        return FIELDS.get(dimension);
    }

    /**
     * The parameters of the atoll density function, when the terrain has one: {@code level}, the Highlands' islet
     * level, a 2D function the atolls take their height from.
     */
    public record AtollSettings(DensityFunction level, double vertical) {
    }

    private final long seed;
    private final TerrainProbe probe;
    private final boolean carves;
    private final double vertical;
    @Nullable
    private final AtollSettings atoll;
    private final int minY, maxY;
    private final double[] chances = new double[BasinType.values().length];
    private final double atollSize;
    private final int atollCell, minorCell, doubleCell;

    /** Why candidates were turned down, for the debug tools' tuning output. */
    private final Map<String, java.util.concurrent.atomic.AtomicInteger> rejections = new ConcurrentHashMap<>();

    private final CellCache<Optional<BasinSite>> basins = new CellCache<>(1 << 14);
    private final CellCache<Optional<AtollSite>> atolls = new CellCache<>(1 << 12);
    private final CellCache<Optional<AtollSite>> minors = new CellCache<>(1 << 13);
    private final CellCache<Optional<AtollSite>> doubles = new CellCache<>(1 << 10);
    private final CellCache<Optional<BasinSite>> lakes = new CellCache<>(1 << 11);

    /**
     * @param probe    the terrain before basins are cut; when it has none, the world has no basin carve and only atoll
     *                 lagoons, which shape themselves, are filled
     * @param vertical vertical scale for the height mode: 1 in the tall Aether
     */
    public BasinField(long seed, TerrainProbe probe, double vertical, @Nullable AtollSettings atoll) {
        this.seed = seed;
        this.probe = probe;
        this.carves = probe.terrain() != null;
        this.vertical = vertical;
        this.atoll = atoll;
        this.minY = probe.minY();
        this.maxY = probe.maxY();
        for (BasinType type : BasinType.values()) {
            chances[type.ordinal()] = type.chance();
        }
        this.atollSize = WorldgenConfig.get(AACommonConfig.ATOLL_SIZE);
        this.atollCell = (int) Math.round(ATOLL_CELL * atollSize);
        this.minorCell = (int) Math.round(MINOR_CELL * atollSize);
        this.doubleCell = (int) Math.round(DOUBLE_CELL * atollSize);
    }

    // ---------------------------------------------------------------------------------------------- queries --

    /** Every basin whose extent reaches into the given block rectangle, atoll lagoons included. */
    public List<BasinSite> sitesTouching(int minX, int minZ, int maxX, int maxZ) {
        List<BasinSite> found = new ArrayList<>(2);
        if (carves) {
            int reach = LAKE_CELL / 2;
            for (int cx = Math.floorDiv(minX - reach, LAKE_CELL); cx <= Math.floorDiv(maxX + reach, LAKE_CELL); cx++) {
                for (int cz = Math.floorDiv(minZ - reach, LAKE_CELL); cz <= Math.floorDiv(maxZ + reach, LAKE_CELL); cz++) {
                    lake(cx, cz).filter(site -> touches(site.x(), site.z(), site.extent(), minX, minZ, maxX, maxZ))
                            .ifPresent(found::add);
                }
            }
        }
        if (carves) {
            int reach = CELL / 2;
            for (int cx = Math.floorDiv(minX - reach, CELL); cx <= Math.floorDiv(maxX + reach, CELL); cx++) {
                for (int cz = Math.floorDiv(minZ - reach, CELL); cz <= Math.floorDiv(maxZ + reach, CELL); cz++) {
                    basin(cx, cz).filter(site -> touches(site.x(), site.z(), site.extent(), minX, minZ, maxX, maxZ))
                            .ifPresent(found::add);
                }
            }
        }
        if (atoll != null) {
            int reach = atollCell / 2;
            for (int cx = Math.floorDiv(minX - reach, atollCell); cx <= Math.floorDiv(maxX + reach, atollCell); cx++) {
                for (int cz = Math.floorDiv(minZ - reach, atollCell); cz <= Math.floorDiv(maxZ + reach, atollCell); cz++) {
                    atoll(cx, cz).map(AtollSite::lagoonBasin)
                            .filter(site -> touches(site.x(), site.z(), site.extent(), minX, minZ, maxX, maxZ))
                            .ifPresent(found::add);
                }
            }
            reach = minorCell / 2;
            for (int cx = Math.floorDiv(minX - reach, minorCell); cx <= Math.floorDiv(maxX + reach, minorCell); cx++) {
                for (int cz = Math.floorDiv(minZ - reach, minorCell); cz <= Math.floorDiv(maxZ + reach, minorCell); cz++) {
                    minor(cx, cz).map(AtollSite::lagoonBasin)
                            .filter(site -> touches(site.x(), site.z(), site.extent(), minX, minZ, maxX, maxZ))
                            .ifPresent(found::add);
                }
            }
            reach = doubleCell / 2;
            for (int cx = Math.floorDiv(minX - reach, doubleCell); cx <= Math.floorDiv(maxX + reach, doubleCell); cx++) {
                for (int cz = Math.floorDiv(minZ - reach, doubleCell); cz <= Math.floorDiv(maxZ + reach, doubleCell); cz++) {
                    doubleAtoll(cx, cz).map(AtollSite::lagoonBasin)
                            .filter(site -> touches(site.x(), site.z(), site.extent(), minX, minZ, maxX, maxZ))
                            .ifPresent(found::add);
                }
            }
        }
        return found;
    }

    /** Every atoll, of any of the three grids, whose extent reaches into the given block rectangle. */
    public List<AtollSite> atollsTouching(int minX, int minZ, int maxX, int maxZ) {
        List<AtollSite> found = new ArrayList<>(1);
        if (atoll == null) {
            return found;
        }
        collect(found, atollCell, this::atoll, minX, minZ, maxX, maxZ);
        collect(found, minorCell, this::minor, minX, minZ, maxX, maxZ);
        collect(found, doubleCell, this::doubleAtoll, minX, minZ, maxX, maxZ);
        return found;
    }

    private interface AtollGrid {
        Optional<AtollSite> in(int cx, int cz);
    }

    private static void collect(List<AtollSite> found, int cell, AtollGrid grid, int minX, int minZ, int maxX,
                                int maxZ) {
        int reach = cell / 2;
        for (int cx = Math.floorDiv(minX - reach, cell); cx <= Math.floorDiv(maxX + reach, cell); cx++) {
            for (int cz = Math.floorDiv(minZ - reach, cell); cz <= Math.floorDiv(maxZ + reach, cell); cz++) {
                grid.in(cx, cz).filter(site -> touches(site.x(), site.z(), site.extent(), minX, minZ, maxX, maxZ))
                        .ifPresent(found::add);
            }
        }
    }

    /** The atoll in a cell of the atoll grid, if it has one. */
    public Optional<AtollSite> atollInCell(int cx, int cz) {
        return atoll == null ? Optional.empty() : atoll(cx, cz);
    }

    public int atollCell() {
        return atollCell;
    }

    /** The big lake in a cell of the lake grid, if it has one. */
    public Optional<BasinSite> lakeInCell(int cx, int cz) {
        return carves ? lake(cx, cz) : Optional.empty();
    }

    public int lakeCell() {
        return LAKE_CELL;
    }

    /** The double atoll in a cell of its own grid, if it has one. */
    public Optional<AtollSite> doubleInCell(int cx, int cz) {
        return atoll == null ? Optional.empty() : doubleAtoll(cx, cz);
    }

    public int doubleCell() {
        return doubleCell;
    }

    /**
     * The double atoll in a cell of its own grid as far as it is already known: empty if it has none, null if it
     * hasn't been looked for yet. Never searches, so safe on the server thread.
     */
    @Nullable
    public Optional<AtollSite> doubleIfKnown(int cx, int cz) {
        return atoll == null ? Optional.empty() : doubles.getIfPresent(((long) cx << 32) ^ (cz & 0xFFFFFFFFL));
    }

    /**
     * Whether a block lies in an atoll's lagoon, or on its shore within {@code margin} blocks of the water, for the
     * lagoon's spawn rules and its advancement: no deeper than the lagoon's bed, and no more than {@link #LAGOON_ABOVE}
     * over its water, so the islands far below an atoll don't count. Only the atoll grids are asked.
     */
    public boolean nearLagoon(int x, int y, int z, double margin) {
        if (atoll == null) {
            return false;
        }
        // Only what is known: this runs on the server thread (spawn rules, the visit check), where a search could
        // stall the tick. A cell not yet searched is searched ahead, and counts as no lagoon until then.
        int ax = Math.floorDiv(x, atollCell), az = Math.floorDiv(z, atollCell);
        int mx = Math.floorDiv(x, minorCell), mz = Math.floorDiv(z, minorCell);
        int dx = Math.floorDiv(x, doubleCell), dz = Math.floorDiv(z, doubleCell);
        return near(known(atolls, "atoll", ax, az, () -> atoll(ax, az)), x, y, z, margin)
                || near(known(minors, "minor", mx, mz, () -> minor(mx, mz)), x, y, z, margin)
                || near(known(doubles, "double", dx, dz, () -> doubleAtoll(dx, dz)), x, y, z, margin);
    }

    /** A cell's site if it is already known; if not, it is searched ahead (see SiteWarmer) and counts as none. */
    private Optional<AtollSite> known(CellCache<Optional<AtollSite>> cache, String grid, int cx, int cz,
                                      java.util.function.Supplier<Optional<AtollSite>> search) {
        long key = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
        Optional<AtollSite> site = cache.getIfPresent(key);
        if (site == null) {
            SiteWarmer.warm(this, grid, key, search::get);
            return Optional.empty();
        }
        return site;
    }

    /** The double atoll in a cell of its own grid if known; if not, it is searched ahead and counts as none. */
    public Optional<AtollSite> doubleOrWarm(int cx, int cz) {
        return atoll == null ? Optional.empty() : known(doubles, "double", cx, cz, () -> doubleAtoll(cx, cz));
    }

    /** How far over a lagoon's water {@link #nearLagoon} still counts: a player flying low over it. */
    private static final int LAGOON_ABOVE = 24;

    private static boolean near(Optional<AtollSite> site, int x, int y, int z, double margin) {
        if (site.isEmpty() || site.get().type() != BasinType.ATOLL_LAGOON) {
            return false;
        }
        BasinSite lagoon = site.get().lagoonBasin();
        return y >= lagoon.waterLevel() - lagoon.maxDepth() - 2 && y <= lagoon.waterLevel() + LAGOON_ABOVE
                && lagoon.reach(x, z) <= 1 + margin / lagoon.radius();
    }

    /**
     * The terrain density at a block with the atolls laid over it. Each atoll stays inside its own cell, a small one
     * stands only clear of every big one, and every other atoll clear of the double atolls, so at most one of them
     * touches any block.
     */
    public double atollDensity(int x, int y, int z, double terrain) {
        if (atoll == null) {
            return terrain;
        }
        // Called for every sample of the terrain; the cells are wide, so the last three almost always still apply.
        Recent recent = this.recent.get();
        int cx = Math.floorDiv(x, atollCell), cz = Math.floorDiv(z, atollCell);
        if (recent.majorX != cx || recent.majorZ != cz || recent.major == null) {
            recent.major = atoll(cx, cz);
            recent.majorX = cx;
            recent.majorZ = cz;
        }
        Optional<AtollSite> major = recent.major;
        double density = major.isEmpty() ? terrain : major.get().density(x, y, z, terrain);
        cx = Math.floorDiv(x, minorCell);
        cz = Math.floorDiv(z, minorCell);
        if (recent.minorX != cx || recent.minorZ != cz || recent.minor == null) {
            recent.minor = minor(cx, cz);
            recent.minorX = cx;
            recent.minorZ = cz;
        }
        Optional<AtollSite> minor = recent.minor;
        density = minor.isEmpty() ? density : minor.get().density(x, y, z, density);
        cx = Math.floorDiv(x, doubleCell);
        cz = Math.floorDiv(z, doubleCell);
        if (recent.twinX != cx || recent.twinZ != cz || recent.twin == null) {
            recent.twin = doubleAtoll(cx, cz);
            recent.twinX = cx;
            recent.twinZ = cz;
        }
        Optional<AtollSite> twin = recent.twin;
        return twin.isEmpty() ? density : twin.get().density(x, y, z, density);
    }

    /** The atoll cells this thread looked up last, one of each grid. */
    private static final class Recent {
        int majorX, majorZ, minorX, minorZ, twinX, twinZ;
        Optional<AtollSite> major, minor, twin;
    }

    private final ThreadLocal<Recent> recent = ThreadLocal.withInitial(Recent::new);

    private static boolean touches(int x, int z, double extent, int minX, int minZ, int maxX, int maxZ) {
        double dx = Math.max(0, Math.max(minX - x, x - maxX)), dz = Math.max(0, Math.max(minZ - z, z - maxZ));
        return dx * dx + dz * dz <= extent * extent;
    }

    /** Rejection counts by reason since the world loaded. */
    public Map<String, Integer> rejections() {
        Map<String, Integer> counts = new java.util.TreeMap<>();
        rejections.forEach((reason, count) -> counts.put(reason, count.get()));
        return counts;
    }

    @Nullable
    private <T> T reject(String reason) {
        rejections.computeIfAbsent(reason, r -> new java.util.concurrent.atomic.AtomicInteger()).incrementAndGet();
        return null;
    }

    // ------------------------------------------------------------------------------------------ basin sites --

    private Optional<BasinSite> basin(int cx, int cz) {
        return cached(basins, cx, cz, () -> timed(() -> Optional.ofNullable(findBasin(cx, cz))));
    }

    /** Total time spent finding and validating sites, for the debug tools. */
    private final java.util.concurrent.atomic.AtomicLong searchNanos = new java.util.concurrent.atomic.AtomicLong();

    public double searchMillis() {
        return searchNanos.get() / 1e6;
    }

    private <T> T timed(java.util.function.Supplier<T> search) {
        long start = System.nanoTime();
        try {
            return search.get();
        } finally {
            searchNanos.addAndGet(System.nanoTime() - start);
        }
    }

    /**
     * The cell's basin. Up to {@link #ATTEMPTS} spots are tried; each takes the first basin type that suits its biome
     * and whose chance beats the cell's one roll, so a cell's odds of holding a basin are that type's chance, however
     * small the patch of its biome inside the cell.
     */
    @Nullable
    private BasinSite findBasin(int cx, int cz) {
        RandomSource random = random(cx, cz, BASIN_SALT);
        double roll = random.nextDouble();
        // The largest lake's footprint sets the jitter for every type, which keeps the grid's spacing guarantee simple.
        double margin = BasinType.DEEP_LAKE.maxRadius * BasinSite.MAX_WOBBLE + BasinSite.BANK_HEIGHT * BasinSite.BANK_SLOPE + 2;
        int jitter = Math.max(0, (int) (CELL / 2.0 - margin));
        // Mountain biomes are mostly slope, so their tarns get more tries at finding a ledge.
        int attempts = biomeAt(cx * CELL + CELL / 2, cz * CELL + CELL / 2).equals(FROZEN_CRAGS) ? ATTEMPTS * 3 : ATTEMPTS;
        for (int attempt = 0; attempt < attempts; attempt++) {
            int x = cx * CELL + CELL / 2 + random.nextInt(2 * jitter + 1) - jitter;
            int z = cz * CELL + CELL / 2 + random.nextInt(2 * jitter + 1) - jitter;
            double r1 = random.nextDouble(), r2 = random.nextDouble();
            double phase1 = random.nextDouble() * Mth.TWO_PI, phase2 = random.nextDouble() * Mth.TWO_PI;
            String biome = biomeAt(x, z);
            for (BasinType type : SMALL) {
                if (!type.suits(biome) || roll >= chances[type.ordinal()]) {
                    continue;
                }
                double radius = Mth.lerp(r1, type.minRadius, type.maxRadius);
                double depth = Mth.lerp(r2, type.minDepth, type.maxDepth) * vertical;
                // A basin inside a big lake's planed ground would hold its water above the lake's, walled in.
                if (!clearOfLakes(x, z, radius * BasinSite.MAX_WOBBLE + BasinSite.BANK_HEIGHT * BasinSite.BANK_SLOPE + 2)) {
                    reject("basin_lake");
                    break;
                }
                BasinSite site = validate(type, x, z, radius, depth, phase1, phase2);
                if (site != null) {
                    return site;
                }
                break;
            }
        }
        return null;
    }

    @Nullable
    private BasinSite validate(BasinType type, int x, int z, double radius, double depth, double phase1,
                               double phase2) {
        int centre = surface(x, z, maxY - 1, minY);
        if (centre == Integer.MIN_VALUE) {
            return reject("no_ground");
        }
        // The rim, just outside the shore all the way round, sets the water level: one block under its lowest point.
        // The water may sit at most 5 below the centre (no hill in the middle) and 9 below the highest rim, 12 for tarns (no cliff
        // left hanging over the bank cone), so the search stops as soon as either is out of reach. Compass points
        // go first: on a slope they fail soonest.
        int lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
        // Mountain tarns may sit under a taller back wall: the crags are mostly slope, and the bank cone clears 12.
        int hill = type == BasinType.FROZEN_POOL ? 12 : 9;
        int[] rimX = new int[16], rimZ = new int[16];
        for (int i = 0; i < 16; i++) {
            int d = RIM_ORDER[i];
            double angle = d * Math.PI / 8;
            double r = radius * BasinSite.wobble(angle, phase1, phase2) + 3;
            rimX[d] = x + (int) Math.round(Math.cos(angle) * r);
            rimZ[d] = z + (int) Math.round(Math.sin(angle) * r);
            int top = surfaceNear(rimX[d], rimZ[d], centre, centre - 5, centre + hill + 1);
            if (top == Integer.MIN_VALUE) {
                return reject("no_rim");
            }
            lowest = Math.min(lowest, top);
            highest = Math.max(highest, top);
            if (highest - (lowest - 1) > hill) {
                return reject("hill");
            }
        }
        int water = lowest - 1;
        for (int d = 0; d < 16; d++) {
            if (!solid(rimX[d], water, rimZ[d]) || !solid(rimX[d], water - 2, rimZ[d])) {
                return reject("rim_open");
            }
        }
        // Enough island under the floor that the bowl can't punch through it.
        int floor = (int) Math.floor(water + 1 - depth);
        if (!solid(x, floor - 3, z) || !solid(x, floor - 6, z)) {
            return reject("thin_floor");
        }
        for (int d = 0; d < 4; d++) {
            double angle = d * Math.PI / 2 + phase2;
            double r = radius * 0.5 * BasinSite.wobble(angle, phase1, phase2);
            int px = x + (int) (Math.cos(angle) * r), pz = z + (int) (Math.sin(angle) * r);
            double halfFloor = water + 1 - depth * Math.pow(0.75, 0.7);
            if (!solid(px, (int) Math.floor(halfFloor) - 3, pz)) {
                return reject("thin_shelf");
            }
        }
        return new BasinSite(type, x, z, radius, depth, water, phase1, phase2);
    }

    // ------------------------------------------------------------------------------------------- big lakes --

    private Optional<BasinSite> lake(int cx, int cz) {
        return cached(lakes, cx, cz, () -> timed(() -> Optional.ofNullable(findLake(cx, cz))));
    }

    /**
     * The cell's big lake. The cell rolls once; each spot tried takes the lake type its centre's biome suits (the
     * poison lake first), if the roll beats that type's chance. The outline is rolled with the cell and the spot only
     * moves it about.
     */
    @Nullable
    private BasinSite findLake(int cx, int cz) {
        RandomSource random = random(cx, cz, LAKE_SALT);
        double roll = random.nextDouble();
        double r1 = random.nextDouble(), r2 = random.nextDouble();
        long shapeSeed = random.nextLong();
        if (roll >= Math.max(Math.max(chances[BasinType.LAKE.ordinal()], chances[BasinType.POISON_LAKE.ordinal()]),
                chances[BasinType.FROZEN_LAKE.ordinal()])) {
            return null;
        }
        double outline = Mth.lerp(r1, BasinType.LAKE.minRadius, BasinType.LAKE.maxRadius);
        double widest = BasinSite.lake(BasinType.LAKE, 0, 0, 0, 0, new LakeShape(shapeSeed, outline, 0)).extent();
        int jitter = Math.max(0, (int) (LAKE_CELL / 2.0 - widest));
        for (int attempt = 0; attempt < LAKE_ATTEMPTS; attempt++) {
            // Islands are often smaller than the widest outline, so later spots try the lake smaller.
            double scale = 1 - LAKE_SHRINK * attempt / (LAKE_ATTEMPTS - 1);
            LakeShape shape = new LakeShape(shapeSeed, outline * scale, (int) Math.round(LAKE_PLANE * vertical));
            double extent = BasinSite.lake(BasinType.LAKE, 0, 0, 0, 0, shape).extent();
            int x = cx * LAKE_CELL + LAKE_CELL / 2 + random.nextInt(2 * jitter + 1) - jitter;
            int z = cz * LAKE_CELL + LAKE_CELL / 2 + random.nextInt(2 * jitter + 1) - jitter;
            String biome = biomeAt(x, z);
            BasinType type = BasinType.POISON_LAKE.suits(biome) ? BasinType.POISON_LAKE
                    : BasinType.LAKE.suits(biome) ? BasinType.LAKE
                    : BasinType.FROZEN_LAKE.suits(biome) ? BasinType.FROZEN_LAKE : null;
            if (type == null || roll >= chances[type.ordinal()]) {
                continue;
            }
            if (type == BasinType.FROZEN_LAKE) {
                // A tarn: the same outline drawn at a tarn's size.
                double tarn = Mth.lerp(r1, type.minRadius, type.maxRadius) * scale;
                shape = new LakeShape(shapeSeed, tarn, (int) Math.round(LAKE_PLANE * vertical));
                extent = BasinSite.lake(type, 0, 0, 0, 0, shape).extent();
            }
            double depth = Mth.lerp(r2, type.minDepth, type.maxDepth) * vertical;
            BasinSite site = validateLake(type, x, z, depth, shape);
            if (site != null) {
                return site;
            }
        }
        return null;
    }

    /**
     * A big lake checked against the terrain before any carve: in its biome across the middle, its rim (just past the
     * outermost shore on each bearing) solid at the water line and not standing too far over it, ground under all of
     * it within reach of the bed and none rising past what the planing clears, and island enough under the bed. The
     * water lies a block under the rim's lowest point, as a basin's does.
     */
    @Nullable
    private BasinSite validateLake(BasinType type, int x, int z, double depth, LakeShape shape) {
        double outline = shape.radius();
        for (int d = 0; d < 4; d++) {
            double angle = d * Math.PI / 2;
            if (!type.suits(biomeAt(x + (int) (Math.cos(angle) * outline * 0.4),
                    z + (int) (Math.sin(angle) * outline * 0.4)))) {
                return reject("lake_biome");
            }
        }
        int centre = surface(x, z, maxY - 1, minY);
        if (centre == Integer.MIN_VALUE) {
            return reject("lake_no_ground");
        }
        int hill = (int) Math.round(LAKE_RIM_HILL * vertical);
        int[] rimX = new int[LAKE_RIM], rimZ = new int[LAKE_RIM], tops = new int[LAKE_RIM];
        int lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE, open = 0;
        for (int i = 0; i < LAKE_RIM; i++) {
            double angle = i * Mth.TWO_PI / LAKE_RIM;
            double cos = Math.cos(angle), sin = Math.sin(angle);
            // The outermost wet point on the bearing, so an inlet doesn't put the rim inside the water.
            double shore = 0;
            for (double r = 2; r <= outline; r += 2) {
                if (shape.wet((int) Math.round(cos * r), (int) Math.round(sin * r))) {
                    shore = r;
                }
            }
            rimX[i] = x + (int) Math.round(cos * (shore + 3));
            rimZ[i] = z + (int) Math.round(sin * (shore + 3));
            // No ground within reach of the centre's height: the island ends there, and the lake spills off it.
            tops[i] = surfaceNear(rimX[i], rimZ[i], centre, centre - hill, centre + shape.plane());
            if (tops[i] == Integer.MIN_VALUE && ++open > LAKE_OPEN_RIM) {
                return reject("lake_no_rim");
            }
        }
        // The water sits under the rim's lowest point, but a point far under the rest (the island stepping down) is
        // somewhere for the lake to spill instead, while the budget for those lasts.
        int[] grounded = java.util.Arrays.stream(tops).filter(t -> t != Integer.MIN_VALUE).sorted().toArray();
        int median = grounded[grounded.length / 2];
        for (int i = 0; i < LAKE_RIM; i++) {
            if (tops[i] != Integer.MIN_VALUE && tops[i] < median - LAKE_STEP_DOWN * vertical && open < LAKE_OPEN_RIM) {
                tops[i] = Integer.MIN_VALUE;
                open++;
            }
        }
        for (int top : tops) {
            if (top != Integer.MIN_VALUE) {
                lowest = Math.min(lowest, top);
                highest = Math.max(highest, top);
            }
        }
        // Higher ground round the rim is cut back to a bank, or left as a cliff behind it.
        if (highest - lowest > shape.plane() - 4) {
            return reject("lake_hill");
        }
        int water = lowest - 1;
        if (water + shape.plane() + 4 * vertical >= maxY || water - depth - 8 <= minY) {
            return reject("lake_height");
        }
        for (int i = 0; i < LAKE_RIM; i++) {
            if (tops[i] != Integer.MIN_VALUE && (!solid(rimX[i], water, rimZ[i]) || !solid(rimX[i], water - 2, rimZ[i]))
                    && ++open > LAKE_OPEN_RIM) {
                return reject("lake_rim_open");
            }
        }
        // Across the water: ground no deeper than a few blocks under the bed, and none higher than the plane clears.
        // Where the water runs off the island there is no ground under it at all, which is fine for part of it.
        int step = (int) Math.ceil(outline / LAKE_INTERIOR);
        int ceiling = water + shape.plane() - 4;
        int wet = 0, voids = 0;
        for (int dx = -LAKE_INTERIOR * step; dx <= LAKE_INTERIOR * step; dx += step) {
            for (int dz = -LAKE_INTERIOR * step; dz <= LAKE_INTERIOR * step; dz += step) {
                if (!shape.wet(dx, dz)) {
                    continue;
                }
                wet++;
                int bed = (int) Math.floor(water + 1 - depth * shape.depthShare(dx, dz));
                int top = surfaceNear(x + dx, z + dz, water, bed - 6, ceiling + 1);
                if (top == Integer.MIN_VALUE) {
                    voids++;
                    continue;
                }
                if (top > ceiling) {
                    return reject("lake_peak");
                }
                if (!solid(x + dx, Math.min(top, bed) - 4, z + dz)) {
                    return reject("lake_thin_floor");
                }
            }
        }
        if (voids * LAKE_VOID_SHARE > wet) {
            return reject("lake_void");
        }
        return BasinSite.lake(type, x, z, depth, water, shape);
    }

    /** Whether a circle of {@code extent} round (x, z) keeps clear of every big lake and its banks. */
    private boolean clearOfLakes(int x, int z, double extent) {
        if (!carves) {
            return true;
        }
        int reach = (int) Math.ceil(extent);
        for (int cx = Math.floorDiv(x - reach, LAKE_CELL); cx <= Math.floorDiv(x + reach, LAKE_CELL); cx++) {
            for (int cz = Math.floorDiv(z - reach, LAKE_CELL); cz <= Math.floorDiv(z + reach, LAKE_CELL); cz++) {
                BasinSite lake = lake(cx, cz).orElse(null);
                if (lake != null && Math.hypot(x - lake.x(), z - lake.z()) < lake.extent() + extent) {
                    return false;
                }
            }
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------ atoll sites --

    private Optional<AtollSite> atoll(int cx, int cz) {
        return cached(atolls, cx, cz, () -> timed(() -> Optional.ofNullable(findAtoll(cx, cz))));
    }

    /**
     * The cell's atoll: a ring of land round a lagoon, floating among the Highlands' islets on an islet of its own.
     * It stands wherever the Highlands may float, and takes their height there.
     */
    @Nullable
    private AtollSite findAtoll(int cx, int cz) {
        AtollSettings settings = atoll;
        if (settings == null) {
            return null;
        }
        RandomSource random = random(cx, cz, ATOLL_SALT);
        double roll = random.nextDouble();
        double r1 = random.nextDouble(), r2 = random.nextDouble(), r3 = random.nextDouble();
        double phase1 = random.nextDouble() * Mth.TWO_PI, phase2 = random.nextDouble() * Mth.TWO_PI;
        double v = settings.vertical();
        BasinType type = BasinType.ATOLL_LAGOON;
        if (roll >= chances[type.ordinal()]) {
            return null;
        }
        double lagoon = Mth.lerp(r1, type.minRadius, type.maxRadius) * atollSize;
        // An atoll's ring is a narrow reef of land, so the lagoon takes most of it.
        double outer = lagoon + Mth.lerp(r2, 9, 13) * atollSize;
        AtollSite shape = AtollSite.single(0, 0, lagoon, outer, 0, Mth.lerp(r3, type.minDepth, type.maxDepth) * v, v,
                phase1, phase2);
        int jitter = Math.max(0, (int) (atollCell / 2.0 - shape.extent()));
        for (int attempt = 0; attempt < ATOLL_ATTEMPTS; attempt++) {
            int x = cx * atollCell + atollCell / 2 + random.nextInt(2 * jitter + 1) - jitter;
            int z = cz * atollCell + atollCell / 2 + random.nextInt(2 * jitter + 1) - jitter;
            if (!type.suits(biomeAt(x, z)) || !atollFits(shape, x, z)) {
                continue;
            }
            AtollSite site = shape.at(x, z, 0);
            if (!clearOfDoubles(site)) {
                reject("atoll_double");
                continue;
            }
            return site.at(x, z, heightAt(x, z, AtollSite.SINGLE_DEPTH));
        }
        return null;
    }

    /**
     * The height an atoll stands at: its top just over the Highlands' islets round it, kept clear of their floor
     * (under which nothing of the Highlands is built) by {@code below}, the deepest its land hangs under its top.
     */
    private int heightAt(int x, int z, double below) {
        AtollSettings settings = atoll;
        double level = settings.level().compute(new DensityFunction.SinglePointContext(x, 0, z));
        int low = (int) Math.ceil(HIGHLANDS_FLOOR + 3 + below * settings.vertical());
        return Mth.clamp((int) Math.round(level) + 2, low, HIGHLANDS_CEILING);
    }

    /** Whether a site keeps clear of every double atoll and the islets round it. */
    private boolean clearOfDoubles(AtollSite site) {
        int gx = Math.floorDiv(site.x(), doubleCell), gz = Math.floorDiv(site.z(), doubleCell);
        for (int cx = gx - 1; cx <= gx + 1; cx++) {
            for (int cz = gz - 1; cz <= gz + 1; cz++) {
                AtollSite twin = doubleAtoll(cx, cz).orElse(null);
                if (twin != null && Math.hypot(site.x() - twin.x(), site.z() - twin.z()) < twin.extent() + site.extent()) {
                    return false;
                }
            }
        }
        return true;
    }

    // ----------------------------------------------------------------------------------- double atoll sites --

    private Optional<AtollSite> doubleAtoll(int cx, int cz) {
        return cached(doubles, cx, cz, () -> timed(() -> Optional.ofNullable(findDouble(cx, cz))));
    }

    /**
     * A landmark: a wide lagoon holding a second ring island, with a hill of an islet at its heart, floating among the
     * Highlands with a scatter of small islets round it. It keeps to the atoll lagoon's
     * switch and the landmark rarity.
     */
    @Nullable
    private AtollSite findDouble(int cx, int cz) {
        AtollSettings settings = atoll;
        double rarity = WorldgenConfig.get(AACommonConfig.LANDMARK_RARITY);
        if (settings == null || rarity <= 0 || chances[BasinType.ATOLL_LAGOON.ordinal()] <= 0) {
            return null;
        }
        RandomSource random = random(cx, cz, DOUBLE_SALT);
        if (random.nextDouble() >= DOUBLE_CHANCE / rarity) {
            return null;
        }
        double v = settings.vertical();
        double wide = Mth.lerp(random.nextDouble(), 52, 62) * atollSize;
        double outer = wide + Mth.lerp(random.nextDouble(), 14, 18) * atollSize;
        double depth = Mth.lerp(random.nextDouble(), 11, 15) * v;
        double phase1 = random.nextDouble() * Mth.TWO_PI, phase2 = random.nextDouble() * Mth.TWO_PI;
        AtollSite.Inner inner = new AtollSite.Inner(Mth.lerp(random.nextDouble(), 0.42, 0.52),
                Mth.lerp(random.nextDouble(), 5, 7) * atollSize, Mth.lerp(random.nextDouble(), 6, 8) * atollSize,
                random.nextDouble() * Mth.TWO_PI, Mth.lerp(random.nextDouble(), 0.5, 1.5) * Mth.PI);
        AtollSite shape = new AtollSite(BasinType.ATOLL_LAGOON, 0, 0, wide, outer, 0, depth, v, phase1, phase2, inner,
                islets(random, outer), AtollSite.DOUBLE_INFLUENCE);
        int jitter = Math.max(0, (int) (doubleCell / 2.0 - shape.extent()));
        for (int attempt = 0; attempt < ATOLL_ATTEMPTS; attempt++) {
            int x = cx * doubleCell + doubleCell / 2 + random.nextInt(2 * jitter + 1) - jitter;
            int z = cz * doubleCell + doubleCell / 2 + random.nextInt(2 * jitter + 1) - jitter;
            if (BasinType.ATOLL_LAGOON.suits(biomeAt(x, z)) && atollFits(shape, x, z)) {
                return shape.at(x, z, heightAt(x, z, AtollSite.DOUBLE_DEPTH));
            }
        }
        return null;
    }

    /**
     * The five to eight small islets round a double atoll, spread round it at roughly even bearings:
     * each 6 to 16 blocks clear of the atoll's furthest shore, a little above or below it, and all inside its influence.
     */
    private static List<AtollSite.Islet> islets(RandomSource random, double outer) {
        int count = 5 + random.nextInt(4);
        double start = random.nextDouble() * Mth.TWO_PI, step = Mth.TWO_PI / count;
        List<AtollSite.Islet> islets = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            double bearing = start + step * (i + (random.nextDouble() - 0.5) * 0.6);
            double gap = Mth.lerp(random.nextDouble(), 6, 16);
            double radius = Math.min(Mth.lerp(random.nextDouble(), 5, 10),
                    (AtollSite.DOUBLE_INFLUENCE - 2 - gap) / 2.5);
            double distance = outer * BasinSite.MAX_WOBBLE + gap + radius * 1.25;
            islets.add(new AtollSite.Islet(Math.cos(bearing) * distance, Math.sin(bearing) * distance, radius,
                    Mth.lerp(random.nextDouble(), -8, 5), random.nextDouble() * Mth.TWO_PI));
        }
        return List.copyOf(islets);
    }

    // ------------------------------------------------------------------------------------ small atoll sites --

    private Optional<AtollSite> minor(int cx, int cz) {
        return cached(minors, cx, cz, () -> timed(() -> Optional.ofNullable(findMinor(cx, cz))));
    }

    /**
     * A fine-grid cell's small atoll: a lagoon 18 to 30 blocks across in a thin ring of land, on an islet of its own
     * like the big ones and clear of every big atoll near it.
     */
    @Nullable
    private AtollSite findMinor(int cx, int cz) {
        AtollSettings settings = atoll;
        if (settings == null) {
            return null;
        }
        RandomSource random = random(cx, cz, MINOR_SALT);
        double roll = random.nextDouble();
        BasinType type = BasinType.ATOLL_LAGOON;
        if (roll >= chances[type.ordinal()] * MINOR_ATOLL_CHANCE) {
            return null;
        }
        double v = settings.vertical();
        double lagoon = Mth.lerp(random.nextDouble(), 9, 15) * atollSize;
        double outer = lagoon + Mth.lerp(random.nextDouble(), 4, 7) * atollSize;
        double depth = Mth.lerp(random.nextDouble(), 8, 11) * v;
        double phase1 = random.nextDouble() * Mth.TWO_PI, phase2 = random.nextDouble() * Mth.TWO_PI;
        AtollSite shape = AtollSite.single(0, 0, lagoon, outer, 0, depth, v, phase1, phase2);
        int jitter = Math.max(0, (int) (minorCell / 2.0 - shape.extent()));
        for (int attempt = 0; attempt < ATOLL_ATTEMPTS / 2; attempt++) {
            int x = cx * minorCell + minorCell / 2 + random.nextInt(2 * jitter + 1) - jitter;
            int z = cz * minorCell + minorCell / 2 + random.nextInt(2 * jitter + 1) - jitter;
            if (!type.suits(biomeAt(x, z))) {
                continue;
            }
            AtollSite site = shape.at(x, z, 0);
            if (!clearOfMajors(site) || !clearOfDoubles(site)) {
                reject("minor_crowded");
                continue;
            }
            if (!atollFits(site, x, z)) {
                continue;
            }
            return site.at(x, z, heightAt(x, z, AtollSite.SINGLE_DEPTH));
        }
        return null;
    }

    /** Whether a small atoll and its islet keep clear of every big atoll's, and the land trimmed round them. */
    private boolean clearOfMajors(AtollSite site) {
        int gx = Math.floorDiv(site.x(), atollCell), gz = Math.floorDiv(site.z(), atollCell);
        for (int cx = gx - 1; cx <= gx + 1; cx++) {
            for (int cz = gz - 1; cz <= gz + 1; cz++) {
                AtollSite major = atoll(cx, cz).orElse(null);
                if (major != null && Math.hypot(site.x() - major.x(), site.z() - major.z())
                        < major.extent() + site.extent()) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Wholly inside our region, and over biomes the Highlands float over all round its islet's rim (one bearing in
     * eight may stray over another); the caller checks the centre. Where it does stray, its islet simply takes the
     * neighbouring biome's surface.
     */
    private boolean atollFits(AtollSite site, int x, int z) {
        if (probe.regionWeight(x, z) < 0.99) {
            return false;
        }
        double rim = site.outer() + AtollSite.pad(site.outer()), extent = site.extent();
        int outside = 0;
        for (int d = 0; d < 8; d++) {
            double angle = d * Math.PI / 4;
            double cos = Math.cos(angle), sin = Math.sin(angle);
            if (!BasinType.ATOLL_LAGOON.suits(biomeAt(x + (int) (cos * rim), z + (int) (sin * rim)))) {
                outside++;
            }
            if (outside > 1 || probe.regionWeight(x + (int) (cos * extent), z + (int) (sin * extent)) < 0.99) {
                reject("atoll_edge");
                return false;
            }
        }
        return true;
    }

    // -------------------------------------------------------------------------------------------- sampling --

    private String biomeAt(int x, int z) {
        return probe.biomeAt(x, z);
    }

    private boolean solid(int x, int y, int z) {
        return probe.solid(x, y, z);
    }

    private int surface(int x, int z, int from, int to) {
        return probe.surface(x, z, from, to);
    }

    private int surfaceNear(int x, int z, int guess, int low, int high) {
        return probe.surfaceNear(x, z, guess, low, high);
    }

    /** A random source of its own for a grid point, for decoration that every chunk must build the same way. */
    public RandomSource randomAt(long salt, int x, int z) {
        return random(x, z, salt);
    }

    private RandomSource random(int cx, int cz, long salt) {
        return new XoroshiroRandomSource(mix(seed ^ salt) ^ mix(cx * 0x9E3779B97F4A7C15L + cz));
    }

    private static <T> T cached(CellCache<T> cache, int cx, int cz, java.util.function.Supplier<T> loader) {
        return cache.get(((long) cx << 32) ^ (cz & 0xFFFFFFFFL), k -> loader.get());
    }

    // --------------------------------------------------------------------------------------------- helpers --

    public static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** Smooth value noise in [-1, 1] with features about {@code scale} blocks across, for patchy decoration. */
    public double noise(long salt, double x, double z, double scale) {
        double fx = x / scale, fz = z / scale;
        int ix = Mth.floor(fx), iz = Mth.floor(fz);
        double tx = fx - ix, tz = fz - iz;
        tx = tx * tx * (3 - 2 * tx);
        tz = tz * tz * (3 - 2 * tz);
        return Mth.lerp2(tx, tz, lattice(salt, ix, iz), lattice(salt, ix + 1, iz), lattice(salt, ix, iz + 1),
                lattice(salt, ix + 1, iz + 1));
    }

    private double lattice(long salt, int x, int z) {
        long h = mix(seed ^ salt ^ mix(x * 0x9E3779B97F4A7C15L + z));
        return (h >>> 11) * 0x1.0p-53 * 2 - 1;
    }
}
