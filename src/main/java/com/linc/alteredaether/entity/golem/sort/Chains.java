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
package com.linc.alteredaether.entity.golem.sort;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Which chests a golem tablet shows chained together, so they move as one in its priority list: those tidy mode keeps
 * for one family because one chest isn't enough for it, and those strictly pinned to the same item (which fill one
 * after another). Chains that share a chest are one chain.
 */
public final class Chains {
    private Chains() {
    }

    /**
     * The chains among {@code snapshot}'s inventories, each in index order, chains ordered by their first index.
     *
     * @param claims each inventory's family as the plan judged it (-1 for none), as {@link Planner.Plan#claims}
     * @param tidy   whether the network sorts in tidy mode: only then are chests kept for families
     */
    public static List<List<Integer>> of(SortSnapshot snapshot, int[] claims, boolean tidy) {
        int n = snapshot.invs().size();
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) {
            parent[i] = i;
        }
        boolean[] chained = new boolean[n];
        if (tidy) {
            Map<Integer, Integer> firstOfFamily = new HashMap<>();
            for (int i = 0; i < n; i++) {
                SortSnapshot.Inv inv = snapshot.invs().get(i);
                boolean chest = inv.kind() == SortSnapshot.Kind.STORAGE || inv.kind() == SortSnapshot.Kind.MISC;
                int claim = i < claims.length ? claims[i] : -1;
                if (!chest || !inv.pins().isEmpty() || inv.isEmpty() || claim < 0) {
                    continue;
                }
                Integer first = firstOfFamily.putIfAbsent(claim, i);
                if (first != null) {
                    union(parent, first, i);
                    chained[first] = chained[i] = true;
                }
            }
        }
        Map<Integer, Integer> firstPinning = new HashMap<>();
        for (int i = 0; i < n; i++) {
            SortSnapshot.Inv inv = snapshot.invs().get(i);
            if (!inv.strict() || inv.source() || inv.kind() == SortSnapshot.Kind.SINK) {
                continue;
            }
            for (int key : inv.pins()) {
                Integer first = firstPinning.putIfAbsent(key, i);
                if (first != null && first != i) {
                    union(parent, first, i);
                    chained[first] = chained[i] = true;
                }
            }
        }
        Map<Integer, List<Integer>> byRoot = new HashMap<>();
        for (int i = 0; i < n; i++) {
            if (chained[i]) {
                byRoot.computeIfAbsent(find(parent, i), r -> new ArrayList<>()).add(i);
            }
        }
        List<List<Integer>> out = new ArrayList<>();
        for (List<Integer> chain : byRoot.values()) {
            if (chain.size() >= 2) {
                chain.sort(null);
                out.add(List.copyOf(chain));
            }
        }
        out.sort(Comparator.comparingInt(chain -> chain.getFirst()));
        return out;
    }

    private static int find(int[] parent, int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    private static void union(int[] parent, int a, int b) {
        int ra = find(parent, a), rb = find(parent, b);
        if (ra != rb) {
            parent[Math.max(ra, rb)] = Math.min(ra, rb);
        }
    }
}
