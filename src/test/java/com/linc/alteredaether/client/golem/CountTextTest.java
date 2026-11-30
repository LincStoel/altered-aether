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
package com.linc.alteredaether.client.golem;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The network screen's counts fit a slot: three characters at most, rounded down. */
class CountTextTest {
    @Test
    void boundaries() {
        assertEquals("0", CountText.of(0));
        assertEquals("64", CountText.of(64));
        assertEquals("999", CountText.of(999));
        assertEquals("1k", CountText.of(1000));
        assertEquals("1k", CountText.of(1999));
        assertEquals("35k", CountText.of(35_400));
        assertEquals("99k", CountText.of(99_999));
        assertEquals(".1M", CountText.of(100_000));
        assertEquals(".9M", CountText.of(999_999));
        assertEquals("1M", CountText.of(1_000_000));
        assertEquals("99M", CountText.of(99_999_999));
        assertEquals(".1G", CountText.of(100_000_000));
        assertEquals("1G", CountText.of(1_000_000_000));
        assertEquals("9E", CountText.of(Long.MAX_VALUE));
    }

    @Test
    void neverLongerThanThree() {
        Random random = new Random(42);
        for (int digits = 1; digits <= 19; digits++) {
            long low = (long) Math.pow(10, digits - 1);
            for (int i = 0; i < 200; i++) {
                long value = digits == 19 ? low + (long) (random.nextDouble() * (Long.MAX_VALUE - low))
                        : low + (long) (random.nextDouble() * 9 * low);
                String text = CountText.of(value);
                assertTrue(text.length() <= 3, value + " reads " + text);
            }
        }
        for (long power = 1; power > 0 && power <= Long.MAX_VALUE / 10; power *= 10) {
            for (long value : new long[]{power - 1, power, power * 10 - 1}) {
                assertTrue(CountText.of(value).length() <= 3, value + " reads " + CountText.of(value));
            }
        }
    }
}
