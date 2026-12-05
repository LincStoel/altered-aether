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
 * The words of the Aether Jar's Ponder scenes (compat/create/JarPonder), kept apart from them so the language file can
 * be generated without Create: Ponder looks each line up by its number in its scene.
 */
public final class JarPonderText {
    public record Scene(String id, String header, List<String> lines) {
        public String line(int index) {
            return lines.get(index);
        }
    }

    public static final Scene LIGHTNING = new Scene("aether_jar_lightning", "Charging Aether Jars with Lightning", List.of(
            "An Aether Jar stores Æ, and lightning is the way to fill it",
            "Lightning striking the jar, or a lightning rod standing on its top, charges it",
            "Each bolt fills a quarter of the jar: the copper band glows brighter the fuller it is",
            "Cables can feed it Æ through its bottom too, and draw it out of its top",
            "A broken jar keeps its charge"));
    public static final Scene COPPER = new Scene("aether_jar_copper", "Electrifying Copper", List.of(
            "A charged Aether Jar standing on copper electrifies it",
            "The copper under the jar and up to 64 blocks joined to it go live: blocks, cut copper, stairs, slabs, grates and bulbs, waxed or weathered",
            "Anything walking onto live copper is shocked and thrown back the way it came",
            "Each live block slowly drains the jar; once the jar runs dry the copper goes dead",
            "Leather and gem boots insulate their wearer"));
    public static final Scene LIVE_ROD = new Scene("aether_jar_live_rod", "Live Lightning Rods", List.of(
            "A lightning rod standing on a charged Aether Jar's top is live",
            "Whatever touches it is shocked now and then",
            "Its shocks cost the jar nothing"));
    public static final Scene LARGE = new Scene("aether_jar_large", "Large Aether Jars", List.of(
            "Aether Jars facing the same way join into large jars, as fluid tanks do",
            "Up to 3 blocks across and 32 long. A large jar holds as much as all its jars together, and takes in and gives out as fast as all of them",
            "Each block of its top layer gives out Æ at its own top, and takes a lightning rod",
            "Each block of its bottom layer takes Æ in at its own bottom, and can stand on copper",
            "A block broken out of it takes its even share of the charge, and the jars left re-form as best they can"));
    public static final Scene GENERATOR = new Scene("squall_generator_charging", "Charging Jars with a Squall Generator", List.of(
            "A Squall Generator shocks whatever its open top faces",
            "Feed it aerclouds, or power it with Æ, and it sparks once a second",
            "A lightning rod up to 8 blocks straight out from its face, with open space between, draws the arc",
            "If that rod stands on an Aether Jar's top, every shock charges the jar",
            "Each shock gives 900 Æ: a blue aercloud's worth is 36,000, a golden aercloud's 216,000"));
    public static final List<Scene> ALL = List.of(LIGHTNING, COPPER, LIVE_ROD, LARGE, GENERATOR);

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

    private JarPonderText() {
    }
}
