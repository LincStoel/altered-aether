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

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** One arm's water levels: never rising, under the ground, in falls no taller than three, cut no deeper than a gorge. */
class RiverProfileTest {
    private static final RiverProfile.Forced[] NONE = new RiverProfile.Forced[0];

    private static RiverProfile.Result solve(int[] ground) {
        RiverProfile profile = new RiverProfile();
        RiverProfile.Result result = profile.solve(ground, NONE, Integer.MIN_VALUE);
        assertNotNull(result, () -> "failed: " + profile.failure());
        return result;
    }

    private static void assertSound(int[] ground, RiverProfile.Result result) {
        int[] level = result.level();
        for (int i = 0; i < ground.length; i++) {
            assertTrue(level[i] <= ground[i] - 1, "water over the ground at " + i);
            if (i > 0) {
                assertTrue(level[i] <= level[i - 1], "the level rises at " + i);
                assertEquals(level[i - 1] - level[i], result.fall()[i], "fall at " + i);
                assertTrue(result.fall()[i] <= RiverProfile.MAX_FALL, "fall too tall at " + i);
            }
        }
    }

    @Test
    void flatGroundIsOneReach() {
        int[] ground = {100, 100, 100, 100, 100, 100};
        RiverProfile.Result result = solve(ground);
        assertArrayEquals(new int[]{99, 99, 99, 99, 99, 99}, result.level());
        assertEquals(1, result.gorge());
    }

    @Test
    void aRiseIsCutThroughAsAGorge() {
        int[] ground = {100, 100, 98, 98, 105, 105, 98, 98};
        RiverProfile.Result result = solve(ground);
        assertSound(ground, result);
        assertEquals(97, result.level()[4]);
        assertEquals(8, result.gorge());
    }

    @Test
    void aGorgeTooDeepFails() {
        RiverProfile profile = new RiverProfile();
        assertNull(profile.solve(new int[]{100, 100, 100, 120, 120, 100}, NONE, Integer.MIN_VALUE));
        assertEquals("gorge", profile.failure());
    }

    @Test
    void aTerraceRiserBecomesAStaircase() {
        // An 8-block riser between two long treads.
        int[] ground = {108, 108, 108, 108, 108, 108, 100, 100, 100, 100};
        RiverProfile.Result result = solve(ground);
        assertSound(ground, result);
        int falls = 0;
        for (int fall : result.fall()) {
            falls += fall > 0 ? 1 : 0;
        }
        assertEquals(3, falls);
        assertEquals(99, result.level()[6]);
        assertTrue(result.plunge()[6]);
    }

    @Test
    void shortReachesAreLoweredIntoTheNext() {
        // A slope dropping a block every sample would otherwise be a reach per sample.
        int[] ground = {110, 110, 109, 108, 107, 106, 106, 106, 106};
        RiverProfile.Result result = solve(ground);
        assertSound(ground, result);
        int[] level = result.level();
        int start = 1;
        for (int i = 2; i <= level.length; i++) {
            if (i == level.length || level[i] != level[i - 1]) {
                if (i < level.length && !result.plunge()[start]) {
                    assertTrue(i - start >= RiverProfile.MIN_REACH, "short reach at " + start);
                }
                start = i;
            }
        }
    }

    @Test
    void aPoolHoldsItsLevel() {
        int[] ground = {110, 110, 110, 110, 110, 110, 110, 110};
        RiverProfile profile = new RiverProfile();
        RiverProfile.Result result = profile.solve(ground,
                new RiverProfile.Forced[]{new RiverProfile.Forced(3, 4, 107)}, Integer.MIN_VALUE);
        assertNotNull(result, () -> "failed: " + profile.failure());
        assertSound(ground, result);
        assertEquals(107, result.level()[3]);
        assertEquals(107, result.level()[4]);
        assertEquals(107, result.level()[7]);
    }

    @Test
    void aPoolOverTheRiverFails() {
        RiverProfile profile = new RiverProfile();
        assertNull(profile.solve(new int[]{100, 100, 100, 100, 100},
                new RiverProfile.Forced[]{new RiverProfile.Forced(2, 3, 104)}, Integer.MIN_VALUE));
        assertEquals("pool_above", profile.failure());
    }

    @Test
    void aLakeFloorHoldsTheEndUp() {
        int[] ground = {110, 110, 110, 106, 106, 104};
        RiverProfile profile = new RiverProfile();
        RiverProfile.Result result = profile.solve(ground, NONE, 103);
        assertNotNull(result, () -> "failed: " + profile.failure());
        for (int level : result.level()) {
            assertTrue(level >= 103);
        }
        assertNull(profile.solve(new int[]{110, 110, 102}, NONE, 103));
        assertEquals("below_lake", profile.failure());
    }

    @Test
    void randomGroundIsAlwaysSoundOrRefused() {
        Random random = new Random(1);
        int solved = 0;
        for (int trial = 0; trial < 2000; trial++) {
            int n = 10 + random.nextInt(70);
            int[] ground = new int[n];
            ground[0] = 100 + random.nextInt(20);
            for (int i = 1; i < n; i++) {
                int step = random.nextInt(10) == 0 ? -8 : random.nextInt(5) - 2;
                ground[i] = ground[i - 1] + step;
            }
            RiverProfile.Result result = new RiverProfile().solve(ground, NONE, Integer.MIN_VALUE);
            if (result != null) {
                solved++;
                assertSound(ground, result);
                assertTrue(result.gorge() <= RiverProfile.MAX_GORGE);
            }
        }
        assertTrue(solved > 200, "only " + solved + " solved");
    }
}
