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
package com.linc.alteredaether.entity.golem;

import com.linc.alteredaether.entity.golem.sort.Chains;
import com.linc.alteredaether.entity.golem.sort.Move;
import com.linc.alteredaether.entity.golem.sort.Planner;
import com.linc.alteredaether.entity.golem.sort.SortMode;
import com.linc.alteredaether.entity.golem.sort.SortSnapshot;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * With a golem tablet, chests fill in the order of the network's priority list: a family's chests, chests sharing a
 * strict pin, and (in compact mode) the whole storage, which packs towards the top of the list. Without one, plans are
 * as before. Either way, plans settle and never make or lose items.
 */
class PriorityPlannerTest {
    /** Keys 0-1 stone (group 0), 2-3 logs (group 1), 4-9 one-offs (groups 10-15), 10 a tool (stack 1, group 2). */
    private static final List<SortSnapshot.Key> KEYS = List.of(
            key(64, 0), key(64, 0), key(64, 1), key(64, 1),
            key(64, 10), key(64, 11), key(64, 12), key(64, 13), key(64, 14), key(64, 15),
            key(1, 2));

    private static SortSnapshot.Key key(int stack, int group) {
        return new SortSnapshot.Key(stack, group, group * 1000L);
    }

    private static SortSnapshot.Inv inv(Set<Integer> pins, boolean strict, int... keyCount) {
        int size = 27;
        int[] key = new int[size], count = new int[size], limit = new int[size];
        Arrays.fill(key, -1);
        Arrays.fill(limit, 64);
        for (int i = 0; i + 1 < keyCount.length; i += 2) {
            key[i / 2] = keyCount[i];
            count[i / 2] = keyCount[i + 1];
        }
        return new SortSnapshot.Inv(false, true, limit, key, count, pins, strict);
    }

    private static SortSnapshot.Inv chest(int... keyCount) {
        return inv(Set.of(), false, keyCount);
    }

    private static SortSnapshot.Inv strict(int pin, int... keyCount) {
        return inv(Set.of(pin), true, keyCount);
    }

    /** {@code stacks} full stacks of {@code key}, as key/count pairs. */
    private static int[] stacks(int key, int stacks) {
        int[] out = new int[stacks * 2];
        for (int s = 0; s < stacks; s++) {
            out[s * 2] = key;
            out[s * 2 + 1] = 64;
        }
        return out;
    }

    private static int[] concat(int[]... parts) {
        int length = 0;
        for (int[] part : parts) {
            length += part.length;
        }
        int[] out = new int[length];
        int at = 0;
        for (int[] part : parts) {
            System.arraycopy(part, 0, out, at, part.length);
            at += part.length;
        }
        return out;
    }

    private static SortSnapshot snapshot(int[] priority, SortSnapshot.Inv... invs) {
        return new SortSnapshot(KEYS, List.of(invs)).withPriority(priority);
    }

    /** Applies plans until one is empty; returns the rounds taken. */
    private static int settle(SortSnapshot snapshot, SortMode mode) {
        Map<Integer, Long> before = totals(snapshot);
        for (int round = 1; round <= 8; round++) {
            Planner.Plan plan = Planner.plan(snapshot, mode);
            if (plan.isEmpty()) {
                return round;
            }
            for (Move move : plan.moves()) {
                assertTrue(Planner.apply(snapshot, move), "move doesn't fit: " + move);
                SortSnapshot.Inv dst = snapshot.invs().get(move.dstInv());
                int cap = Math.min(dst.limit()[move.dstSlot()], snapshot.keys().get(move.key()).maxStack());
                assertTrue(dst.count()[move.dstSlot()] <= cap, "overfilled a slot: " + move);
            }
            assertEquals(before, totals(snapshot), "a plan made or lost items");
        }
        return Integer.MAX_VALUE;
    }

    private static Map<Integer, Long> totals(SortSnapshot snapshot) {
        Map<Integer, Long> totals = new HashMap<>();
        for (SortSnapshot.Inv inv : snapshot.invs()) {
            for (int slot = 0; slot < inv.size(); slot++) {
                if (inv.key()[slot] >= 0) {
                    totals.merge(inv.key()[slot], (long) inv.count()[slot], Long::sum);
                }
            }
        }
        return totals;
    }

    private static long count(SortSnapshot.Inv inv, int key) {
        long n = 0;
        for (int slot = 0; slot < inv.size(); slot++) {
            if (inv.key()[slot] == key) {
                n += inv.count()[slot];
            }
        }
        return n;
    }

    @Test
    void aFamilyFillsItsFirstChestInTheListFirst() {
        // stone fills 40 slots: two chests' worth, both kept for it; the second in the list gives what fits to the first
        SortSnapshot ranked = snapshot(new int[]{1, 0}, chest(stacks(0, 20)), chest(stacks(0, 20)));
        assertTrue(settle(ranked, SortMode.TIDY) <= 3, "tidy didn't settle");
        assertEquals(27 * 64, count(ranked.invs().get(1), 0), "the first chest in the list isn't full");
        assertEquals(13 * 64, count(ranked.invs().get(0), 0));

        // without a tablet, the chest holding most (the first, on a tie) fills
        SortSnapshot plain = snapshot(null, chest(stacks(0, 20)), chest(stacks(0, 20)));
        assertTrue(settle(plain, SortMode.TIDY) <= 3, "tidy didn't settle");
        assertEquals(27 * 64, count(plain.invs().get(0), 0));
    }

    @Test
    void chestsSharingAStrictPinFillInPriorityOrder() {
        for (SortMode mode : SortMode.values()) {
            SortSnapshot snapshot = snapshot(new int[]{2, 0, 1},
                    strict(0, stacks(0, 11)), strict(0), strict(0, stacks(0, 1)));
            assertTrue(settle(snapshot, mode) <= 3, mode + " didn't settle");
            assertEquals(12 * 64, count(snapshot.invs().get(1), 0), mode + ": not all in the first chest in the list");
            assertEquals(0, count(snapshot.invs().get(0), 0), mode.name());
            assertEquals(0, count(snapshot.invs().get(2), 0), mode.name());
        }
    }

    @Test
    void sharedPinsOverflowDownTheList() {
        for (SortMode mode : SortMode.values()) {
            SortSnapshot snapshot = snapshot(new int[]{1, 0},
                    strict(0, stacks(0, 20)), strict(0, stacks(0, 20)));
            assertTrue(settle(snapshot, mode) <= 3, mode + " didn't settle");
            assertEquals(27 * 64, count(snapshot.invs().get(1), 0), mode.name());
            assertEquals(13 * 64, count(snapshot.invs().get(0), 0), mode.name());
        }
    }

    @Test
    void priorityBeatsANarrowerPin() {
        for (SortMode mode : SortMode.values()) {
            // a filter letting 200 items through, first in the list, over an exact pin of stone; stone in both and
            // loose in a plain chest all goes to the filter
            SortSnapshot snapshot = snapshot(new int[]{0, 1, 2},
                    strict(0, stacks(0, 2)).withRanks(Map.of(0, 200)), strict(0, stacks(0, 3)), chest(stacks(0, 1)));
            assertTrue(settle(snapshot, mode) <= 3, mode + " didn't settle");
            assertEquals(6 * 64, count(snapshot.invs().get(0), 0), mode + ": the first in the list didn't take it all");
            assertEquals(0, count(snapshot.invs().get(1), 0), mode + ": the narrower pin kept stone");

            // the other way up, the exact pin fills first
            SortSnapshot flipped = snapshot(new int[]{1, 0, 2},
                    strict(0, stacks(0, 2)).withRanks(Map.of(0, 200)), strict(0, stacks(0, 3)), chest(stacks(0, 1)));
            assertTrue(settle(flipped, mode) <= 3, mode + " didn't settle");
            assertEquals(6 * 64, count(flipped.invs().get(1), 0), mode + ": the exact pin didn't take it all");
        }
    }

    @Test
    void compactPacksTowardsTheTopOfTheList() {
        // the first chest in the list is empty: compact fills it from the bottom of the list up
        SortSnapshot snapshot = snapshot(new int[]{2, 0, 1},
                chest(stacks(4, 5)), chest(), chest(stacks(5, 3)));
        assertTrue(settle(snapshot, SortMode.COMPACT) <= 3, "compact didn't settle");
        assertEquals(5 * 64, count(snapshot.invs().get(1), 4));
        assertEquals(3 * 64, count(snapshot.invs().get(1), 5));
        assertTrue(snapshot.invs().get(0).isEmpty() && snapshot.invs().get(2).isEmpty(), "the rest aren't empty");

        // without a tablet, the least-used chest is emptied into the other one in use
        SortSnapshot plain = snapshot(null, chest(stacks(4, 5)), chest(), chest(stacks(5, 3)));
        assertTrue(settle(plain, SortMode.COMPACT) <= 3);
        assertTrue(plain.invs().get(1).isEmpty(), "compact filled an empty chest without a tablet");
    }

    @Test
    void compactFillsEachChestBeforeTheNext() {
        // 40 stacks over three chests: the first two in the list end full and half full, the last empty
        SortSnapshot snapshot = snapshot(new int[]{0, 1, 2},
                chest(stacks(4, 10)), chest(stacks(5, 15)), chest(stacks(6, 15)));
        assertTrue(settle(snapshot, SortMode.COMPACT) <= 3, "compact didn't settle");
        int used0 = 0, used1 = 0;
        for (int k : snapshot.invs().get(0).key()) {
            used0 += k >= 0 ? 1 : 0;
        }
        for (int k : snapshot.invs().get(1).key()) {
            used1 += k >= 0 ? 1 : 0;
        }
        assertEquals(27, used0, "the first chest isn't full");
        assertEquals(13, used1);
        assertTrue(snapshot.invs().get(2).isEmpty(), "the last chest isn't empty");
    }

    @Test
    void anOverflowingFamilyTakesTheFreeChestFirstInTheList() {
        // stone fills 30 slots; its chest holds 27, so it takes a free chest: as near as each other, the first listed
        int[] full = stacks(0, 27);
        int[] mixed = concat(stacks(0, 3), stacks(2, 20));
        SortSnapshot ranked = snapshot(new int[]{0, 1, 3, 2}, chest(full), chest(mixed), chest(), chest());
        assertTrue(settle(ranked, SortMode.TIDY) <= 4, "tidy didn't settle");
        assertEquals(3 * 64, count(ranked.invs().get(3), 0), "the overflow didn't go to the first listed free chest");
        assertTrue(ranked.invs().get(2).isEmpty());

        SortSnapshot plain = snapshot(null, chest(stacks(0, 27)), chest(concat(stacks(0, 3), stacks(2, 20))), chest(),
                chest());
        assertTrue(settle(plain, SortMode.TIDY) <= 4);
        assertEquals(3 * 64, count(plain.invs().get(2), 0));
    }

    @Test
    void randomStorageWithAPriorityListSettles() {
        Random random = new Random(777);
        for (int trial = 0; trial < 40; trial++) {
            for (SortMode mode : SortMode.values()) {
                List<SortSnapshot.Inv> invs = new ArrayList<>();
                int chests = 2 + random.nextInt(8);
                for (int c = 0; c < chests; c++) {
                    int size = 27;
                    int[] key = new int[size], count = new int[size], limit = new int[size];
                    Arrays.fill(limit, 64);
                    Arrays.fill(key, -1);
                    for (int s = 0; s < size; s++) {
                        if (random.nextInt(3) == 0) {
                            key[s] = random.nextInt(KEYS.size());
                            count[s] = 1 + random.nextInt(KEYS.get(key[s]).maxStack());
                        }
                    }
                    Set<Integer> pins = random.nextInt(6) == 0 ? Set.of(random.nextInt(KEYS.size())) : Set.of();
                    invs.add(new SortSnapshot.Inv(random.nextInt(8) == 0, random.nextBoolean(), limit, key, count, pins,
                            !pins.isEmpty() && random.nextBoolean()));
                }
                List<Integer> order = new ArrayList<>();
                for (int i = 0; i < chests; i++) {
                    order.add(i);
                }
                Collections.shuffle(order, random);
                int[] priority = new int[chests];
                for (int place = 0; place < chests; place++) {
                    priority[order.get(place)] = place;
                }
                SortSnapshot snapshot = new SortSnapshot(KEYS, invs).withPriority(priority);
                int rounds = settle(snapshot, mode);
                assertTrue(rounds <= 5, mode + " trial " + trial + " didn't settle");
            }
        }
    }

    @Test
    void aFamilyOverTwoChestsIsChained() {
        SortSnapshot snapshot = snapshot(null, chest(stacks(0, 20)), chest(stacks(0, 20)), chest(stacks(2, 3)),
                strict(4, stacks(4, 1)), strict(4), chest());
        Planner.Plan plan = Planner.plan(snapshot, SortMode.TIDY);
        List<List<Integer>> chains = Chains.of(snapshot, plan.claims(), true);
        assertEquals(List.of(List.of(0, 1), List.of(3, 4)), chains);
        // compact keeps no families: only the shared pin chains
        assertEquals(List.of(List.of(3, 4)), Chains.of(snapshot, plan.claims(), false));
    }

    @Test
    void overlappingPinsMakeOneChain() {
        SortSnapshot snapshot = new SortSnapshot(KEYS, List.of(
                inv(Set.of(4, 5), true), inv(Set.of(4), true), inv(Set.of(5), true), inv(Set.of(6), true)));
        int[] none = new int[4];
        Arrays.fill(none, -1);
        assertEquals(List.of(List.of(0, 1, 2)), Chains.of(snapshot, none, true));
        assertFalse(Chains.of(snapshot, none, true).stream().anyMatch(chain -> chain.contains(3)));
    }
}
