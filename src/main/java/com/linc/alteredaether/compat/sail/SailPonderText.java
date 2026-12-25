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
package com.linc.alteredaether.compat.sail;

import com.linc.alteredaether.AlteredAether;

import java.util.List;
import java.util.Map;

/**
 * The words of the Aether sail's Ponder scene ({@link SailPonder}), kept apart from it so the language file can be
 * generated without Create: Ponder looks each line up by its number in its scene.
 */
public final class SailPonderText {
    static final String ID = "aether_sail";
    static final String HEADER = "Rigging Aether Sails";
    static final List<String> LINES = List.of(
            "In the Aether, sails catch essence currents and push your ship along",
            "Join sails edge to edge, facing the same way. With enough, the clear film turns cloudy",
            "The ship moves the way the cloudy side faces",
            "Add more sails to the sheet for more thrust",
            "The push is stronger higher up, and near Essence Channels and Wellsprings",
            "A redstone signal stops the whole sheet");

    /** The scene's lines in the language file, as Ponder names them. */
    public static void language(Map<String, String> lang) {
        String prefix = AlteredAether.MOD_ID + ".ponder." + ID + ".";
        lang.put(prefix + "header", HEADER);
        for (int i = 0; i < LINES.size(); i++) {
            lang.put(prefix + "text_" + (i + 1), LINES.get(i));
        }
    }

    private SailPonderText() {
    }
}
