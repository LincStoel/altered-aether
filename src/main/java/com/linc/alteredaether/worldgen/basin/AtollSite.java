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

import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A ring of land around a lagoon, floating among the Highlands' islets. Seen in profile: a bowl-shaped lagoon floor
 * rising to a beach, a low sandy crest, and an outer shore. Horizontal sizes are in blocks; vertical ones are scaled by
 * {@code vertical} for the height mode.
 *
 * <p>An atoll is set into an islet of its own (see {@link #setIn()}): a lens of land a little wider than the atoll,
 * built round it wherever it stands and merging with any of the Highlands' own islets it touches. The land is trimmed
 * down to the atoll's surface, and the atoll's body, a shell sagging deepest under the lagoon, is joined smoothly to the
 * islet beneath. A double atoll is built whole instead, with a cone of rock hanging underneath and a scatter of small
 * islets round it; the Highlands' islets merge with it too, trimmed down to its surface over it.
 *
 * @param type      the lagoon's basin type, always an atoll lagoon
 * @param lagoon    radius of the lagoon floor where it meets the beach
 * @param outer     radius where the outer shore ends
 * @param top       height of the crest's base; the lagoon's water stands two blocks below it
 * @param inner     the second ring and islet of a double atoll, or null for a single ring
 * @param islets    the small islets round a double atoll; empty on a single one
 * @param influence beyond the shore plus this, the atoll leaves the terrain alone
 */
public record AtollSite(BasinType type, int x, int z, double lagoon, double outer, int top, double depth,
                        double vertical, double phase1, double phase2, @Nullable Inner inner, List<Islet> islets,
                        double influence) {
    /** A double atoll's influence, covering the islets round it. */
    static final double DOUBLE_INFLUENCE = 46;
    /** A set-in atoll's body: this deep under its surface at the shore, and this much more under its middle. */
    static final double SHELL = 4, SAG = 6;
    /** Beyond a set-in atoll's shore, the land is trimmed to a slope rising this many blocks per block. */
    static final double TRIM_SLOPE = 1.2;
    /** How softly a set-in atoll's body joins the islet under it, in density units of a tenth of a block. */
    static final double BLEND = 0.8;
    /** Past the edge of an atoll's own islet, the land is still trimmed this far round the lagoon. */
    static final double REACH = 12;
    /** An atoll's islet's underside: this far under its surface at the rim, and this much more under its middle. */
    static final double ISLET_RIM = 10, ISLET_SAG = 24;
    /** The deepest any atoll's land reaches under its top, for keeping it clear of the Highlands' floor. */
    static final double SINGLE_DEPTH = 1 + ISLET_RIM + ISLET_SAG, DOUBLE_DEPTH = 52;

    /**
     * A single atoll, on an islet of its own that reaches {@link #pad(double)} past its shore.
     */
    static AtollSite single(int x, int z, double lagoon, double outer, int top, double depth, double vertical,
                            double phase1, double phase2) {
        return new AtollSite(BasinType.ATOLL_LAGOON, x, z, lagoon, outer, top, depth, vertical, phase1, phase2, null,
                List.of(), pad(outer) * 1.35 + REACH + 2);
    }

    /** How far, on average, an atoll's islet reaches past its shore: a quarter of its radius, and never under 6. */
    static double pad(double outer) {
        return Math.max(6, 0.25 * outer);
    }

    /**
     * A double atoll's inner ring island, standing in the lagoon with two channels cut through it, and the islet at
     * the very centre.
     *
     * @param ring     the ring's centre line, as a fraction of the lagoon radius
     * @param width    the ring's half width at the water line, in blocks
     * @param islet    the islet's radius at the water line, in blocks
     * @param channel  bearing of the first channel through the ring
     * @param apart    angle from the first channel to the second
     */
    public record Inner(double ring, double width, double islet, double channel, double apart) {
    }

    /**
     * One of the small islets round a double atoll: a domed lens {@code radius} across, its centre {@code (dx, dz)}
     * from the atoll's and its rim {@code rise} blocks over the atoll's top.
     */
    public record Islet(double dx, double dz, double radius, double rise, double phase) {
    }

    public boolean isDouble() {
        return inner != null;
    }

    /** Set into an islet of its own, rather than standing alone in a moat: every atoll lagoon but a double. */
    public boolean setIn() {
        return type == BasinType.ATOLL_LAGOON && inner == null;
    }

    /** The same site at another place and height. */
    AtollSite at(int x, int z, int top) {
        return new AtollSite(type, x, z, lagoon, outer, top, depth, vertical, phase1, phase2, inner, islets, influence);
    }

    public double extent() {
        return outer * BasinSite.MAX_WOBBLE + influence;
    }

    /**
     * Where a chest may lie on the bed, as {x, z}: the middle of a lagoon, where it is deepest; on a double atoll, the
     * water between the islet and the inner ring, the heart of the ring within a ring (or the outer lagoon, should that
     * water be too narrow).
     */
    public int[] treasure() {
        if (inner != null) {
            double bearing = inner.channel() + inner.apart() / 2;
            double in = lagoon * BasinSite.wobble(bearing, phase1, phase2);
            double centre = in * inner.ring();
            double gap = centre - inner.width() - inner.islet();
            double r = gap >= 3 ? inner.islet() + gap / 2 : (centre + inner.width() + in) / 2;
            return new int[]{x + Mth.floor(Math.cos(bearing) * r), z + Mth.floor(Math.sin(bearing) * r)};
        }
        return new int[]{x, z};
    }

    /** The lagoon's water, for the basin fill. */
    public BasinSite lagoonBasin() {
        return new BasinSite(type, x, z, lagoon + 1, depth, top - 2, phase1, phase2);
    }

    /**
     * The atoll laid over the Highlands around it: set into an islet of its own, or a double atoll with its own small
     * islets round it. Either merges with the Highlands' islets it touches. {@code terrain} is the density the atoll
     * replaces.
     */
    public double density(int px, int py, int pz, double terrain) {
        // Everything but the height depends only on the column: worked out once per column (see Column).
        Column column = column(px, pz);
        double distance = column.distance;
        if (distance > extent()) {
            return terrain;
        }
        double angle = column.angle;
        double scale = column.scale;
        double in = lagoon * scale, out = outer * scale;
        boolean setIn = setIn();
        if (setIn && distance > out + influence) {
            return terrain;
        }
        // A set-in atoll's outer shore falls only to the level of its islet.
        double fall = setIn ? 3 : 8;
        if (setIn) {
            terrain = hostIslet(distance, column.padWobble, out, py, terrain);
            if (distance > out) {
                return setInDensity(top + (2 - fall) * vertical, distance - out, 0, py, terrain);
            }
        }
        // Islets reaching over a double atoll's shore are trimmed to a slope rising away from it.
        double surrounding = distance > out
                ? Math.min(terrain, 0.1 * (top - (fall - 2) * vertical + TRIM_SLOPE * (distance - out) - py))
                : terrain;
        if (!setIn) {
            for (int i = 0; i < islets.size(); i++) {
                surrounding = Math.max(surrounding, isletDensity(islets.get(i), column.isletDistance[i],
                        column.isletRadius[i], py));
            }
        }
        if (distance > out) {
            return surrounding;
        }
        double surface = column.surface;
        double t = distance / out;
        if (setIn) {
            return setInDensity(surface, 0, 1 - t * t, py, terrain);
        }
        double underside = top - vertical * (10 + 42 * (1 - t * t));
        double ring = Mth.clamp(0.1 * Math.min(surface - py, py - underside), -1, 1);
        // Islets reaching into it are trimmed to its surface, so none rises out of the lagoon.
        return smoothMax(ring, Math.min(surrounding, 0.1 * (surface - py)), BLEND);
    }

    /** The column-only part of {@link #density}, kept per thread for the last few (site, column) pairs. */
    private static final class Column {
        @Nullable
        AtollSite site;
        int x, z;
        double distance, angle, scale, padWobble, surface;
        double[] isletDistance = new double[0], isletRadius = new double[0];
    }

    /** A few slots, as one sample asks up to three atolls (the three grids) about the same column. */
    private static final ThreadLocal<Column[]> COLUMNS = ThreadLocal.withInitial(() -> new Column[]{
            new Column(), new Column(), new Column(), new Column()});
    private static final ThreadLocal<int[]> NEXT_COLUMN = ThreadLocal.withInitial(() -> new int[1]);

    private Column column(int px, int pz) {
        Column[] slots = COLUMNS.get();
        for (Column slot : slots) {
            if (slot.site == this && slot.x == px && slot.z == pz) {
                return slot;
            }
        }
        int[] next = NEXT_COLUMN.get();
        Column column = slots[next[0]];
        next[0] = (next[0] + 1) & (slots.length - 1);
        column.site = this;
        column.x = px;
        column.z = pz;
        double dx = px - x, dz = pz - z;
        column.distance = Math.sqrt(dx * dx + dz * dz);
        if (column.distance > extent()) {
            return column;
        }
        column.angle = Math.atan2(dz, dx);
        column.scale = BasinSite.wobble(column.angle, phase1, phase2);
        double in = lagoon * column.scale, out = outer * column.scale;
        column.padWobble = 1 + 0.35 * Math.sin(2 * column.angle + phase1 + phase2);
        if (column.distance <= out) {
            column.surface = surface(column.distance, column.angle, in, out);
        }
        if (!setIn()) {
            if (column.isletDistance.length < islets.size()) {
                column.isletDistance = new double[islets.size()];
                column.isletRadius = new double[islets.size()];
            }
            for (int i = 0; i < islets.size(); i++) {
                Islet islet = islets.get(i);
                double ix = px - x - islet.dx(), iz = pz - z - islet.dz();
                double d = Math.sqrt(ix * ix + iz * iz);
                column.isletDistance[i] = d;
                column.isletRadius[i] = d > islet.radius() * 1.25 ? 0
                        : islet.radius() * (1 + 0.18 * Math.sin(3 * Math.atan2(iz, ix) + islet.phase()));
            }
        }
        return column;
    }

    /** The atoll's ground height at a column within its shore. */
    private double surface(double distance, double angle, double in, double out) {
        double fall = setIn() ? 3 : 8;
        double crest = in + (out - in) * 0.45;
        double surface;
        if (distance <= in) {
            surface = top - 1 - depth * Math.pow(1 - (distance / in) * (distance / in), 0.6);
            if (inner != null) {
                surface = Math.max(surface, innerSurface(distance, in, angle));
            }
        } else if (distance <= crest) {
            surface = top - 1 + 2 * vertical * smooth((distance - in) / (crest - in));
        } else {
            surface = top + 2 * vertical - fall * vertical * smooth((distance - crest) / (out - crest));
        }
        return surface;
    }

    /**
     * The islet a set-in atoll stands on, merged smoothly with any of the Highlands' own it touches. Flat at the atoll's
     * shore level as far as the shore, then falling three blocks to a wobbling rim; its underside hangs deepest under
     * the lagoon.
     */
    private double hostIslet(double distance, double padWobble, double out, int py, double terrain) {
        double pad = pad(outer) * padWobble;
        double edge = out + pad;
        if (distance >= edge) {
            return terrain;
        }
        double shore = top - vertical;
        double surface = distance <= out ? shore : shore - 3 * vertical * smooth((distance - out) / pad);
        double t = distance / edge;
        double underside = top - vertical * (ISLET_RIM + ISLET_SAG * (1 - t * t));
        double islet = Mth.clamp(0.1 * Math.min(Math.min(surface - py, py - underside), 3 * (edge - distance)),
                -1, 1);
        return smoothMax(terrain, islet, BLEND);
    }

    /** One of a double atoll's small islets: a gently domed top and a rounded underside, deepest under its middle. */
    private double isletDensity(Islet islet, double distance, double r, int py) {
        if (distance > islet.radius() * 1.25) {
            return -1;
        }
        if (distance >= r) {
            return -1;
        }
        double t = distance / r, rim = top + islet.rise() * vertical;
        double surface = rim + 2 * vertical * (1 - t * t);
        double underside = rim - vertical * (3 + 11 * (1 - t * t));
        return Mth.clamp(0.1 * Math.min(Math.min(surface - py, py - underside), 3 * (r - distance)), -1, 1);
    }

    /**
     * A set-in atoll over its islet. The land is trimmed down to the atoll's surface, and beyond its shore to a slope
     * rising away from it, so nothing stands over the lagoon. Under the surface, the atoll's body is a shell joined
     * smoothly to the islet: where the islet is thick the shell is lost inside it, and where the bowl goes deeper the
     * two undersides blend. Past the shore the body tapers to nothing, so its edge is no wall.
     *
     * @param surface the atoll's ground height here; beyond its shore, the height at the shore
     * @param past    how far beyond the shore this column is, 0 within it
     * @param sag     0 at the shore, rising to 1 where the body hangs deepest
     */
    private double setInDensity(double surface, double past, double sag, int py, double terrain) {
        double trim = 0.1 * (surface + TRIM_SLOPE * past - py);
        double bodyTop = surface - past, underside = surface - vertical * (SHELL + SAG * sag) + past;
        if (bodyTop <= underside) {
            return Math.min(terrain, trim);
        }
        double body = Mth.clamp(0.1 * Math.min(bodyTop - py, py - underside), -1, 1);
        return Math.min(smoothMax(terrain, body, BLEND), trim);
    }

    /** The larger of two densities, with the crease where they cross rounded off over {@code k}. */
    private static double smoothMax(double a, double b, double k) {
        double h = Mth.clamp(0.5 + 0.5 * (a - b) / k, 0, 1);
        return Mth.lerp(h, b, a) + k * h * (1 - h);
    }

    /**
     * The inner ring and the islet, as a ground height to set against the lagoon floor. The water stands at
     * {@code top - 2}: the ring's crest is three blocks over it, falling away in a rounded bank to the floor, except
     * where a channel cuts it down below the water; the islet is a mound five blocks high.
     */
    private double innerSurface(double distance, double in, double angle) {
        Inner ring = inner;
        double water = top - 2;
        double centre = in * ring.ring();
        double across = Math.abs(distance - centre) / ring.width();
        double bank = water + 3 * vertical - across * across * 3 * vertical;
        double gate = Math.max(channel(angle, ring.channel()), channel(angle, ring.channel() + ring.apart()));
        bank -= gate * 6 * vertical;
        double t = distance / ring.islet();
        double islet = water + 5 * vertical - t * t * 5 * vertical;
        return Math.max(bank, islet);
    }

    /** 1 in the middle of a channel at {@code bearing}, falling smoothly to 0 at its banks. */
    private static double channel(double angle, double bearing) {
        double off = Math.abs(Mth.wrapDegrees(Math.toDegrees(angle - bearing)));
        return smooth(1 - off / 9);
    }

    /** The islet's centre, for the tree that crowns it, or null on a single atoll. */
    @Nullable
    public net.minecraft.core.BlockPos isletCentre() {
        return inner == null ? null : new net.minecraft.core.BlockPos(x, top, z);
    }

    private static double smooth(double t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
