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
package com.linc.alteredaether.compat.sail;

import com.linc.alteredaether.config.AAServerConfig;
import com.linc.alteredaether.essence.EssenceSites;
import com.linc.alteredaether.worldgen.essence.EssenceField;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import org.joml.Vector3dc;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * What the currents give each ship carrying Aether sails, worked out on the server thread from its sails' Sable ticks
 * (once per ship per tick, whichever sail comes first) and read by every sail's physics tick:
 *
 * <ul>
 *   <li>how strong the currents are where the ship is ({@link SailMath#height} times {@link SailMath#channel}),
 *   every {@link #INTERVAL} ticks;</li>
 *   <li>how fast its sails can drive it ({@link SailMath#topSpeed}): its lit sails' full pushes over the last tick,
 *   summed, over its mass;</li>
 *   <li>how much of the push is left in its direction of travel before it outruns the loaded world
 *   ({@link SailMath#speedCap}), every {@link #LOOK_INTERVAL} ticks, unless the config's {@code slow_near_unloaded}
 *   is off.</li>
 * </ul>
 *
 * <p>The look-ahead only asks whether the world ahead is already loaded and ticking entities (as a Sable ship must be
 * over, or it's put away), never loading or waiting on anything: at most {@link #LOOK} / {@link #STEP} map lookups per
 * ship per check.
 */
public final class SailShips {
    static final int INTERVAL = 10;
    static final int LOOK_INTERVAL = 2;
    /** Below this speed (blocks a second) the ship can't be outrunning anything. */
    private static final double SLOW = 1;
    /** How far ahead the look-ahead looks, and its step, in blocks. */
    private static final int LOOK = 256, STEP = 16;
    private static final long NEVER = -1_000_000;
    private static final Map<ServerSubLevel, Ship> SHIPS = Collections.synchronizedMap(new WeakHashMap<>());

    /** One ship's currents. Written on the server thread; read, and its pushes summed, from physics. */
    public static final class Ship {
        /** Game times of the last update, strength check and look-ahead; far enough back that the first is due. */
        private long ticked = NEVER, checked = NEVER, looked = NEVER;
        private long cell = Long.MIN_VALUE;
        volatile double strength = 1;
        /** The share of the push left along {@link #headingX}, {@link #headingZ}. */
        volatile double cap = 1;
        volatile double headingX, headingZ;
        volatile int ready = LOOK;
        /** The fastest the sails can drive the ship, blocks a second. */
        volatile double top = Double.MAX_VALUE;
        /** The sails' pushes, summed over the tick so far and over the last whole tick. */
        private double pushing, pushed;

        /** The share of a push (x, z) in the world that is left: only a push with the ship's travel is held back. */
        double capFor(double x, double z) {
            return x * headingX + z * headingZ > 0 ? cap : 1;
        }

        /** Counts a sail's full push toward this tick's sum. Server thread only. */
        void pushes(double push) {
            pushing += push;
        }
    }

    /**
     * Brings the ship's currents up to date, once a tick (the first of its sails to tick calls it; each sail then counts
     * its push with {@link Ship#pushes}).
     */
    static Ship update(ServerSubLevel subLevel) {
        Ship ship = SHIPS.computeIfAbsent(subLevel, s -> new Ship());
        ServerLevel level = subLevel.getLevel();
        long time = level.getGameTime();
        if (time == ship.ticked || !level.getServer().isSameThread()) {
            return ship;
        }
        ship.ticked = time;
        ship.pushed = ship.pushing;
        ship.pushing = 0;
        ship.top = ship.pushed > 0 ? SailMath.topSpeed(ship.pushed, subLevel.getMassTracker().getMass(),
                AAServerConfig.get(AAServerConfig.SAIL_GLIDE)) : Double.MAX_VALUE;
        Vector3dc at = subLevel.logicalPose().position();
        if (time - ship.looked >= LOOK_INTERVAL) {
            ship.looked = time;
            lookAhead(level, subLevel, ship, at);
        }
        if (time - ship.checked < INTERVAL) {
            return ship;
        }
        ship.checked = time;
        double channel = -1;
        BlockPos here = BlockPos.containing(at.x(), at.y(), at.z());
        Optional<BlockPos> source = EssenceSites.nearest(level, here, (int) SailMath.CHANNEL_REACH);
        if (source.isPresent()) {
            channel = Math.sqrt(source.get().distToCenterSqr(at.x(), at.y(), at.z()));
        }
        long cell = ((long) Math.floorDiv(here.getX(), EssenceField.CELL) << 32)
                ^ (Math.floorDiv(here.getZ(), EssenceField.CELL) & 0xFFFFFFFFL);
        if (cell != ship.cell) {
            ship.cell = cell;
            EssenceSites.warmAround(level, here.getX(), here.getZ(), EssenceField.CELL);
        }
        ship.strength = SailMath.height(at.y(), level.getMaxBuildHeight()) * SailMath.channel(channel);
        return ship;
    }

    /** How far the ticking world reaches ahead of the ship, and so how much push is left in that direction. */
    private static void lookAhead(ServerLevel level, ServerSubLevel subLevel, Ship ship, Vector3dc at) {
        double vx = subLevel.latestLinearVelocity.x(), vz = subLevel.latestLinearVelocity.z();
        double speed = Math.sqrt(vx * vx + vz * vz);
        if (speed < SLOW) {
            ship.cap = 1;
            return;
        }
        double hx = vx / speed, hz = vz / speed;
        if (!AAServerConfig.get(AAServerConfig.SAIL_SLOW_NEAR_UNLOADED)) {
            ship.cap = 1;
            ship.ready = LOOK;
            return;
        }
        int ready = LOOK;
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        for (int d = STEP; d <= LOOK; d += STEP) {
            probe.set(Mth.floor(at.x() + hx * d), Mth.floor(at.y()), Mth.floor(at.z() + hz * d));
            if (!level.isPositionEntityTicking(probe)) {
                ready = d - STEP;
                break;
            }
        }
        ship.headingX = hx;
        ship.headingZ = hz;
        ship.cap = SailMath.speedCap(speed, ready);
        ship.ready = ready;
    }

    /** The ship's currents in words, for checks and debugging. */
    public static String describe(ServerSubLevel subLevel) {
        Ship ship = get(subLevel);
        return ship == null ? "no currents yet" : String.format("strength %.2f, top speed %.2f, cap %.2f along %.2f, %.2f (%d blocks ready)",
                ship.strength, ship.top, ship.cap, ship.headingX, ship.headingZ, ship.ready);
    }

    /** The ship's currents as last worked out, or null before the first time. */
    static Ship get(ServerSubLevel subLevel) {
        return SHIPS.get(subLevel);
    }

    private SailShips() {
    }
}
