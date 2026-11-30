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

/**
 * A count as the Golem Chest Network screen's tiles show it: never more than three characters, so it fits a slot at
 * full size, as vanilla's stack counts are drawn. 0 to 999 exactly; then whole thousands (1k to 99k), tenths of a
 * million (.1M to .9M), whole millions (1M to 99M), and so on through G, T, P and E. Always rounded down, so a count
 * never reads as more than there is. Plain Java, no Minecraft classes, so it can be tested on its own.
 */
public final class CountText {
    private static final String[] UNITS = {"k", "M", "G", "T", "P", "E"};

    private CountText() {
    }

    public static String of(long count) {
        if (count < 1000) {
            return Long.toString(count);
        }
        long scale = 1;
        for (int i = 0; i < UNITS.length; i++) {
            scale *= 1000;
            long whole = count / scale;
            if (whole < 100) {
                return whole + UNITS[i];
            }
            if (whole < 1000) {
                return "." + whole / 100 + UNITS[i + 1];
            }
        }
        throw new AssertionError("a long has no more than 9E");
    }
}
