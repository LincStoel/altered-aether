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
package com.linc.alteredaether.compat.create.solar;

import com.linc.alteredaether.AlteredAether;

import java.util.List;
import java.util.Map;

/**
 * The words of the solar plant's three Ponder scenes ({@link SolarPonder}), kept apart from them so the language file
 * can be generated without Create: Ponder looks each line up by its number in its scene.
 */
public final class SolarPonderText {
    public record Scene(String id, String header, List<String> lines) {
        public String line(int index) {
            return lines.get(index);
        }
    }

    public static final Scene RECEIVER = new Scene("solar_receiver", "Building a Solar Receiver", List.of(
            "A Solar Receiver boils water into steam with the sunlight its lenses focus on it",
            "Its bottom layer is Solar Receiver Controllers, with Solar Casings stacked on them",
            "It may be one, two or three blocks across, so long as its whole bottom layer is controllers",
            "Each of its blocks lets it carry 6 more heat",
            "Pipe water into any of its faces...",
            "...and pull steam out of any of them",
            "It glows brighter the more heat is focused on it"));
    public static final Scene LENS = new Scene("zanite_lens", "Fielding Zanite Lenses", List.of(
            "Zanite Lenses turn to reflect the sun onto the Solar Receiver nearest them",
            "The lens nearest the receiver sets the field's height: lenses at any other height don't count",
            "Lenses count out to twice the receiver's top above the field, up to 48 blocks",
            "A lens needs open sky above it...",
            "...and a clear line to the receiver; glass doesn't block it",
            "64 lenses heat one full boiler. A receiver takes as many as you can field, but each of its blocks carries only 6 heat",
            "They work by day, rising from dawn to full sun; rain and storms dim them, except in the Aether",
            "Engineer's Goggles on the receiver show its field, its heat and its steam"));
    public static final Scene COIL = new Scene("steam_coil", "Heating Boilers with Steam", List.of(
            "A Steam Coil heats the boiler over it with steam",
            "Pipe steam into it: 10 mB a tick gives one heat level, 20 gives two",
            "Steam from other mods works as well",
            "It gives the steam back as water: pipe it to the receiver to boil again",
            "It burns steam only with a boiler over it"));
    public static final List<Scene> ALL = List.of(RECEIVER, LENS, COIL);

    /** The scenes' lines in the language file, as Ponder names them. */
    public static void language(Map<String, String> lang) {
        for (Scene scene : ALL) {
            String prefix = AlteredAether.MOD_ID + ".ponder." + scene.id() + ".";
            lang.put(prefix + "header", scene.header());
            for (int i = 0; i < scene.lines().size(); i++) {
                lang.put(prefix + "text_" + (i + 1), scene.lines().get(i));
            }
        }
    }

    private SolarPonderText() {
    }
}
