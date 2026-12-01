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
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The Highlands' creeks, at most one in each {@value #CELL}-block cell, as a pure function of the seed. A creek's pond
 * sits on one of the islets, read off the islets' own noises (the {@code HighlandsMarker}'s footprint, presence and
 * top), so finding one never evaluates the terrain. From the pond a stream winds out to where open sky lies ahead, and
 * {@link CreekSite} grows the islet to carry it there. The tall Aether's alone.
 */
public final class CreekField {
    static final int CELL = 512;
    /** The pond keeps this far inside its cell, so a creek, its land and its trim lie wholly in its own cell. */
    private static final int MARGIN = 96;
    private static final int GRID = 16, ATTEMPTS = 6, BEARINGS = 8;
    private static final double BASE_CHANCE = 0.6;
    /** Below this the footprint can't hold an islet anywhere (its least threshold is 0.42). */
    private static final double FOOTPRINT_MIN = 0.42;
    /** How far into an islet the pond must sit. */
    private static final double PRESENCE_MIN = 1.0;
    /** Open sky, as far as the islets' presence goes. */
    private static final double OPEN = -0.5;
    private static final double MIN_POND = 3, MAX_POND = 6, MIN_POND_DEPTH = 2, MAX_POND_DEPTH = 4;
    private static final double MIN_HALF = 1, MAX_HALF = 2, MIN_DEPTH = 1, MAX_DEPTH = 3;
    /** How far past the pond's edge the stream runs at least, and at most. */
    private static final double MIN_RUN = 12, MAX_RUN = 40;
    private static final double STEP = 2;
    /** The share of ponds with a fountain, and its height over the water. */
    private static final double FOUNTAIN_CHANCE = 0.4;
    private static final int MIN_FOUNTAIN = 3, MAX_FOUNTAIN = 5;
    /** How far past the lip the carve runs out over the open sky. */
    private static final double BEYOND = 4;
    /** A creek's cut: shallow, so the islets round it are left alone. */
    private static final int CUT_ABOVE = 6;
    private static final long SALT = 0xC4EE_C0DE_5EED_1234L;

    private static final Map<ResourceKey<Level>, CreekField> FIELDS = new ConcurrentHashMap<>();

    public static void put(ResourceKey<Level> dimension, @Nullable CreekField field) {
        if (field == null) {
            FIELDS.remove(dimension);
        } else {
            FIELDS.put(dimension, field);
        }
    }

    @Nullable
    public static CreekField get(ResourceKey<Level> dimension) {
        return FIELDS.get(dimension);
    }

    private final long seed;
    private final DensityFunction footprint, presence, top;
    @Nullable
    private final BasinField basins;
    private final double chance;
    private final CellCache<Optional<CreekSite>> creeks = new CellCache<>(1 << 12);
    private final Map<String, AtomicInteger> rejections = new ConcurrentHashMap<>();

    public CreekField(long seed, DensityFunction footprint, DensityFunction presence, DensityFunction top,
                      @Nullable BasinField basins) {
        this.seed = seed;
        this.footprint = footprint;
        this.presence = presence;
        this.top = top;
        this.basins = basins;
        this.chance = WorldgenConfig.get(AACommonConfig.BASIN_ENABLED.get("creek"))
                ? BASE_CHANCE / WorldgenConfig.get(AACommonConfig.BASIN_RARITY.get("creek")) : 0;
    }

    // ---------------------------------------------------------------------------------------------- queries --

    /** The calling thread's last cell and column, held weakly so an idle worker keeps no closed world alive. */
    private static final class Recent {
        java.lang.ref.WeakReference<CreekField> owner = new java.lang.ref.WeakReference<>(null);
        int cx = Integer.MIN_VALUE, cz = Integer.MIN_VALUE;
        CreekSite site;
        final CreekSite.Column column = new CreekSite.Column();
    }

    private static final ThreadLocal<Recent> RECENT = ThreadLocal.withInitial(Recent::new);

    /** The terrain with any creek's land grown into it. */
    public double density(int x, int y, int z, double terrain) {
        if (chance <= 0) {
            return terrain;
        }
        Recent recent = RECENT.get();
        int cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
        if (recent.owner.get() != this || recent.cx != cx || recent.cz != cz) {
            recent.owner = new java.lang.ref.WeakReference<>(this);
            recent.cx = cx;
            recent.cz = cz;
            recent.site = creek(cx, cz).orElse(null);
            recent.column.site = null;
        }
        return recent.site == null ? terrain : recent.site.density(x, y, z, terrain, recent.column);
    }

    /** The water of any creek reaching into a chunk, as rivers to carve and fill. */
    public List<RiverSite> riversInChunk(int chunkX, int chunkZ) {
        List<RiverSite> found = new ArrayList<>(1);
        if (chance <= 0) {
            return found;
        }
        creek(Math.floorDiv(chunkX << 4, CELL), Math.floorDiv(chunkZ << 4, CELL))
                .filter(site -> site.river().touchesChunk(chunkX, chunkZ)).ifPresent(site -> found.add(site.river()));
        return found;
    }

    public Optional<CreekSite> creekInCell(int cx, int cz) {
        return chance <= 0 ? Optional.empty() : creek(cx, cz);
    }

    public int cell() {
        return CELL;
    }

    public Map<String, Integer> rejections() {
        Map<String, Integer> out = new java.util.TreeMap<>();
        rejections.forEach((k, v) -> out.put(k, v.get()));
        return out;
    }

    private Optional<CreekSite> creek(int cx, int cz) {
        return creeks.get(((long) cx << 32) ^ (cz & 0xFFFFFFFFL), k -> Optional.ofNullable(find(cx, cz)));
    }

    @Nullable
    private <T> T reject(String reason) {
        rejections.computeIfAbsent(reason, k -> new AtomicInteger()).incrementAndGet();
        return null;
    }

    // ------------------------------------------------------------------------------------------- the search --

    @Nullable
    private CreekSite find(int cx, int cz) {
        RandomSource random = new XoroshiroRandomSource(BasinField.mix(seed ^ SALT)
                ^ BasinField.mix(cx * 0x9E3779B97F4A7C15L + cz));
        if (random.nextDouble() >= chance) {
            return null;
        }
        long salt = random.nextLong();
        // The islets' middles over the cell, on a coarse grid of their own noises.
        List<int[]> spots = new ArrayList<>();
        for (int x = cx * CELL + MARGIN; x <= (cx + 1) * CELL - MARGIN; x += GRID) {
            for (int z = cz * CELL + MARGIN; z <= (cz + 1) * CELL - MARGIN; z += GRID) {
                if (sample(footprint, x, z) >= FOOTPRINT_MIN && sample(presence, x, z) >= PRESENCE_MIN) {
                    spots.add(new int[]{x, z});
                }
            }
        }
        if (spots.isEmpty()) {
            return reject("no_islet");
        }
        for (int attempt = 0; attempt < ATTEMPTS && !spots.isEmpty(); attempt++) {
            int[] spot = spots.remove(random.nextInt(spots.size()));
            int x = spot[0] + random.nextInt(GRID) - GRID / 2, z = spot[1] + random.nextInt(GRID) - GRID / 2;
            if (sample(presence, x, z) < PRESENCE_MIN) {
                reject("pond_off_islet");
                continue;
            }
            // An atoll reshapes the islets round it, which the noise knows nothing of.
            if (basins != null && !basins.atollsTouching(x - MARGIN, z - MARGIN, x + MARGIN, z + MARGIN).isEmpty()) {
                reject("atoll");
                continue;
            }
            CreekSite site = plan(x, z, BasinField.mix(salt + attempt));
            if (site != null) {
                return site;
            }
        }
        return null;
    }

    @Nullable
    private CreekSite plan(int x, int z, long salt) {
        RandomSource random = new XoroshiroRandomSource(salt);
        double pond = Mth.lerp(random.nextDouble(), MIN_POND, MAX_POND);
        double pondDepth = Mth.lerp(random.nextDouble(), MIN_POND_DEPTH, MAX_POND_DEPTH);
        double amplitude = Math.toRadians(Mth.lerp(random.nextDouble(), 30, 50));
        double wavelength = Mth.lerp(random.nextDouble(), 18, 32);
        double phase = random.nextDouble() * Mth.TWO_PI;
        int fountain = random.nextDouble() < FOUNTAIN_CHANCE
                ? MIN_FOUNTAIN + random.nextInt(MAX_FOUNTAIN - MIN_FOUNTAIN + 1) : 0;
        double phase1 = random.nextDouble() * Mth.TWO_PI, phase2 = random.nextDouble() * Mth.TWO_PI;
        int start = random.nextInt(BEARINGS);
        int level = (int) Math.floor(sample(top, x, z));
        for (int b = 0; b < BEARINGS; b++) {
            double bearing = (start + b) * Mth.TWO_PI / BEARINGS;
            List<double[]> points = trace(x, z, bearing, pond, amplitude, wavelength, phase);
            if (points == null) {
                continue;
            }
            CreekSite site = build(x, z, level, salt, points, pond, pondDepth, fountain, phase1, phase2);
            if (site != null) {
                return site;
            }
        }
        return reject("no_way_off");
    }

    /**
     * The stream's line from the pond's middle, winding about a bearing, to the first point past the pond where open
     * sky lies ahead: there the islet ends, or is made to. Null if the islet runs on too far that way, or an atoll's
     * islet is in the way.
     */
    @Nullable
    private List<double[]> trace(int x, int z, double bearing, double pond, double amplitude, double wavelength,
                                 double phase) {
        List<double[]> points = new ArrayList<>();
        double px = x + 0.5, pz = z + 0.5;
        points.add(new double[]{px, pz});
        for (double s = STEP; s <= pond + MAX_RUN; s += STEP) {
            double heading = bearing + amplitude * Math.sin(Mth.TWO_PI * s / wavelength + phase);
            px += Math.cos(heading) * STEP;
            pz += Math.sin(heading) * STEP;
            points.add(new double[]{px, pz});
            if (s >= pond + MIN_RUN && open(px, pz, heading)) {
                // The carve runs a little way on past the lip, over the open sky.
                points.add(new double[]{px + Math.cos(heading) * BEYOND, pz + Math.sin(heading) * BEYOND});
                return points;
            }
        }
        return reject("islet_runs_on");
    }

    /** Whether open sky lies ahead of a point: no islet a few blocks on, nor a little to either side. */
    private boolean open(double x, double z, double heading) {
        for (double ahead = 3; ahead <= 12; ahead += 3) {
            for (double side = -3; side <= 3; side += 3) {
                double ox = x + Math.cos(heading) * ahead - Math.sin(heading) * side;
                double oz = z + Math.sin(heading) * ahead + Math.cos(heading) * side;
                if (sample(presence, (int) Math.floor(ox), (int) Math.floor(oz)) > OPEN) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The stream's levels, stepping down a block every so often from the pond to the lip, and the site itself. */
    @Nullable
    private CreekSite build(int x, int z, int level, long salt, List<double[]> points, double pond, double pondDepth,
                            int fountain, double phase1, double phase2) {
        int n = points.size();
        int grounded = n - 1;
        double run = (grounded - 1) * STEP - pond;
        int drop = Mth.clamp((int) Math.round(run / 10), 1, 4);
        int[] ground = new int[grounded];
        double[] xs = new double[n], zs = new double[n], half = new double[n], depth = new double[n];
        for (int i = 0; i < n; i++) {
            xs[i] = points.get(i)[0];
            zs[i] = points.get(i)[1];
            double s = i * STEP;
            double w = 0.5 + 0.5 * noise1(salt ^ 0x55, s / 9);
            half[i] = Mth.lerp(w, MIN_HALF, MAX_HALF);
            depth[i] = Mth.lerp(0.5 + 0.5 * noise1(salt ^ 0x66, s / 7), MIN_DEPTH, MAX_DEPTH);
            if (i < grounded) {
                double along = Math.max(0, s - pond - 2) / Math.max(1, run - 2);
                ground[i] = level + 1 - (int) Math.floor(drop * Math.min(1, along));
            }
        }
        RiverProfile profile = new RiverProfile();
        RiverProfile.Result result = profile.solve(ground,
                new RiverProfile.Forced[]{new RiverProfile.Forced(0, 0, level)}, Integer.MIN_VALUE);
        if (result == null) {
            return reject("profile_" + profile.failure());
        }
        int[] levels = java.util.Arrays.copyOf(result.level(), n);
        levels[n - 1] = levels[n - 2];
        int[] fall = java.util.Arrays.copyOf(result.fall(), n);
        boolean[] plunge = java.util.Arrays.copyOf(result.plunge(), n);
        RiverSite.Arm arm = new RiverSite.Arm(xs, zs, levels, fall, half, depth, plunge, new boolean[n], grounded,
                RiverSite.End.EDGE, null);
        RiverSite.Pool spring = new RiverSite.Pool(x, z, pond, pondDepth, level, phase1, phase2);
        RiverSite river = new RiverSite(x, z, salt, new RiverSite.Arm[]{arm}, spring,
                new RiverSite.Style(CUT_ABOVE, 319, true, fountain));
        return new CreekSite(river);
    }

    private static double sample(DensityFunction function, int x, int z) {
        return function.compute(new DensityFunction.SinglePointContext(x, 200, z));
    }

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
