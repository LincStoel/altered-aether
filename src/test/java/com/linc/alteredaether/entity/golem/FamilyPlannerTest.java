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

import com.linc.alteredaether.entity.golem.sort.Grouping;
import com.linc.alteredaether.entity.golem.sort.Move;
import com.linc.alteredaether.entity.golem.sort.Planner;
import com.linc.alteredaether.entity.golem.sort.SortMode;
import com.linc.alteredaether.entity.golem.sort.SortSnapshot;
import com.linc.alteredaether.entity.golem.sort.SortSnapshot.Kind;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tidy mode over a real family tree: families get chests as fine-grained as the storage allows, small ones stay with
 * the miscellaneous items, crates take those first, drawers keep what they hold and take the items filling the most
 * stacks, sinks are fed only what they name, and items with nowhere at all to go are reported stuck.
 */
class FamilyPlannerTest {
    /**
     * root ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Âº overworld ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Âº blocks ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Âº wood ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Âº {spruce, oak}; ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Âº stone ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Âº andesite; overworld ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Âº resources ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Âº iron;
     * root ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Âº aether ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Âº blocks ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Âº other ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¢ÃƒÆ’Ã‚Â¢ÃƒÂ¢Ã¢â€šÂ¬Ã…Â¡Ãƒâ€šÃ‚Â¬ÃƒÆ’Ã¢â‚¬Å¡Ãƒâ€šÃ‚Âº gravitite.
     */
    private static final List<SortSnapshot.Node> NODES = List.of(
            new SortSnapshot.Node(-1, "misc"),          // 0
            new SortSnapshot.Node(0, "overworld"),      // 1
            new SortSnapshot.Node(1, "blocks"),         // 2
            new SortSnapshot.Node(2, "wood"),           // 3
            new SortSnapshot.Node(3, "spruce"),         // 4
            new SortSnapshot.Node(3, "oak"),            // 5
            new SortSnapshot.Node(2, "stone"),          // 6
            new SortSnapshot.Node(6, "andesite"),       // 7
            new SortSnapshot.Node(1, "resources"),      // 8
            new SortSnapshot.Node(8, "iron"),           // 9
            new SortSnapshot.Node(0, "aether"),         // 10
            new SortSnapshot.Node(10, "blocks"),        // 11
            new SortSnapshot.Node(11, "other"),         // 12
            new SortSnapshot.Node(12, "gravitite"),     // 13
            new SortSnapshot.Node(0, "equipment"),      // 14
            new SortSnapshot.Node(14, "tools"),         // 15
            new SortSnapshot.Node(15, "iron"),          // 16
            new SortSnapshot.Node(14, "armor"),         // 17
            new SortSnapshot.Node(17, "iron"),          // 18
            new SortSnapshot.Node(0, "filled_buckets")); // 19

    private static final int PLANKS = 0, STAIRS = 1, STRIPPED = 2, HOLLOW = 3, GRAVITITE = 4, OAK = 5, ANDESITE = 6,
            IRON = 7, COAL = 8, PICKAXE = 9, HELMET = 10, SADDLE = 11, WATER = 12, LAVA = 13;
    private static final List<SortSnapshot.Key> KEYS = List.of(
            key(4, 0), key(4, 1), key(4, 2), key(4, 3), key(13, 4), key(5, 5), key(7, 6), key(9, 7), key(9, 8),
            new SortSnapshot.Key(1, 16, (16L << 20) | 9), new SortSnapshot.Key(1, 18, (18L << 20) | 10),
            new SortSnapshot.Key(1, 0, 11), new SortSnapshot.Key(1, 19, (19L << 20) | 12),
            new SortSnapshot.Key(1, 19, (19L << 20) | 13));

    /** As the config has it by default: a family needs a quarter of a chest to get one. */
    private static final Planner.Settings SETTINGS = new Planner.Settings(3, 0.25, 2);

    private static SortSnapshot.Key key(int node, int id) {
        return new SortSnapshot.Key(64, node, ((long) node << 20) | id);
    }

    private static SortSnapshot.Inv sized(int size, int... keyCount) {
        int[] key = new int[size], count = new int[size], limit = new int[size];
        Arrays.fill(key, -1);
        Arrays.fill(limit, 64);
        for (int i = 0; i + 1 < keyCount.length; i += 2) {
            key[i / 2] = keyCount[i];
            count[i / 2] = keyCount[i + 1];
        }
        return new SortSnapshot.Inv(false, true, limit, key, count, Set.of());
    }

    private static SortSnapshot.Inv chest(int... keyCount) {
        return sized(27, keyCount);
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

    /** The first or second half of key/count pairs. */
    private static int[] half(int[] pairs, int which) {
        int mid = pairs.length / 4 * 2;
        return which == 0 ? Arrays.copyOfRange(pairs, 0, mid) : Arrays.copyOfRange(pairs, mid, pairs.length);
    }

    private static int[] fill(int size, int value) {
        int[] out = new int[size];
        Arrays.fill(out, value);
        return out;
    }

    private static SortSnapshot.Inv crate(int capacity, int... keyCount) {
        SortSnapshot.Inv inv = sized(40, keyCount);
        return new SortSnapshot.Inv(Kind.MISC, false, inv.limit(), inv.key(), inv.count(), fill(40, SortSnapshot.ANY),
                capacity, Set.of(), false, false, -1);
    }

    private static SortSnapshot.Inv drawer(Kind kind, int slots, int limit, int... keyCount) {
        SortSnapshot.Inv inv = sized(slots, keyCount);
        Arrays.fill(inv.limit(), limit);
        return new SortSnapshot.Inv(kind, false, inv.limit(), inv.key(), inv.count(), fill(slots, SortSnapshot.ANY),
                Integer.MAX_VALUE, Set.of(), false, false, -1);
    }

    private static SortSnapshot snapshot(SortSnapshot.Inv... invs) {
        return new SortSnapshot(KEYS, List.of(invs), NODES);
    }

    /** Applies plans until one is empty; returns the rounds taken. */
    private static int settle(SortSnapshot snapshot, SortMode mode) {
        Map<Integer, Long> before = totals(snapshot);
        for (int round = 1; round <= 8; round++) {
            Planner.Plan plan = Planner.plan(snapshot, mode, Planner.Focus.ALL, SETTINGS);
            if (plan.isEmpty()) {
                return round;
            }
            for (Move move : plan.moves()) {
                assertTrue(Planner.apply(snapshot, move), "move doesn't fit: " + move);
                SortSnapshot.Inv src = snapshot.invs().get(move.srcInv());
                SortSnapshot.Inv dst = snapshot.invs().get(move.dstInv());
                assertTrue(dst.count()[move.dstSlot()] <= dst.limit()[move.dstSlot()], "overfilled a slot: " + move);
                assertFalse(dst.source(), "moved into a source: " + move);
                assertTrue(src.kind() != Kind.SINK && src.kind() != Kind.POOLED, "moved out of " + src.kind() + ": " + move);
                assertTrue(dst.total() <= dst.capacity(), "over capacity: " + move);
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

    private static Set<Integer> keysIn(SortSnapshot.Inv inv) {
        Set<Integer> keys = new HashSet<>();
        for (int k : inv.key()) {
            if (k >= 0) {
                keys.add(k);
            }
        }
        return keys;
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

    private static String dump(SortSnapshot snapshot) {
        StringBuilder out = new StringBuilder();
        for (SortSnapshot.Inv inv : snapshot.invs()) {
            Map<Integer, Long> counts = new java.util.TreeMap<>();
            for (int slot = 0; slot < inv.size(); slot++) {
                if (inv.key()[slot] >= 0) {
                    counts.merge(inv.key()[slot], (long) inv.count()[slot], Long::sum);
                }
            }
            out.append("\n  ").append(inv.kind()).append(' ').append(counts);
        }
        return out.toString();
    }

    private static int chestWith(SortSnapshot snapshot, Set<Integer> keys) {
        for (int i = 0; i < snapshot.invs().size(); i++) {
            if (keysIn(snapshot.invs().get(i)).equals(keys)) {
                return i;
            }
        }
        return -1;
    }

    @Test
    void theSpruceComesTogetherAndTheOddsAndEndsShareAChest() {
        // as the bug report had it: spruce strewn across three chests with enchanted gravitite and odds and ends
        SortSnapshot snapshot = snapshot(
                chest(STAIRS, 64, STAIRS, 64, PLANKS, 64, HOLLOW, 32, GRAVITITE, 16),
                chest(STRIPPED, 64, STRIPPED, 64, STRIPPED, 64),
                chest(PLANKS, 40, OAK, 3, ANDESITE, 5, IRON, 7));
        assertTrue(settle(snapshot, SortMode.TIDY) <= 4, "didn't settle");
        int spruce = chestWith(snapshot, Set.of(PLANKS, STAIRS, STRIPPED, HOLLOW));
        assertTrue(spruce >= 0, "the spruce isn't together: " + dump(snapshot));
        assertEquals(104, count(snapshot.invs().get(spruce), PLANKS), "planks left behind");
        assertTrue(chestWith(snapshot, Set.of(GRAVITITE, OAK, ANDESITE, IRON)) >= 0,
                "the odds and ends don't share a chest: " + dump(snapshot));
    }

    @Test
    void moreChestsSortFiner() {
        int[] everything = concat(stacks(PLANKS, 10), stacks(OAK, 10), stacks(ANDESITE, 10), stacks(IRON, 10),
                stacks(GRAVITITE, 10));
        // three chests: room only to keep the aether apart from the overworld
        List<SortSnapshot.Inv> few = new ArrayList<>();
        few.add(sized(27, half(everything, 0)));
        few.add(sized(27, half(everything, 1)));
        few.add(sized(27));
        SortSnapshot coarse = new SortSnapshot(KEYS, few, NODES);
        settle(coarse, SortMode.TIDY);
        assertTrue(chestWith(coarse, Set.of(GRAVITITE)) >= 0, "the aether isn't apart: " + dump(coarse));

        // eight: a chest for each material
        List<SortSnapshot.Inv> many = new ArrayList<>();
        many.add(sized(27, half(everything, 0)));
        many.add(sized(27, half(everything, 1)));
        for (int i = 0; i < 6; i++) {
            many.add(sized(27));
        }
        SortSnapshot fine = new SortSnapshot(KEYS, many, NODES);
        assertTrue(settle(fine, SortMode.TIDY) <= 4, "didn't settle");
        for (int key : List.of(PLANKS, OAK, ANDESITE, IRON, GRAVITITE)) {
            assertTrue(chestWith(fine, Set.of(key)) >= 0, "key " + key + " isn't on its own: " + dump(fine));
        }
    }

    @Test
    void aFamilyTooSmallForAChestStaysWithTheOddsAndEnds() {
        SortSnapshot snapshot = snapshot(
                chest(concat(stacks(PLANKS, 10), new int[]{OAK, 12, IRON, 5})),
                chest(), chest(), chest(), chest());
        settle(snapshot, SortMode.TIDY);
        int used = 0;
        for (SortSnapshot.Inv inv : snapshot.invs()) {
            used += inv.isEmpty() ? 0 : 1;
        }
        assertEquals(2, used, "a one-slot family took a chest of its own: " + dump(snapshot));
        assertTrue(chestWith(snapshot, Set.of(OAK, IRON)) >= 0, dump(snapshot));
    }

    @Test
    void cratesTakeTheOddsAndEndsFirstUpToTheirCapacity() {
        // five saddles, a crate with room for three: the rest go in with the stackable odds and ends
        SortSnapshot snapshot = snapshot(
                chest(concat(stacks(PLANKS, 10), new int[]{OAK, 5, IRON, 7}, ones(SADDLE, 5))),
                crate(3),
                chest());
        settle(snapshot, SortMode.TIDY);
        SortSnapshot.Inv crate = snapshot.invs().get(1);
        assertTrue(crate.total() <= 3, "over the crate's capacity");
        assertEquals(3, count(crate, SADDLE), "the saddles didn't fill the crate: " + dump(snapshot));
        assertEquals(Set.of(SADDLE), keysIn(crate), "stackable odds and ends in the crate: " + dump(snapshot));
    }

    /** {@code n} of an unstackable {@code key}, one to a slot, as key/count pairs. */
    private static int[] ones(int key, int n) {
        int[] out = new int[n * 2];
        for (int i = 0; i < n; i++) {
            out[i * 2] = key;
            out[i * 2 + 1] = 1;
        }
        return out;
    }

    /** Eight tools and helmets (enough for a chest of their own), spruce, and seven iron as the odds and ends. */
    private static final int[] MIXED = concat(stacks(PLANKS, 10), ones(PICKAXE, 5), ones(HELMET, 3),
            new int[]{IRON, 7});

    @Test
    void aLoneCrateIsTheEquipmentsAndTheOddsAndEndsTakeAChest() {
        SortSnapshot snapshot = snapshot(chest(MIXED), crate(640), chest(), chest(), chest());
        assertTrue(settle(snapshot, SortMode.TIDY) <= 4, "didn't settle");
        assertEquals(Set.of(PICKAXE, HELMET), keysIn(snapshot.invs().get(1)), "the crate: " + dump(snapshot));
        assertTrue(chestWith(snapshot, Set.of(IRON)) >= 0, "the odds and ends have no chest: " + dump(snapshot));
    }

    @Test
    void twoCratesAreOneForEachNeverBoth() {
        // whether sorted from a chest or from a crate holding both
        SortSnapshot fromChest = snapshot(chest(MIXED), crate(640), crate(640), chest());
        SortSnapshot fromCrate = snapshot(crate(640, concat(ones(PICKAXE, 5), ones(HELMET, 3), new int[]{IRON, 7})),
                crate(640), chest(stacks(PLANKS, 10)), chest());
        for (SortSnapshot snapshot : List.of(fromChest, fromCrate)) {
            assertTrue(settle(snapshot, SortMode.TIDY) <= 4, "didn't settle");
            Set<Set<Integer>> crates = new HashSet<>();
            for (SortSnapshot.Inv inv : snapshot.invs()) {
                if (inv.kind() == Kind.MISC) {
                    crates.add(keysIn(inv));
                }
            }
            // the iron stacks: it takes the spare chest, not the odds and ends' crate
            assertEquals(Set.of(Set.of(PICKAXE, HELMET), Set.of()), crates, dump(snapshot));
            assertTrue(chestWith(snapshot, Set.of(IRON)) >= 0, dump(snapshot));
        }
    }

    @Test
    void equipmentTooBigForTheCratesLeavesThemToTheOddsAndEnds() {
        // a crate holding two items: none of the equipment's groups fits
        SortSnapshot tiny = snapshot(chest(MIXED), crate(2), chest(), chest());
        assertTrue(settle(tiny, SortMode.TIDY) <= 4, "didn't settle");
        assertTrue(keysIn(tiny.invs().get(1)).isEmpty(), "the crate: " + dump(tiny));
        assertTrue(chestWith(tiny, Set.of(PICKAXE, HELMET)) >= 0, "the equipment has no chest: " + dump(tiny));
    }

    @Test
    void anEquipmentChestEmptiesIntoTheCrate() {
        SortSnapshot snapshot = snapshot(
                chest(concat(ones(PICKAXE, 5), ones(HELMET, 3))).with(false, 14),
                crate(640),
                chest(stacks(PLANKS, 10)));
        assertTrue(settle(snapshot, SortMode.TIDY) <= 4, "didn't settle");
        assertTrue(snapshot.invs().get(0).isEmpty(), "the equipment stayed in its chest: " + dump(snapshot));
        assertEquals(5, count(snapshot.invs().get(1), PICKAXE), dump(snapshot));
        assertEquals(3, count(snapshot.invs().get(1), HELMET), dump(snapshot));
    }

    @Test
    void filledBucketsTakeTheCrate() {
        SortSnapshot snapshot = snapshot(
                chest(concat(stacks(PLANKS, 5), ones(WATER, 3), ones(LAVA, 18))), crate(640), chest(), chest());
        assertTrue(settle(snapshot, SortMode.TIDY) <= 4, "didn't settle");
        assertEquals(Set.of(WATER, LAVA), keysIn(snapshot.invs().get(1)), "the crate: " + dump(snapshot));
        assertEquals(21, snapshot.invs().get(1).total(), dump(snapshot));
    }

    @Test
    void filledBucketsShareALoneCrateWithTheEquipment() {
        // whichever of the two the crate was named for before, or neither
        for (int claim : new int[]{-1, 14, 19}) {
            SortSnapshot snapshot = snapshot(chest(concat(MIXED, ones(WATER, 2), ones(LAVA, 1))),
                    crate(640).with(false, claim), chest(), chest(), chest());
            assertTrue(settle(snapshot, SortMode.TIDY) <= 4, "didn't settle");
            assertEquals(Set.of(PICKAXE, HELMET, WATER, LAVA), keysIn(snapshot.invs().get(1)),
                    "the crate: " + dump(snapshot));
        }
    }

    @Test
    void aSingleFilledBucketJoinsTheEquipmentsCrate() {
        SortSnapshot snapshot = snapshot(chest(concat(MIXED, ones(LAVA, 1))), crate(640).with(false, 14), chest(),
                chest(), chest());
        assertTrue(settle(snapshot, SortMode.TIDY) <= 4, "didn't settle");
        assertEquals(Set.of(PICKAXE, HELMET, LAVA), keysIn(snapshot.invs().get(1)), "the crate: " + dump(snapshot));
    }

    @Test
    void aCrateKeepsWhatItIsFor() {
        // the second crate was the equipment's: it stays so, rather than the first taking over
        SortSnapshot snapshot = snapshot(crate(640, IRON, 7), crate(640).with(false, 14),
                chest(concat(stacks(PLANKS, 10), ones(PICKAXE, 5), ones(HELMET, 3))), chest());
        assertTrue(settle(snapshot, SortMode.TIDY) <= 4, "didn't settle");
        // the iron stacks, so it takes the spare chest rather than the first crate
        assertEquals(Set.of(), keysIn(snapshot.invs().get(0)), dump(snapshot));
        assertEquals(Set.of(PICKAXE, HELMET), keysIn(snapshot.invs().get(1)), dump(snapshot));
        assertTrue(chestWith(snapshot, Set.of(IRON)) >= 0, dump(snapshot));
    }

    @Test
    void whatHasAHomeLeavesTheCrate() {
        SortSnapshot snapshot = snapshot(crate(640, stacks(PLANKS, 10)), chest());
        settle(snapshot, SortMode.TIDY);
        assertEquals(640, count(snapshot.invs().get(1), PLANKS), "the spruce stayed in the crate");
    }

    @Test
    void aDrawerKeepsItsItemAndTakesTheRest() {
        for (SortMode mode : SortMode.values()) {
            SortSnapshot snapshot = snapshot(
                    drawer(Kind.BULK, 1, 2048, IRON, 100),
                    chest(IRON, 64, IRON, 30, OAK, 5));
            settle(snapshot, mode);
            assertEquals(194, count(snapshot.invs().get(0), IRON), mode + ": the iron didn't go to its drawer");
            assertEquals(Set.of(OAK), keysIn(snapshot.invs().get(1)), mode + "");
        }
    }

    @Test
    void aSingleDrawerTakesTheItemWithTheMostInTheNetwork() {
        for (SortMode mode : SortMode.values()) {
            SortSnapshot.Inv quad = drawer(Kind.BULK, 4, 512);
            SortSnapshot.Inv single = drawer(Kind.BULK, 2, 2048);
            single.only()[1] = SortSnapshot.NONE; // a void upgrade's slot
            SortSnapshot snapshot = snapshot(quad, single,
                    chest(concat(stacks(PLANKS, 3), stacks(ANDESITE, 5))));
            settle(snapshot, mode);
            assertEquals(320, count(snapshot.invs().get(1), ANDESITE), mode + ": the andesite isn't in the 1x1 drawer");
            assertEquals(192, count(snapshot.invs().get(0), PLANKS), mode + ": the planks aren't in the 2x2 drawer");
        }
    }

    @Test
    void anEmptyDrawerTakesTheItemsFillingTheMostStacks() {
        for (SortMode mode : SortMode.values()) {
            SortSnapshot.Inv drawer = drawer(Kind.BULK, 3, 2048);
            drawer.only()[2] = SortSnapshot.NONE; // a locked slot
            SortSnapshot snapshot = snapshot(drawer,
                    chest(concat(stacks(ANDESITE, 5), stacks(PLANKS, 3), new int[]{GRAVITITE, 64})));
            settle(snapshot, mode);
            SortSnapshot.Inv after = snapshot.invs().get(0);
            assertEquals(320, count(after, ANDESITE), mode + ": the andesite isn't in the drawer");
            assertEquals(192, count(after, PLANKS), mode + ": the planks aren't in the drawer");
            assertEquals(-1, after.key()[2], mode + ": the locked slot was filled");
            assertEquals(64, count(snapshot.invs().get(1), GRAVITITE), mode + ": one stack isn't worth a drawer");
        }
    }

    @Test
    void aCompactingDrawerOnlyTakesIn() {
        for (SortMode mode : SortMode.values()) {
            SortSnapshot snapshot = snapshot(
                    drawer(Kind.POOLED, 2, 4096, IRON, 500, ANDESITE, 3),
                    chest(IRON, 20),
                    chest());
            settle(snapshot, mode);
            assertEquals(520, count(snapshot.invs().get(0), IRON), mode + ": the iron didn't pool");
            assertEquals(3, count(snapshot.invs().get(0), ANDESITE), mode + ": a compacting drawer gave something up");
        }
    }

    @Test
    void aSinkIsFedOnlyWhatItNamesUpToItsRoom() {
        for (SortMode mode : SortMode.values()) {
            int[] limit = {32}, key = {-1}, count = {0}, only = {COAL};
            SortSnapshot.Inv sink = new SortSnapshot.Inv(Kind.SINK, false, limit, key, count, only, Integer.MAX_VALUE,
                    Set.of(COAL), true, false, -1);
            SortSnapshot snapshot = snapshot(sink, chest(COAL, 64, IRON, 64), chest(COAL, 10));
            Planner.Plan plan = Planner.plan(snapshot, mode, Planner.Focus.ALL, SETTINGS);
            long fed = 0;
            for (Move move : plan.moves()) {
                if (move.dstInv() == 0) {
                    assertEquals(COAL, move.key(), mode + ": the sink was fed something else");
                    fed += move.count();
                }
                assertTrue(move.srcInv() != 0, mode + ": taken out of a sink");
            }
            assertEquals(32, fed, mode + ": not topped up");
            settle(snapshot, mode);
            assertEquals(32, count(snapshot.invs().get(0), COAL), mode + ": overfed");
        }
    }

    @Test
    void anItemWithNowhereToGoIsReportedStuck() {
        SortSnapshot.Inv spruce = chest(PLANKS, 64, IRON, 10);
        SortSnapshot.Inv stone = chest(ANDESITE, 64);
        SortSnapshot snapshot = snapshot(
                new SortSnapshot.Inv(false, true, spruce.limit(), spruce.key(), spruce.count(), Set.of(PLANKS)),
                new SortSnapshot.Inv(false, true, stone.limit(), stone.key(), stone.count(), Set.of(ANDESITE)));
        Planner.Plan plan = Planner.plan(snapshot, SortMode.TIDY, Planner.Focus.ALL, SETTINGS);
        assertTrue(plan.stuck().contains(0), "the iron has no home but isn't reported stuck");
    }

    @Test
    void spareChestsGoToSmallFamiliesBeforeTheyMix() {
        // five families of three stacks, under a quarter of a chest each: with chests to spare, each gets its own
        SortSnapshot snapshot = snapshot(
                chest(concat(stacks(PLANKS, 3), stacks(OAK, 3), stacks(ANDESITE, 3), stacks(IRON, 3),
                        stacks(GRAVITITE, 3))),
                chest(), chest(), chest(), chest(), chest());
        assertTrue(settle(snapshot, SortMode.TIDY) <= 4, "didn't settle");
        for (int key : List.of(PLANKS, OAK, ANDESITE, IRON, GRAVITITE)) {
            assertTrue(chestWith(snapshot, Set.of(key)) >= 0, "key " + key + " isn't on its own: " + dump(snapshot));
        }
        // with only two chests they share, coarsely: the blocks together, the rest with the nearest family left
        SortSnapshot few = snapshot(
                chest(concat(stacks(PLANKS, 3), stacks(OAK, 3), stacks(ANDESITE, 3), stacks(IRON, 3),
                        stacks(GRAVITITE, 3))),
                chest());
        settle(few, SortMode.TIDY);
        assertTrue(chestWith(few, Set.of(PLANKS, OAK, ANDESITE)) >= 0, "the blocks aren't together: " + dump(few));
    }

    @Test
    void moreThanSixteenOfAnItemGoToTheNearestFamilyNotTheOddsAndEnds() {
        // 20 oak and 30 andesite fill a slot each, too little for chests of their own by the usual bar, too many for
        // the odds and ends. The one spare chest goes to the bigger, the andesite; the oak goes in with the spruce,
        // the nearest family. The 5 iron are odds and ends, crate or no crate.
        int[] mixed = concat(stacks(PLANKS, 10), new int[]{OAK, 20, IRON, 5, ANDESITE, 30});
        SortSnapshot crated = snapshot(chest(mixed), crate(640), chest());
        assertTrue(settle(crated, SortMode.TIDY) <= 4, "didn't settle");
        assertEquals(Set.of(IRON), keysIn(crated.invs().get(1)), "the crate: " + dump(crated));
        assertTrue(chestWith(crated, Set.of(PLANKS, OAK)) >= 0, dump(crated));
        assertTrue(chestWith(crated, Set.of(ANDESITE)) >= 0, dump(crated));

        SortSnapshot chests = snapshot(chest(mixed), chest(), chest());
        assertTrue(settle(chests, SortMode.TIDY) <= 4, "didn't settle");
        assertTrue(chestWith(chests, Set.of(IRON)) >= 0, "the odds and ends: " + dump(chests));
        assertTrue(chestWith(chests, Set.of(PLANKS, OAK)) >= 0, dump(chests));
        assertTrue(chestWith(chests, Set.of(ANDESITE)) >= 0, dump(chests));

        // no chest to spare: both go in with the spruce
        SortSnapshot tight = snapshot(chest(mixed), crate(640));
        assertTrue(settle(tight, SortMode.TIDY) <= 4, "didn't settle");
        assertEquals(Set.of(IRON), keysIn(tight.invs().get(1)), "the crate: " + dump(tight));
        assertEquals(Set.of(PLANKS, OAK, ANDESITE), keysIn(tight.invs().get(0)), dump(tight));
    }

    @Test
    void moreThanSixteenGoOnToTheNextFamilyWhenTheNearestHasNoRoom() {
        // the 20 oak belong with the spruce, but its chest is in use: the next nearest family, the gravitite, takes
        // them rather than the crate
        SortSnapshot snapshot = snapshot(
                chest(stacks(PLANKS, 10)).with(true, -1),
                chest(stacks(GRAVITITE, 10)),
                crate(640, OAK, 20, IRON, 5));
        Planner.Plan plan = Planner.plan(snapshot, SortMode.TIDY, Planner.Focus.ALL, SETTINGS);
        for (Move move : plan.moves()) {
            assertTrue(Planner.apply(snapshot, move), "move doesn't fit: " + move);
        }
        assertEquals(20, count(snapshot.invs().get(1), OAK), "the oak didn't go to the gravitite: " + dump(snapshot));
        assertEquals(Set.of(IRON), keysIn(snapshot.invs().get(2)), "the crate: " + dump(snapshot));
    }

    @Test
    void aClaimedFamilyHoldsOnWhenItShrinks() {
        // spruce fills a slot: less than the two a spare chest asks, but a chest already kept for it keeps it while
        // it fills half that (one chest, so none is spare for what is too many to be odds and ends either)
        SortSnapshot fresh = snapshot(chest(PLANKS, 64, IRON, 64));
        assertTrue(Planner.plan(fresh, SortMode.TIDY, Planner.Focus.ALL, SETTINGS).claims()[0] != 4,
                "too small for a chest of its own");
        SortSnapshot kept = snapshot(chest(PLANKS, 64, IRON, 64).with(false, 4));
        assertEquals(4, Planner.plan(kept, SortMode.TIDY, Planner.Focus.ALL, SETTINGS).claims()[0],
                "the spruce chest was given up");
    }

    private static SortSnapshot placed(List<SortSnapshot.Pos> positions, SortSnapshot.Inv... invs) {
        return new SortSnapshot(KEYS, List.of(invs), NODES, positions);
    }

    private static SortSnapshot.Pos at(int x) {
        return new SortSnapshot.Pos(x, 64, 0);
    }

    @Test
    void aFullFamilysOverflowTakesTheEmptyChestBesideIt() {
        // the spruce chest is full and two stacks of spruce logs are dropped in the andesite chest: they go to the
        // empty chest beside the spruce, not into the andesite chest, and nothing is left stuck
        SortSnapshot snapshot = placed(List.of(at(0), at(5), at(20), at(1)),
                chest(stacks(PLANKS, 27)).with(false, 4),
                chest(concat(stacks(ANDESITE, 10), stacks(STRIPPED, 2))).with(false, 7),
                chest(), chest());
        settle(snapshot, SortMode.TIDY);
        assertEquals(128, count(snapshot.invs().get(3), STRIPPED),
                "the logs aren't beside the spruce: " + dump(snapshot));
        assertTrue(Planner.plan(snapshot, SortMode.TIDY, Planner.Focus.ALL, SETTINGS).stuck().isEmpty(), "stuck");
    }

    @Test
    void aFamilyFillingAChestAndAHalfIsNotStuck() {
        SortSnapshot snapshot = snapshot(
                chest(stacks(ANDESITE, 27)).with(false, 7),
                chest(stacks(ANDESITE, 13)).with(false, 7),
                chest(IRON, 5));
        Planner.Plan plan = Planner.plan(snapshot, SortMode.TIDY, Planner.Focus.ALL, SETTINGS);
        assertTrue(plan.isEmpty(), "moved: " + plan.moves());
        assertTrue(plan.stuck().isEmpty(), "reported stuck: " + plan.stuck());
    }

    @Test
    void aNewFamilyTakesTheFreeChestNearestItsRelatives() {
        // oak is new to the storage; of the two empty chests it takes the one beside the spruce, its closest relative,
        // though the other comes first
        SortSnapshot snapshot = placed(List.of(at(0), at(10), at(11), at(1)),
                chest(stacks(PLANKS, 20)).with(false, 4),
                chest(concat(stacks(ANDESITE, 12), stacks(OAK, 8))).with(false, 7),
                chest(), chest());
        settle(snapshot, SortMode.TIDY);
        assertEquals(8 * 64, count(snapshot.invs().get(3), OAK), "the oak isn't beside the spruce: " + dump(snapshot));
    }

    @Test
    void aKeptFamilyKeepsItsChestFromAHeavierNewcomer() {
        // two chests: room for one family besides the odds and ends. "a" was kept before; "b" is heavier but new
        List<SortSnapshot.Node> nodes = List.of(new SortSnapshot.Node(-1, "misc"), new SortSnapshot.Node(0, "a"),
                new SortSnapshot.Node(0, "b"));
        int[] slots = {10, 8, 10}, fill = {1000, 800, 1000}, items = {640, 512, 640};
        Grouping.Crates none = new Grouping.Crates(new int[0], new long[0], new int[0]);
        Grouping.Result kept = Grouping.compute(nodes, slots, new int[3], fill, items, new boolean[3], 2, 27, none,
                700, 200, Set.of(), Set.of(1));
        assertEquals(1, kept.group()[1], "the kept family lost its chest");
        assertEquals(SortSnapshot.ROOT, kept.group()[2], "the newcomer took a chest there was no room for");
        // with nothing kept, the heavier takes it
        Grouping.Result fresh = Grouping.compute(nodes, slots, new int[3], fill, items, new boolean[3], 2, 27, none,
                700, 200, Set.of(), Set.of());
        assertEquals(2, fresh.group()[2], "the heavier family didn't get the chest");
    }

    @Test
    void curiosAndTotemsTakeTheCrateBeforeArmour() {
        // a crate with room for 12 items: the 10 armour or the 4 accessories, not both
        List<SortSnapshot.Node> nodes = List.of(new SortSnapshot.Node(-1, "misc"),
                new SortSnapshot.Node(0, Planner.CRATE_CATEGORY), new SortSnapshot.Node(1, "armor"),
                new SortSnapshot.Node(1, Planner.CRATE_FIRST));
        int[] slots = {0, 0, 10, 4}, fill = {0, 0, 1000, 400}, items = {0, 0, 10, 4};
        boolean[] crateable = {false, true, true, true};
        Grouping.Crates crate = new Grouping.Crates(new int[]{1}, new long[]{12}, new int[1]);
        Grouping.Result first = Grouping.compute(nodes, slots, new int[4], fill, items, crateable,
                new boolean[]{false, false, false, true}, 5, 27, crate, 100, 200, Set.of(), Set.of());
        assertEquals(2, first.group()[2], "the armour isn't a group");
        assertEquals(3, first.group()[3], "the accessories aren't a group");
        assertTrue(first.crated(3), "the accessories aren't in the crate");
        assertFalse(first.crated(2), "the armour took the crate");
        // without the priority the bigger group, the armour, would have it
        Grouping.Result bySize = Grouping.compute(nodes, slots, new int[4], fill, items, crateable, 5, 27, crate, 100,
                200, Set.of(), Set.of());
        assertTrue(bySize.crated(2), "the test doesn't test the priority");
    }

    @Test
    void unstackableOddsAndEndsTakeTheCrateBeforeStackableOnes() {
        // a crate with room for five items, holding five iron; three saddles wait in a chest
        SortSnapshot snapshot = snapshot(crate(5, IRON, 5), chest(ones(SADDLE, 3)), chest());
        assertTrue(settle(snapshot, SortMode.TIDY) <= 4, "didn't settle");
        assertEquals(3, count(snapshot.invs().get(0), SADDLE), "the saddles aren't in the crate: " + dump(snapshot));
        assertEquals(0, count(snapshot.invs().get(0), IRON), "the iron kept the crate: " + dump(snapshot));
    }

    @Test
    void stackableOddsAndEndsTakeAChestBeforeTheCrate() {
        // the crate has room for all, but the iron stacks: it takes the free chest
        SortSnapshot snapshot = snapshot(crate(640, IRON, 5), chest(ones(SADDLE, 3)), chest());
        assertTrue(settle(snapshot, SortMode.TIDY) <= 4, "didn't settle");
        assertEquals(Set.of(SADDLE), keysIn(snapshot.invs().get(0)), dump(snapshot));
        assertTrue(chestWith(snapshot, Set.of(IRON)) >= 0, "the iron has no chest: " + dump(snapshot));
    }

    @Test
    void stackableOddsAndEndsWithNoOtherHomeTakeTheCrate() {
        // the only chest is the spruce's: the iron has nowhere but the crate
        SortSnapshot snapshot = snapshot(chest(stacks(PLANKS, 27)), crate(640, IRON, 7));
        assertTrue(settle(snapshot, SortMode.TIDY) <= 4, "didn't settle");
        assertEquals(7, count(snapshot.invs().get(1), IRON), dump(snapshot));
    }
}
