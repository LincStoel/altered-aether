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

/**
 * A Highlands creek: a small pond on an islet and a stream winding from it to the islet's edge, where it runs off into
 * the sky. Its water is a {@link RiverSite} of one arm with the pond as its spring pool, carved and filled as the
 * rivers are. The islet is grown to fit: a flat shelf round the pond and a tongue of land along the stream, stepping
 * down with it, merged smoothly with the islet it stands on and trimmed level where that islet stood higher. The
 * tongue ends square at the stream's end, so the water has a lip to pour over.
 */
public final class CreekSite {
    /** How far the pond's shelf reaches past its water, and the tongue past the stream's. */
    static final double SHELF = 4, TONGUE = 4;
    /** How far past the shelf and tongue the land rounds off into the islet's rim. */
    static final double RIM = 3;
    /** How far past the rim higher ground of the islet is trimmed back, in a slope rising away. */
    static final double TRIM = 10;
    /** How deep the grown land hangs under its top: at its rim, and at most under the middle. */
    static final double HANG_RIM = 5, HANG_MID = 9;

    private final RiverSite river;
    private final RiverSite.Arm arm;
    private final int px, pz, level;
    private final double pondRadius, shelf;
    private final double extent;

    CreekSite(RiverSite river) {
        this.river = river;
        this.arm = river.arms().getFirst();
        RiverSite.Pool pond = river.spring();
        this.px = pond.x();
        this.pz = pond.z();
        this.level = pond.level();
        this.pondRadius = pond.radius();
        this.shelf = pond.radius() * BasinSite.MAX_WOBBLE + SHELF;
        double far = shelf;
        for (int i = 0; i < arm.samples(); i++) {
            far = Math.max(far, Math.hypot(arm.x(i) - px, arm.z(i) - pz) + arm.half(i) + TONGUE);
        }
        this.extent = far + RIM + TRIM + 2;
    }

    public RiverSite river() {
        return river;
    }

    public int x() {
        return px;
    }

    public int z() {
        return pz;
    }

    /** The pond's water level. */
    public int level() {
        return level;
    }

    public double pondRadius() {
        return pondRadius;
    }

    public double streamLength() {
        return arm.length();
    }

    public int fountain() {
        return river.style().fountain();
    }

    /** The furthest any of the creek's land, trim or water lies from the pond's middle. */
    public double extent() {
        return extent;
    }

    /**
     * The terrain with the creek's land grown into it. {@code terrain} is the density the Highlands give the block;
     * {@code column} is the calling thread's memo of the column's plan.
     */
    public double density(int x, int y, int z, double terrain, Column column) {
        if (y < level - 30 || y > level + 30) {
            return terrain;
        }
        if (column.site != this || column.x != x || column.z != z) {
            column.site = this;
            column.x = x;
            column.z = z;
            plan(x, z, column);
        }
        double out = column.out, toPond = column.toPond;
        int surface = column.surface;
        if (out > RIM + TRIM) {
            return terrain;
        }
        double result = terrain;
        if (out < RIM) {
            // The grown land: level with the creek's banks, rounding off over the rim, its underside sagging under
            // the middle.
            double top = surface - 2 * smooth(out / RIM);
            double middle = Math.max(0, 1 - toPond / (shelf + 12));
            double underside = surface - HANG_RIM - HANG_MID * middle;
            double body = Mth.clamp(0.1 * Math.min(Math.min(top - y, y - underside), 3 * (RIM - out)), -1, 1);
            result = smoothMax(terrain, body, AtollSite.BLEND);
        }
        // Whatever of the islet stood higher is cut down to the creek's banks, and past them to a slope rising away.
        return Math.min(result, 0.1 * (surface + AtollSite.TRIM_SLOPE * out - y));
    }

    /** The creek's land in the last column a thread asked about: the density asks for every block down a column. */
    static final class Column {
        CreekSite site;
        int x, z, surface;
        double out, toPond;
    }

    private void plan(int x, int z, Column column) {
        double dx = x + 0.5 - px, dz = z + 0.5 - pz;
        double toPond = Math.sqrt(dx * dx + dz * dz);
        column.toPond = toPond;
        if (toPond > extent) {
            column.out = Double.MAX_VALUE;
            return;
        }
        // How far out of the shelf or the tongue the column lies (0 inside), and the ground the creek wants there.
        double out = Math.max(0, toPond - shelf);
        int surface = level + 1;
        double cx = x + 0.5, cz = z + 0.5;
        int samples = arm.grounded();
        for (int j = 0; j + 1 < samples; j++) {
            double ax = arm.x(j), az = arm.z(j), sx = arm.x(j + 1) - ax, sz = arm.z(j + 1) - az;
            double len2 = sx * sx + sz * sz;
            double t = len2 < 1e-9 ? 0 : ((cx - ax) * sx + (cz - az) * sz) / len2;
            // Past the stream's end the tongue stops square: there is the lip the water pours over.
            if (j + 2 == samples && t > 1) {
                continue;
            }
            t = Mth.clamp(t, 0, 1);
            double qx = ax + t * sx - cx, qz = az + t * sz - cz;
            double half = arm.half(j) + t * (arm.half(j + 1) - arm.half(j));
            double beyond = Math.max(0, Math.sqrt(qx * qx + qz * qz) - half - TONGUE);
            if (beyond < out || beyond == out && toPond > shelf) {
                out = beyond;
                surface = arm.level(t < 0.5 ? j : j + 1) + 1;
            }
        }
        column.out = out;
        column.surface = surface;
    }

    private static double smooth(double t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static double smoothMax(double a, double b, double k) {
        double h = Mth.clamp(0.5 + 0.5 * (a - b) / k, 0, 1);
        return Mth.lerp(h, b, a) + k * h * (1 - h);
    }
}
