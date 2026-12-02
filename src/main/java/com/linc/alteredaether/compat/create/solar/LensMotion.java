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
package com.linc.alteredaether.compat.create.solar;

import net.minecraft.util.Mth;

/**
 * A lens's slow swing to a new aim, client side only. When its goal ({@link LensAim#of}) moves, the frame first turns
 * about the upright to the new heading, then the lens tilts on its pivots to the new pitch, each eased in and out at a
 * slow, steady pace. Going back to rest it goes the other way round: the lens lies flat first, then the frame turns
 * home. The aim it first sees (a lens loading in with a receiver already) is shown at once, with no swing.
 */
final class LensMotion {
    /** How fast the frame turns, in radians a tick (30° a second). */
    private static final float YAW_SPEED = (float) Math.toRadians(30) / 20;
    /** How fast the lens tilts, in radians a tick (20° a second). */
    private static final float PITCH_SPEED = (float) Math.toRadians(20) / 20;

    private LensAim from;
    private LensAim to;
    private float start;
    private boolean pitchFirst;
    private float yawTicks;
    private float pitchTicks;

    /** The aim to draw at {@code time} (render ticks) for the goal {@code goal}. */
    synchronized LensAim at(LensAim goal, float time) {
        if (to == null) {
            from = to = goal;
            return goal;
        }
        if (goal.differs(to)) {
            from = at(time);
            to = goal;
            start = time;
            pitchFirst = goal.pitch() < 1.0E-4F;
            yawTicks = Math.abs(yawDelta(from.yaw(), to.yaw())) / YAW_SPEED;
            pitchTicks = Math.abs(to.pitch() - from.pitch()) / PITCH_SPEED;
        }
        return at(time);
    }

    /** Whether it is still swinging at {@code time}. */
    synchronized boolean moving(float time) {
        return to != null && time - start < yawTicks + pitchTicks;
    }

    private LensAim at(float time) {
        float t = Math.max(0, time - start);
        if (t >= yawTicks + pitchTicks) {
            return to;
        }
        float yawT;
        float pitchT;
        if (pitchFirst) {
            pitchT = ease(t, 0, pitchTicks);
            yawT = ease(t, pitchTicks, yawTicks);
        } else {
            yawT = ease(t, 0, yawTicks);
            pitchT = ease(t, yawTicks, pitchTicks);
        }
        float yaw = from.yaw() + yawDelta(from.yaw(), to.yaw()) * yawT;
        float pitch = Mth.lerp(pitchT, from.pitch(), to.pitch());
        return new LensAim(yaw, pitch);
    }

    /** Smoothstep progress through a stage that starts {@code offset} ticks in and lasts {@code length}. */
    private static float ease(float t, float offset, float length) {
        if (length <= 0) {
            return t >= offset ? 1 : 0;
        }
        float x = Mth.clamp((t - offset) / length, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** The shortest turn from {@code a} to {@code b}, in radians. */
    private static float yawDelta(float a, float b) {
        return Mth.wrapDegrees((b - a) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
    }
}
