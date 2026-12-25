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
 * The words of the solar plant's Ponder scenes ({@link SolarPonder}), kept apart from them so the language file
 * can be generated without Create: Ponder looks each line up by its number in its scene.
 */
public final class SolarPonderText {
    public record Scene(String id, String header, List<String> lines) {
        public String line(int index) {
            return lines.get(index);
        }
    }

    public static final Scene RECEIVER = new Scene("solar_receiver", "Building a Solar Receiver", List.of(
            "Solar Receivers boil water into steam, using sunlight from Zanite Lenses",
            "They merge like fluid tanks, up to three blocks wide and as tall as you like",
            "Each block lets it carry 6 more heat",
            "Pipe water into the top or bottom...",
            "...and pull steam out of the top or bottom. Pipes don't connect to the sides",
            "The more heat it gets, the brighter it glows"));
    public static final Scene LENS = new Scene("zanite_lens", "Fielding Zanite Lenses", List.of(
            "Zanite Lenses reflect sunlight onto the nearest Solar Receiver",
            "Keep them all at the same height. Only lenses level with the one nearest the receiver count",
            "Taller receivers reach farther, out to twice their height or 48 blocks",
            "A lens needs open sky above it...",
            "...and a clear view of the receiver. Glass doesn't block it"));
    public static final Scene POWER = new Scene("zanite_lens_power", "Getting Enough Sunlight", List.of(
            "Every 16 lenses give one heat level",
            "A full boiler takes 288 lenses, and at least 3 receiver blocks",
            "They work by day, and best with the sun up high. Rain and storms dim them, except in the Aether",
            "Look at the receiver with Engineer's Goggles to see its lenses, heat, and steam"));
    public static final Scene BOILER = new Scene("steam_boiler", "Running Boilers on Steam", List.of(
            "Pipe steam straight into a boiler. No burner or water needed",
            "Each 10 mB of steam per tick gives one heat level, water included",
            "Steam from other mods works too",
            "Heaters under the boiler don't count while it's running on steam"));
    public static final List<Scene> ALL = List.of(RECEIVER, LENS, POWER, BOILER);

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
