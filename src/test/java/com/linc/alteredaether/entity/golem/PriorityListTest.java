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

import com.linc.alteredaether.entity.golem.sort.PriorityList;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A golem tablet's priority list: new links go to the bottom, cards and chains move where they are dropped, chains
 * come together under their highest member, and lists of networks that join are merged.
 */
class PriorityListTest {
    private static List<Long> list(long... keys) {
        List<Long> out = new ArrayList<>();
        for (long key : keys) {
            out.add(key);
        }
        return out;
    }

    @Test
    void newLinksGoToTheBottomAndGoneOnesArePrunedOnlyWhenAsked() {
        List<Long> order = list(3, 1, 2);
        assertTrue(PriorityList.sync(order, list(1, 2, 3, 4, 5), false));
        assertEquals(list(3, 1, 2, 4, 5), order);
        assertFalse(PriorityList.sync(order, list(1, 2, 3, 4, 5), false));
        assertFalse(PriorityList.sync(order, list(1, 4), false), "kept unlinked keys without prune");
        assertEquals(list(3, 1, 2, 4, 5), order);
        assertEquals(list(1, 4), PriorityList.view(order, list(4, 1)));
        assertTrue(PriorityList.sync(order, list(1, 4), true));
        assertEquals(list(1, 4), order);
    }

    @Test
    void aCardMovesBeforeTheOneItIsDroppedOn() {
        List<Long> order = list(1, 2, 3, 4, 5);
        assertTrue(PriorityList.move(order, list(5), 2L));
        assertEquals(list(1, 5, 2, 3, 4), order);
        assertTrue(PriorityList.move(order, list(1), null));
        assertEquals(list(5, 2, 3, 4, 1), order);
        assertFalse(PriorityList.move(order, list(3), 4L), "already there");
        assertFalse(PriorityList.move(order, list(9), 2L), "not in the list");
    }

    @Test
    void aChainMovesAsOne() {
        List<Long> order = list(1, 2, 3, 4, 5, 6);
        assertTrue(PriorityList.move(order, list(4, 5), 1L));
        assertEquals(list(4, 5, 1, 2, 3, 6), order);
        assertFalse(PriorityList.move(order, list(4, 5), 5L), "dropped on itself");
    }

    @Test
    void chainsComeTogetherUnderTheirHighestMember() {
        List<Long> order = list(1, 2, 3, 4, 5, 6);
        assertTrue(PriorityList.gather(order, List.of(list(5, 2), list(6, 3))));
        assertEquals(list(1, 2, 5, 3, 6, 4), order);
        assertFalse(PriorityList.gather(order, List.of(list(5, 2), list(6, 3))), "gathering twice changes nothing");
        // one leaving its chain stays where it is
        assertFalse(PriorityList.gather(order, List.of(list(2, 5))));
        assertEquals(list(1, 2, 5, 3, 6, 4), order);
    }

    @Test
    void joinedNetworksKeepTheBiggestsOrderFirst() {
        assertEquals(list(1, 2, 3, 7, 6), PriorityList.merge(list(1, 2, 3), List.of(list(7, 2), list(6))));
    }
}
