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
import com.linc.alteredaether.entity.golem.sort.PriorityList;
import com.linc.alteredaether.entity.golem.sort.SortSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A golem network's priority list on the server, as its golem tablets show it: which linked inventories it holds and
 * in what order, worked out against what is linked now (see {@link PriorityList}).
 */
public final class GolemTablets {
    private GolemTablets() {
    }

    /**
     * Every linked inventory by key, in link order, with one of its blocks: a loaded one's key, else its block's. An
     * unloaded block next to another linked one known to be an inventory's key is taken as the other half of it.
     *
     * @param allLoaded whether every link was loaded, so every key is known
     */
    public record Linked(Map<Long, BlockPos> blocks, boolean allLoaded) {
        public List<Long> keys() {
            return new ArrayList<>(blocks.keySet());
        }
    }

    public static Linked linked(ServerLevel level, GolemNetworks.Net net) {
        Map<Long, BlockPos> blocks = new LinkedHashMap<>();
        boolean allLoaded = true;
        for (BlockPos pos : net.links()) {
            if (level.isLoaded(pos)) {
                blocks.putIfAbsent(GolemStorage.inventoryKey(level, pos), pos);
                continue;
            }
            allLoaded = false;
            long key = pos.asLong();
            if (!net.icons().containsKey(key) && halfOfKnown(net, pos)) {
                continue;
            }
            blocks.putIfAbsent(key, pos);
        }
        return new Linked(blocks, allLoaded);
    }

    private static boolean halfOfKnown(GolemNetworks.Net net, BlockPos pos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos other = pos.relative(direction);
            if (net.links().contains(other) && net.icons().containsKey(other.asLong())) {
                return true;
            }
        }
        return false;
    }

    /** The priority list as it stands: the linked inventories only, first to fill first. Brings the saved one up to date. */
    public static List<Long> order(ServerLevel level, GolemNetworks networks, GolemNetworks.Net net) {
        Linked linked = linked(level, net);
        List<Long> keys = linked.keys();
        networks.syncPriority(net, keys, linked.allLoaded());
        return PriorityList.view(net.priority(), keys);
    }

    /**
     * Each of {@code invKeys}' place in {@code net}'s priority list, for {@link SortSnapshot#priority}; any it doesn't
     * hold yet come after the rest, in the order given.
     */
    static int[] ranks(ServerLevel level, GolemNetworks networks, GolemNetworks.Net net, List<Long> invKeys) {
        List<Long> order = order(level, networks, net);
        Map<Long, Integer> place = new HashMap<>();
        for (int i = 0; i < order.size(); i++) {
            place.put(order.get(i), i);
        }
        int[] ranks = new int[invKeys.size()];
        for (int i = 0; i < invKeys.size(); i++) {
            ranks[i] = place.getOrDefault(invKeys.get(i), order.size() + i);
        }
        return ranks;
    }

    /** Works out the chains from a sort's plan and its snapshot, by inventory key, and saves them with the network. */
    static void chains(GolemNetworks networks, GolemNetworks.Net net, SortSnapshot snapshot, List<Long> invKeys,
                       int[] claims) {
        List<List<Long>> chains = new ArrayList<>();
        for (List<Integer> chain : Chains.of(snapshot, claims, net.mode() == GolemMode.TIDY)) {
            List<Long> keys = new ArrayList<>(chain.size());
            for (int i : chain) {
                keys.add(invKeys.get(i));
            }
            chains.add(keys);
        }
        networks.setChains(net, chains);
    }
}
