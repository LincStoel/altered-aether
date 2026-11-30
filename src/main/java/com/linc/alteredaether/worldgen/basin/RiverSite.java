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

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * One river: a spring, and two arms winding away from it to where each ends, at an island's edge, in a lake, or in a
 * pool short of something in its way. Each arm is a line of samples a few blocks apart, each with its water level,
 * half width and depth, as {@link RiverField} planned them against the terrain before any carve.
 *
 * <p>Every question about a column (is it under water, where is its bed, what does the carve open) is answered from
 * the samples alone by {@link #column}, so the carve and the fill in every chunk agree. The column belongs to the
 * nearest piece of the river, measured to its water's edge, so where two pieces overlap (at a bend, or where an arm
 * meets a pool) one of them decides.
 */
public final class RiverSite {
    /** Blocks the cut bank recedes per block of height. */
    public static final double BANK_SLOPE = 1.2;
    /** How high over the water a river's carve reaches: past the deepest gorge the plan allows. */
    public static final int CUT_ABOVE = RiverProfile.MAX_GORGE + 4;
    /** No river's carve reaches past this height: the floor of the Highlands. */
    private static final int CEILING = 139;

    /**
     * How a site is cut and dressed: how high over its water the carve reaches and the height it never passes; a plain
     * site (a Highlands creek) has grass to the water and only seagrass; {@code fountain}, if over 0, is how high over
     * the spring pool's middle a source hangs, pouring a thin column of water back into it.
     */
    public record Style(int cutAbove, int ceiling, boolean plain, int fountain) {
        /** The furthest outside its water the carve reaches. */
        public int cone() {
            return (int) Math.ceil(BANK_SLOPE * cutAbove) + 1;
        }
    }

    /** A river's style: a deep cut, under the Highlands, dressed in full. */
    public static final Style RIVER = new Style(CUT_ABOVE, CEILING, false, 0);

    public enum End {
        /** Runs out over an island's edge and falls free. */
        EDGE,
        /** Runs into a big or deep lake, at the lake's level. */
        LAKE,
        /** Ends in a pool of its own, short of a giant tree, landmark or stack. */
        POOL
    }

    /** A round pool on the river: the spring's, or the one an arm ends in. */
    public record Pool(int x, int z, double radius, double depth, int level, double phase1, double phase2) {
        double edge(double px, double pz) {
            double dx = px - x, dz = pz - z;
            double d = Math.sqrt(dx * dx + dz * dz);
            return d - radius * BasinSite.wobble(Math.atan2(dz, dx), phase1, phase2);
        }
    }

    /** One arm: its samples from the spring out, and how it ends. */
    public static final class Arm {
        final double[] x, z;
        final int[] level, fall;
        final double[] half, depth;
        final boolean[] plunge, levee;
        /** The samples that are real ground; an edge arm has one more, past the lip, that the carve runs out over. */
        final int grounded;
        final End end;
        @Nullable
        final Pool pool;

        Arm(double[] x, double[] z, int[] level, int[] fall, double[] half, double[] depth, boolean[] plunge,
            boolean[] levee, int grounded, End end, @Nullable Pool pool) {
            this.x = x;
            this.z = z;
            this.level = level;
            this.fall = fall;
            this.half = half;
            this.depth = depth;
            this.plunge = plunge;
            this.levee = levee;
            this.grounded = grounded;
            this.end = end;
            this.pool = pool;
        }

        public int samples() {
            return x.length;
        }

        public End end() {
            return end;
        }

        @Nullable
        public Pool pool() {
            return pool;
        }

        public double length() {
            double total = 0;
            for (int i = 1; i < x.length; i++) {
                total += Math.hypot(x[i] - x[i - 1], z[i] - z[i - 1]);
            }
            return total;
        }

        public int falls() {
            int count = 0;
            for (int f : fall) {
                count += f > 0 ? 1 : 0;
            }
            return count;
        }

        public int sampleX(int i) {
            return (int) Math.floor(x[i]);
        }

        public int sampleZ(int i) {
            return (int) Math.floor(z[i]);
        }

        public int level(int i) {
            return level[i];
        }

        public double x(int i) {
            return x[i];
        }

        public double z(int i) {
            return z[i];
        }

        public double half(int i) {
            return half[i];
        }

        /** How many of the samples stand on ground (an edge arm has one more past the lip). */
        public int grounded() {
            return grounded;
        }

        /** Whether the water is still at a sample: no fall at or next to it, and not running out to an edge. */
        boolean still(int i) {
            if (fall[i] > 0 || i + 1 < fall.length && fall[i + 1] > 0 || i > 0 && fall[i - 1] > 0) {
                return false;
            }
            return end != End.EDGE || i < grounded - 2;
        }
    }

    /** What {@link #column} found in one column. Reused by the caller; meaningful only where it returned true. */
    public static final class Column {
        /** The open run the carve makes, {@code lo < y <= hi}. */
        public int lo, hi;
        /** Whether the column is under the river's water, and if so its surface and the solid block it rests on. */
        public boolean wet;
        public int level, bed;
        /** How far from the water's edge, in blocks: negative inside the water. */
        public double edge;
        /** How deep the water is at its middle here, and how far across from the middle (0) to the edge (1). */
        public double depth, across;
        /** Still water (no fall near), in a pool, and a bank the plan asks to be built up to hold the water. */
        public boolean still, pool, levee;
        /** The half width of the channel here. */
        public double half;
        /**
         * Past the lip at an edge arm's end, where the water pours off: the only part of a channel that may lack a
         * bed. Everywhere else the fill builds one wherever the island has none.
         */
        public boolean spill;
    }

    private final int x, z;
    private final long salt;
    private final Arm[] arms;
    private final Pool spring;
    private final double extent;
    /** Per chunk, the pieces of river that can reach into it: {@code arm << 16 | segment}, or {@code -1 - pool}. */
    private final Long2ObjectOpenHashMap<int[]> buckets = new Long2ObjectOpenHashMap<>();
    private final Pool[] pools;
    private final Style style;
    private final int cone;

    RiverSite(int x, int z, long salt, Arm[] arms, Pool spring) {
        this(x, z, salt, arms, spring, RIVER);
    }

    RiverSite(int x, int z, long salt, Arm[] arms, Pool spring, Style style) {
        this.style = style;
        this.cone = style.cone();
        this.x = x;
        this.z = z;
        this.salt = salt;
        this.arms = arms;
        this.spring = spring;
        List<Pool> all = new ArrayList<>(3);
        all.add(spring);
        for (Arm arm : arms) {
            if (arm.pool != null) {
                all.add(arm.pool);
            }
        }
        this.pools = all.toArray(Pool[]::new);
        double far = 0;
        Long2ObjectOpenHashMap<IntArrayList> lists = new Long2ObjectOpenHashMap<>();
        for (int a = 0; a < arms.length; a++) {
            Arm arm = arms[a];
            for (int j = 0; j + 1 < arm.x.length; j++) {
                double reach = Math.max(arm.half[j], arm.half[j + 1]) + cone + 1;
                double minX = Math.min(arm.x[j], arm.x[j + 1]) - reach, maxX = Math.max(arm.x[j], arm.x[j + 1]) + reach;
                double minZ = Math.min(arm.z[j], arm.z[j + 1]) - reach, maxZ = Math.max(arm.z[j], arm.z[j + 1]) + reach;
                add(lists, minX, minZ, maxX, maxZ, a << 16 | j);
                far = Math.max(far, Math.hypot(arm.x[j + 1] - x, arm.z[j + 1] - z) + reach);
            }
        }
        for (int p = 0; p < pools.length; p++) {
            Pool pool = pools[p];
            double reach = pool.radius * BasinSite.MAX_WOBBLE + cone + 1;
            add(lists, pool.x - reach, pool.z - reach, pool.x + reach, pool.z + reach, -1 - p);
            far = Math.max(far, Math.hypot(pool.x - x, pool.z - z) + reach);
        }
        lists.forEach((key, list) -> buckets.put((long) key, list.toIntArray()));
        this.extent = far;
    }

    private static void add(Long2ObjectOpenHashMap<IntArrayList> lists, double minX, double minZ, double maxX,
                            double maxZ, int code) {
        for (int cx = (int) Math.floor(minX) >> 4; cx <= (int) Math.floor(maxX) >> 4; cx++) {
            for (int cz = (int) Math.floor(minZ) >> 4; cz <= (int) Math.floor(maxZ) >> 4; cz++) {
                lists.computeIfAbsent(key(cx, cz), k -> new IntArrayList(4)).add(code);
            }
        }
    }

    private static long key(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    public int x() {
        return x;
    }

    public int z() {
        return z;
    }

    public long salt() {
        return salt;
    }

    public Style style() {
        return style;
    }

    /** The spring's water level: the highest the river's water stands. */
    public int springLevel() {
        return spring.level;
    }

    public Pool spring() {
        return spring;
    }

    public List<Arm> arms() {
        return List.of(arms);
    }

    /** The furthest any column the river touches lies from the spring. */
    public double extent() {
        return extent;
    }

    /** Whether any of the river reaches into the chunk. */
    public boolean touchesChunk(int chunkX, int chunkZ) {
        return buckets.containsKey(key(chunkX, chunkZ));
    }

    /** Whether any of the river reaches into a block rectangle, to the chunk. */
    public boolean touchesRect(int minX, int minZ, int maxX, int maxZ) {
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                if (buckets.containsKey(key(cx, cz))) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * The river in one column.
     *
     * @return false where the river neither carves nor holds water in the column
     */
    public boolean column(int px, int pz, Column out) {
        int[] pieces = buckets.get(key(px >> 4, pz >> 4));
        if (pieces == null) {
            return false;
        }
        double cx = px + 0.5, cz = pz + 0.5;
        double best = Double.MAX_VALUE;
        int bestCode = 0;
        double bestT = 0;
        for (int code : pieces) {
            double edge;
            double t = 0;
            if (code < 0) {
                edge = pools[-1 - code].edge(cx, cz);
            } else {
                Arm arm = arms[code >> 16];
                int j = code & 0xFFFF;
                double ax = arm.x[j], az = arm.z[j], dx = arm.x[j + 1] - ax, dz = arm.z[j + 1] - az;
                double len2 = dx * dx + dz * dz;
                t = len2 < 1e-9 ? 0 : Math.max(0, Math.min(1, ((cx - ax) * dx + (cz - az) * dz) / len2));
                double qx = ax + t * dx - cx, qz = az + t * dz - cz;
                double half = arm.half[j] + t * (arm.half[j + 1] - arm.half[j]);
                edge = Math.sqrt(qx * qx + qz * qz) - half;
            }
            if (edge < best) {
                best = edge;
                bestCode = code;
                bestT = t;
            }
        }
        if (best >= cone) {
            return false;
        }
        out.edge = best;
        if (bestCode < 0) {
            Pool pool = pools[-1 - bestCode];
            out.level = pool.level;
            out.depth = pool.depth;
            double d = Math.hypot(cx - pool.x, cz - pool.z);
            double radius = d - best;
            out.half = radius;
            out.across = radius <= 0 ? 1 : Math.min(1, d / radius);
            out.still = true;
            out.pool = true;
            out.levee = false;
            out.spill = false;
        } else {
            Arm arm = arms[bestCode >> 16];
            int j = bestCode & 0xFFFF;
            int k = bestT < 0.5 ? j : j + 1;
            out.level = arm.level[k];
            out.depth = arm.depth[j] + bestT * (arm.depth[j + 1] - arm.depth[j]) + (arm.plunge[k] ? 1 : 0);
            out.half = arm.half[j] + bestT * (arm.half[j + 1] - arm.half[j]);
            out.across = Math.min(1, (best + out.half) / Math.max(1e-6, out.half));
            out.still = arm.still(k);
            out.pool = false;
            out.levee = arm.levee[k];
            out.spill = arm.end == End.EDGE && j >= arm.grounded - 1 && bestT > 0;
        }
        out.hi = Math.min(style.ceiling(), out.level + style.cutAbove());
        if (best < 0) {
            out.wet = true;
            double a = Math.max(0, Math.min(1, out.across));
            out.bed = (int) Math.floor(out.level + 1 - out.depth * Math.pow(1 - a * a, 0.7));
            out.bed = Math.min(out.bed, out.level - 1);
            out.lo = out.bed;
        } else {
            out.wet = false;
            out.bed = out.level;
            out.lo = (int) Math.floor(out.level + best / BANK_SLOPE);
        }
        return out.lo < out.hi;
    }

    /** Whether a point is in the river's water, for spawn rules. */
    public boolean inWater(int px, int py, int pz) {
        Column column = new Column();
        return column(px, pz, column) && column.wet && py > column.bed && py <= column.level;
    }
}
