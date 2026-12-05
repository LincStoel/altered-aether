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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Aether sail's currents: the height and channel boosts and the look-ahead speed cap. */
class SailMathTest {
    private static final double TOP = 384;

    @Test
    void heightRisesToHalfAgainAtTheHighlandsThenTwoAndAHalfAtTheTop() {
        assertEquals(1, SailMath.height(0, TOP), 1e-9);
        assertEquals(1, SailMath.height(96, TOP), 1e-9);
        assertEquals(1.25, SailMath.height(118, TOP), 1e-9);
        assertEquals(1.5, SailMath.height(140, TOP), 1e-9);
        assertEquals(2.0, SailMath.height(262, TOP), 1e-9);
        assertEquals(2.5, SailMath.height(TOP, TOP), 1e-9);
        assertEquals(2.5, SailMath.height(TOP + 50, TOP), 1e-9);
    }

    @Test
    void heightNeverFallsAsYouClimb() {
        double last = 0;
        for (int y = -64; y <= TOP; y++) {
            double h = SailMath.height(y, TOP);
            assertTrue(h >= last, "height boost fell at y" + y);
            last = h;
        }
    }

    @Test
    void heightCopesWithALowWorld() {
        assertEquals(1.5, SailMath.height(200, 120), 1e-9);
    }

    @Test
    void channelDoublesCloseInAndEasesOutTo48() {
        assertEquals(1, SailMath.channel(-1), 1e-9);
        assertEquals(2, SailMath.channel(0), 1e-9);
        assertEquals(2, SailMath.channel(16), 1e-9);
        assertEquals(1.5, SailMath.channel(32), 1e-9);
        assertEquals(1, SailMath.channel(48), 1e-9);
        assertEquals(1, SailMath.channel(100), 1e-9);
        double last = 3;
        for (double d = 0; d <= 60; d += 0.5) {
            double c = SailMath.channel(d);
            assertTrue(c <= last, "channel boost rose at " + d);
            last = c;
        }
    }

    @Test
    void boostsStackToFiveTimes() {
        assertEquals(5, SailMath.height(TOP, TOP) * SailMath.channel(0), 1e-9);
    }

    @Test
    void speedCapFadesNearTheEdgeOfTheLoadedWorldAndHoldsBackPastIt() {
        // 160 blocks ready: reachable in 4 s at 40 blocks a second
        assertEquals(1, SailMath.speedCap(0, 160), 1e-9);
        assertEquals(1, SailMath.speedCap(30, 160), 1e-9);
        assertEquals(0.5, SailMath.speedCap(35, 160), 1e-9);
        assertEquals(0, SailMath.speedCap(40, 160), 1e-9);
        assertEquals(-0.5, SailMath.speedCap(45, 160), 1e-9);
        assertEquals(-1, SailMath.speedCap(80, 160), 1e-9);
        // nothing loaded ahead at all
        assertEquals(-1, SailMath.speedCap(2, 0), 1e-9);
    }

    @Test
    void topSpeedFollowsThePushOverTheMass() {
        assertEquals(0.9 * 64 / 18.4, SailMath.topSpeed(64, 18.4, 0.9), 1e-9);
        assertEquals(2 * SailMath.topSpeed(64, 18.4, 0.9), SailMath.topSpeed(128, 18.4, 0.9), 1e-9);
        assertEquals(Double.MAX_VALUE, SailMath.topSpeed(64, 0, 0.9));
    }

    @Test
    void falloffFadesTowardTheTopSpeedAndHoldsBackPastIt() {
        assertEquals(1, SailMath.falloff(0, 4), 1e-9);
        assertEquals(1, SailMath.falloff(-3, 4), 1e-9);
        assertEquals(0.5, SailMath.falloff(2, 4), 1e-9);
        assertEquals(0, SailMath.falloff(4, 4), 1e-9);
        assertEquals(-0.5, SailMath.falloff(6, 4), 1e-9);
        assertEquals(-1, SailMath.falloff(100, 4), 1e-9);
        assertEquals(1, SailMath.falloff(5, Double.MAX_VALUE), 1e-9);
    }
}
