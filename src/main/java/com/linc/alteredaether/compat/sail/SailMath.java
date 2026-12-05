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

/**
 * The Aether sail's numbers, free of Minecraft so they can be unit tested: how much the essence currents push at a
 * height and near a channel, how a ship's top speed follows from its sails and mass, and how the push fades as a ship
 * nears the edge of the loaded world.
 */
public final class SailMath {
    /** Below this the currents give their base push. */
    public static final double LOW = 96;
    /** The Highlands' floor (RegionBinding.MAIN_TOP), where the currents give 1.5 times the base. */
    public static final double HIGHLANDS = 140;
    public static final double AT_HIGHLANDS = 1.5;
    /** What the currents give at the top of the world. */
    public static final double AT_TOP = 2.5;
    /** Within this many blocks of an essence channel or wellspring the push is doubled... */
    public static final double CHANNEL_FULL = 16;
    /** ...fading smoothly back to the base out to this many. */
    public static final double CHANNEL_REACH = 48;
    public static final double CHANNEL_BOOST = 2;
    /** A ship may go no faster than would carry it to the edge of the loaded world in this many seconds. */
    public static final double LEAD_SECONDS = 4;
    /** Above this share of that speed the push starts to fade, reaching nothing at the speed itself. */
    public static final double FADE_FROM = 0.75;

    /**
     * The height multiplier at {@code y}: the base up to y96, rising evenly to 1.5 at the Highlands' floor (y140),
     * then evenly to 2.5 at {@code top}, the world's build height.
     */
    public static double height(double y, double top) {
        if (y <= LOW) {
            return 1;
        }
        if (y <= HIGHLANDS) {
            return 1 + (AT_HIGHLANDS - 1) * (y - LOW) / (HIGHLANDS - LOW);
        }
        if (top <= HIGHLANDS) {
            return AT_HIGHLANDS;
        }
        return AT_HIGHLANDS + (AT_TOP - AT_HIGHLANDS) * Math.min(1, (y - HIGHLANDS) / (top - HIGHLANDS));
    }

    /**
     * The channel multiplier at {@code distance} blocks from the nearest essence channel or wellspring (any negative
     * value for none known): double within 16 blocks, easing back to the base at 48.
     */
    public static double channel(double distance) {
        if (distance < 0 || distance >= CHANNEL_REACH) {
            return 1;
        }
        if (distance <= CHANNEL_FULL) {
            return CHANNEL_BOOST;
        }
        double t = (CHANNEL_REACH - distance) / (CHANNEL_REACH - CHANNEL_FULL);
        return 1 + (CHANNEL_BOOST - 1) * t * t * (3 - 2 * t);
    }

    /**
     * The share of the push left for a ship going {@code speed} blocks a second (along its travel) with {@code ready}
     * blocks of loaded world ahead of it: all of it while the ship could reach the edge no sooner than
     * {@link #LEAD_SECONDS}, fading to none at that speed, and past it pushing back, harder the faster, up to a full
     * push back at a quarter over.
     */
    public static double speedCap(double speed, double ready) {
        double limit = ready / LEAD_SECONDS;
        if (speed <= limit * FADE_FROM) {
            return 1;
        }
        if (limit <= 0) {
            return -1;
        }
        return Math.max(-1, (limit - speed) / (limit * (1 - FADE_FROM)));
    }

    /**
     * The fastest the ship's sails can drive it: {@code glide} seconds of the acceleration all its sails give it
     * together ({@code push}, the sum of their pushes, over its {@code mass}). More sails, or stronger currents, drive a
     * ship faster; a heavier ship goes slower.
     */
    public static double topSpeed(double push, double mass, double glide) {
        return mass <= 0 ? Double.MAX_VALUE : glide * push / mass;
    }

    /**
     * The share of its push a sail gives while the ship moves {@code along} blocks a second its way: all of it from
     * rest, less the nearer the ship is to {@code top}, as a propeller pushes less the faster it goes; past it the sail
     * holds the ship back, up to a full push back. Against the ship's travel it pushes fully.
     */
    public static double falloff(double along, double top) {
        if (along <= 0 || top >= Double.MAX_VALUE) {
            return 1;
        }
        if (top <= 0) {
            return -1;
        }
        return Math.max(-1, 1 - along / top);
    }

    private SailMath() {
    }
}
