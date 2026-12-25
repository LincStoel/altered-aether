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
package com.linc.alteredaether.electric;

import com.linc.alteredaether.AlteredAether;

import java.util.List;
import java.util.Map;

/**
 * The words of the Aerogel Wheel's Ponder scene (compat/create/WheelPonder), kept apart from it so the language file
 * can be generated without Create: Ponder looks each line up by its number in the scene.
 */
public final class WheelPonderText {
    public static final String SCENE = "aerogel_wheel";
    public static final String HEADER = "Spinning the Aerogel Wheel";
    public static final List<String> LINES = List.of(
            "The Aerogel Wheel runs on the charge of two Aether Jars",
            "Put a jar on each side, two blocks out, with a lightning rod on top level with the wheel",
            "The rods can point in any direction, as long as they're attached to the top of a charged jar",
            "Charge the jars with lightning, Squall Generators aimed at the rods, or cables into the bottom",
            "It turns at 12 RPM and gives 1024 stress units, draining both jars as it runs",
            "It stops if either jar runs out, or if it gets a redstone signal");

    /** The scene's lines in the language file, as Ponder names them. */
    public static void language(Map<String, String> lang) {
        String prefix = AlteredAether.MOD_ID + ".ponder." + SCENE + ".";
        lang.put(prefix + "header", HEADER);
        for (int i = 0; i < LINES.size(); i++) {
            lang.put(prefix + "text_" + (i + 1), LINES.get(i));
        }
    }

    private WheelPonderText() {
    }
}
