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

import org.jetbrains.annotations.Nullable;

/**
 * The water levels down one arm of a river, from the ground along its path: the level only ever falls from the spring,
 * in flat reaches joined by falls. Plain arithmetic on the samples, so it can be tested without Minecraft.
 *
 * <p>The level follows the lowest ground met so far, a block under it. Where the ground rises again the river is cut
 * through it as a gorge, so long as the gorge stays within {@link #MAX_GORGE}. A reach too short to read as one is
 * lowered to the next, which only cuts deeper. A drop taller than {@link #MAX_FALL} becomes a staircase of falls cut back
 * into the higher reach, a sample apart, with a plunge pool at the foot of each.
 */
public final class RiverProfile {
    /** The tallest single fall. */
    public static final int MAX_FALL = 3;
    /** The furthest the ground may stand over the water before the river would need a gorge too deep to cut. */
    public static final int MAX_GORGE = 20;
    /** The fewest samples a reach may span (the spring's, the last, and staircases excepted). */
    public static final int MIN_REACH = 2;

    /** A stretch of samples held at one level, a pool the river passes through. */
    public record Forced(int from, int to, int level) {
    }

    /**
     * @param level  the water's surface at each sample (the topmost water block)
     * @param fall   how far the water drops arriving at each sample (0 for none; always 0 at the spring)
     * @param plunge whether the bed at a sample is dug a block deeper, under a fall
     * @param gorge  the most the ground stands over the water anywhere
     */
    public record Result(int[] level, int[] fall, boolean[] plunge, int gorge) {
    }

    /** Why the last {@link #solve} failed, or null. */
    @Nullable
    private String failure;

    @Nullable
    public String failure() {
        return failure;
    }

    /**
     * Solves an arm. {@code ground} is the top solid block at each sample, spring first.
     *
     * @param forced pools the path crosses, in order; each holds its samples at its own level
     * @param floor  the lowest the water may sit anywhere (a lake the arm ends in), or {@link Integer#MIN_VALUE}
     * @return null if the arm can't hold a river; {@link #failure()} says why
     */
    @Nullable
    public Result solve(int[] ground, Forced[] forced, int floor) {
        failure = null;
        int n = ground.length;
        if (n < 2) {
            return fail("short");
        }
        int[] level = new int[n];
        int f = 0;
        for (int i = 0; i < n; i++) {
            int natural = i == 0 ? ground[0] - 1 : Math.min(level[i - 1], ground[i] - 1);
            if (f < forced.length && i >= forced[f].from) {
                Forced pool = forced[f];
                if (pool.level > (i == 0 ? ground[0] - 1 : level[i - 1])) {
                    return fail("pool_above");
                }
                natural = pool.level;
                if (i >= pool.to) {
                    f++;
                }
            }
            level[i] = natural;
        }
        // A lake the arm ends in sets the lowest the water may go, so the lake doesn't drain into the river.
        if (floor != Integer.MIN_VALUE) {
            for (int i = 0; i < n; i++) {
                if (level[i] < floor) {
                    if (ground[i] - 1 < floor) {
                        return fail("below_lake");
                    }
                    level[i] = floor;
                }
            }
        }
        mergeShortReaches(level, forced);
        int[] fall = new int[n];
        boolean[] plunge = new boolean[n];
        if (!staircases(level, fall, plunge, forced)) {
            return fail("staircase");
        }
        int gorge = 0;
        for (int i = 0; i < n; i++) {
            gorge = Math.max(gorge, ground[i] - level[i]);
        }
        if (gorge > MAX_GORGE) {
            return fail("gorge");
        }
        return new Result(level, fall, plunge, gorge);
    }

    /**
     * Lowers every reach shorter than {@link #MIN_REACH} samples to the level of the reach after it, which only cuts
     * deeper. The last reach is left alone (it runs out to the end), and so are forced pools.
     */
    private static void mergeShortReaches(int[] level, Forced[] forced) {
        int n = level.length;
        boolean changed = true;
        while (changed) {
            changed = false;
            int start = 0;
            while (start < n) {
                int end = start;
                while (end + 1 < n && level[end + 1] == level[start]) {
                    end++;
                }
                if (end + 1 < n && end - start + 1 < MIN_REACH && start > 0 && !inForced(forced, start, end)) {
                    int lower = level[end + 1];
                    for (int i = start; i <= end; i++) {
                        level[i] = lower;
                    }
                    changed = true;
                }
                start = end + 1;
            }
        }
    }

    private static boolean inForced(Forced[] forced, int from, int to) {
        for (Forced pool : forced) {
            if (from <= pool.to && to >= pool.from) {
                return true;
            }
        }
        return false;
    }

    /**
     * Turns every drop into falls of at most {@link #MAX_FALL}: a taller drop is split, the upper steps cut back into
     * the reach above, one sample apart. Each fall's foot gets a plunge pool.
     *
     * <p>Where the reach above is too short to hold its staircase, that whole reach is lowered to the foot (the drop
     * moves upstream to join the one before it) and the arm is worked again.
     *
     * @return false if a staircase would reach a pool
     */
    private static boolean staircases(int[] level, int[] fall, boolean[] plunge, Forced[] forced) {
        int n = level.length;
        restart:
        while (true) {
            java.util.Arrays.fill(fall, 0);
            java.util.Arrays.fill(plunge, false);
            for (int i = 1; i < n; i++) {
                int drop = level[i - 1] - level[i];
                if (drop <= 0) {
                    continue;
                }
                int steps = (drop + MAX_FALL - 1) / MAX_FALL;
                int top = level[i - 1];
                int reachStart = i - 1;
                while (reachStart > 0 && level[reachStart - 1] == top) {
                    reachStart--;
                }
                // The staircase occupies samples first .. i; the sample before it must still be in the reach above.
                int first = i - steps + 1;
                if (first < 1 || first - 1 < reachStart || inForced(forced, first, i - 1)) {
                    // The spring's own reach may be lowered too (the spring is only a pool); the caller then starts
                    // the other arm from the same level.
                    if (inForced(forced, reachStart, i - 1)) {
                        return false;
                    }
                    for (int s = reachStart; s < i; s++) {
                        level[s] = level[i];
                    }
                    continue restart;
                }
                for (int k = 0; k < steps; k++) {
                    int at = first + k;
                    int below = top - (k + 1) * drop / steps;
                    level[at] = below;
                    fall[at] = (k == 0 ? top : level[at - 1]) - below;
                    plunge[at] = true;
                }
            }
            return true;
        }
    }

    private Result fail(String reason) {
        failure = reason;
        return null;
    }
}
