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

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A golem network's priority list, as a golem tablet shows it: its linked inventories (by inventory key), first to
 * fill first. Kept as a plain list of keys, changed in place.
 */
public final class PriorityList {
    private PriorityList() {
    }

    /**
     * Brings {@code list} up to date with the inventories linked now: any missing is added at the bottom, in the order
     * given; with {@code prune}, any no longer linked is dropped (without it they are kept, for storage that is linked
     * but can't be told apart while unloaded). Returns whether it changed.
     */
    public static boolean sync(List<Long> list, Collection<Long> linked, boolean prune) {
        boolean changed = false;
        Set<Long> have = new HashSet<>(list);
        if (prune) {
            Set<Long> keep = new HashSet<>(linked);
            changed = list.removeIf(key -> !keep.contains(key));
            have.retainAll(keep);
        }
        for (long key : linked) {
            if (have.add(key)) {
                list.add(key);
                changed = true;
            }
        }
        return changed;
    }

    /** {@code list} with only what is in {@code linked}, in its order. */
    public static List<Long> view(List<Long> list, Collection<Long> linked) {
        Set<Long> keep = new HashSet<>(linked);
        List<Long> out = new ArrayList<>(linked.size());
        Set<Long> seen = new HashSet<>();
        for (long key : list) {
            if (keep.contains(key) && seen.add(key)) {
                out.add(key);
            }
        }
        return out;
    }

    /**
     * Moves {@code block} (one inventory, or a chain of them, in the order to keep) to just before {@code before}, or
     * to the bottom if that is null or not in the list. Keys of the block not in the list are left out. Returns
     * whether the list changed.
     */
    public static boolean move(List<Long> list, List<Long> block, @Nullable Long before) {
        List<Long> moving = new ArrayList<>();
        Set<Long> in = new HashSet<>(list);
        for (long key : new LinkedHashSet<>(block)) {
            if (in.contains(key)) {
                moving.add(key);
            }
        }
        if (moving.isEmpty() || before != null && moving.contains(before)) {
            return false;
        }
        List<Long> old = new ArrayList<>(list);
        list.removeAll(moving);
        int at = before == null ? -1 : list.indexOf(before);
        list.addAll(at < 0 ? list.size() : at, moving);
        return !old.equals(list);
    }

    /**
     * Pulls each chain together: its members sit just after the highest of them, in the order they had. A chest that
     * left a chain keeps its place. Returns whether the list changed.
     */
    public static boolean gather(List<Long> list, List<List<Long>> chains) {
        List<Long> old = new ArrayList<>(list);
        List<List<Long>> ordered = new ArrayList<>();
        for (List<Long> chain : chains) {
            List<Long> present = new ArrayList<>();
            for (long key : chain) {
                if (list.contains(key) && !present.contains(key)) {
                    present.add(key);
                }
            }
            if (present.size() >= 2) {
                ordered.add(present);
            }
        }
        Map<Long, Integer> index = indices(list);
        ordered.sort(Comparator.comparingInt(chain -> chain.stream().mapToInt(index::get).min().orElse(0)));
        for (List<Long> chain : ordered) {
            Map<Long, Integer> at = indices(list);
            chain.sort(Comparator.comparingInt(at::get));
            long top = chain.getFirst();
            List<Long> rest = chain.subList(1, chain.size());
            list.removeAll(rest);
            list.addAll(list.indexOf(top) + 1, rest);
        }
        return !old.equals(list);
    }

    /** {@code primary}, then what each of {@code others} has that it doesn't, in their order. */
    public static List<Long> merge(List<Long> primary, List<List<Long>> others) {
        List<Long> out = new ArrayList<>(new LinkedHashSet<>(primary));
        Set<Long> seen = new HashSet<>(out);
        for (List<Long> other : others) {
            for (long key : other) {
                if (seen.add(key)) {
                    out.add(key);
                }
            }
        }
        return out;
    }

    private static Map<Long, Integer> indices(List<Long> list) {
        Map<Long, Integer> index = new HashMap<>();
        for (int i = 0; i < list.size(); i++) {
            index.putIfAbsent(list.get(i), i);
        }
        return index;
    }
}
