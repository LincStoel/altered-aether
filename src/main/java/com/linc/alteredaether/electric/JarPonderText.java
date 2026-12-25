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
            "Aether Jars store Æ, and lightning fills them",
            "Lightning charges a jar when it strikes the jar, or a lightning rod on top",
            "Each bolt fills a quarter of the jar. The fuller it is, the brighter its copper glows",
            "Cables put Æ in through the bottom and take it out of the top",
            "A broken jar keeps its charge"));
    public static final Scene COPPER = new Scene("aether_jar_copper", "Electrifying Copper", List.of(
            "A charged Aether Jar electrifies the copper it stands on",
            "The charge spreads to 64 connected blocks. Copper blocks, stairs, slabs, grates, and bulbs all work",
            "Anything that walks onto live copper gets shocked and thrown back",
            "Each live block slowly drains the jar. Once it's empty, the copper is safe again",
            "Leather and gem boots protect you"));
    public static final Scene LIVE_ROD = new Scene("aether_jar_live_rod", "Live Lightning Rods", List.of(
            "A lightning rod on top of a charged Aether Jar is live",
            "Anything touching it gets shocked now and then",
            "These shocks don't drain the jar"));
    public static final Scene LARGE = new Scene("aether_jar_large", "Large Aether Jars", List.of(
            "Aether Jars facing the same way join up, like fluid tanks",
            "A large jar can be 3 blocks wide and 32 long. It holds as much, and charges and drains as fast, as all of its jars combined",
            "Take Æ from any block on the top, or put lightning rods there",
            "Put Æ into any block on the bottom, or stand it on copper",
            "Break a block off and it keeps its share of the charge. The rest join back up as best they can"));
    public static final Scene GENERATOR = new Scene("squall_generator_charging", "Charging Jars with a Squall Generator", List.of(
            "Squall Generators shock whatever their open top faces",
            "Give it aerclouds or Æ, and it sparks once a second",
            "A lightning rod up to 8 blocks straight ahead draws the arc, as long as nothing is in the way",
            "Put that rod on an Aether Jar, and every shock charges the jar",
            "Each shock gives 900 Æ. A blue aercloud makes 36,000 in all, and a golden one 216,000"));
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
