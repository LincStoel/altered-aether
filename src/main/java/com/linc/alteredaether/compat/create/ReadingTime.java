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
package com.linc.alteredaether.compat.create;

/** How long a Ponder scene's lines stay up: long enough to find a line, read it, and look at what it points at. */
public final class ReadingTime {
    private static final int FIND = 20, LEAST = 60;
    private static final double PER_CHARACTER = 4.0 / 3;

    /** Ticks to show {@code line} for: about 15 characters a second, and a second to find it. */
    public static int of(String line) {
        return Math.max(LEAST, FIND + (int) Math.ceil(line.length() * PER_CHARACTER));
    }

    private ReadingTime() {
    }
}
