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
package com.linc.alteredaether.essence;

import com.linc.alteredaether.AlteredAether;

import java.util.List;
import java.util.Map;

/**
 * The words of the essence circle's and Liquid Quintessence's Ponder scenes (compat/create/EssencePonder), kept apart from them so the
 * language file can be generated without Create: Ponder looks each line up by its number in its scene.
 */
public final class EssencePonderText {
    public record Scene(String id, String header, List<String> lines) {
        public String line(int index) {
            return lines.get(index);
        }
    }

    public static final Scene CIRCLE = new Scene("essence_circle", "Building an Essence Circle", List.of(
            "Essence Channels are endless springs of Æ, small orbs of light hanging over Highlands islets. They can't be broken or moved",
            "To draw on one, build a circle of Essence Capstones level with it",
            "One stands at each of the eight compass points: 2 to 6 blocks out to the north, south, east and west, 2 to 4 each way on the diagonals",
            "Each needs a clear line of sight to the orb; what holds it up doesn't matter",
            "A capstone works only with a gem set in it: a zanite gemstone, skyjade, an enchanted gravitite ingot or an ambrosium shard",
            "On its own, though, its gem stays dim: capstones work in opposite pairs",
            "A pair holding the same gem at the same distance from the orb catches a quarter of its flow, and lights a ring round it",
            "Different gems in a pair, or different distances, catch nothing",
            "Each pair may have its own gem and its own distance: this one stands 5 blocks out, the first 4",
            "A full circle catches the whole flow. Players inside it heal, and what they hold is slowly mended",
            "Over each landmark but the Great Fracture hangs an Essence Wellspring. Its rings shine gold",
            "A full circle draws 24 to 80 Æ a tick from a Channel, but 80 to 128 from a Wellspring. Either swells and ebbs a quarter over about 20 minutes",
            "A Wellspring also heals twice as fast, and Quintessence Phials made at one are twice as strong",
            "Take a gem back with an empty hand; a broken capstone drops its gem"));
    public static final Scene CHARGING = new Scene("essence_charging", "Charging Jars at an Essence Source", List.of(
            "Æ leaves an essence source only in Aether Jars",
            "Set an Essence Plinth right below the orb, up to six blocks down, with nothing solid between",
            "It holds items as a Create depot does: jars on it are filled one at a time, and set aside once full",
            "An Aether Jar with a lightning rod on top charges too, within six blocks of the orb and up to six below it",
            "A jar further out gets nothing",
            "The flow is shared evenly among the plinth and the rods; a large jar takes a share for each rod on its top",
            "Hoppers, funnels and Mechanical Arms can fill the plinth and empty it"));
    /** The flow the infusion scene times a phial by: a typical Channel's. */
    private static final int TYPICAL_FLOW = 40;
    public static final Scene INFUSION = new Scene("essence_infusion", "Infusing Items on an Essence Plinth", List.of(
            "Here is a full circle: every capstone holds an enchanted gravitite ingot, and each opposite pair stands the same distance out",
            "Set an Essence Plinth a few blocks below the orb: up to six down, with nothing solid between",
            "Besides charging Aether Jars, a plinth infuses: an item set on it soaks up the orb's flow and turns into something else",
            "Only items with an infusion recipe go on. Each recipe has a cost in Æ, and once that much has poured in, the item changes",
            "A stack is worked one item at a time, and what is done gathers beside it. Holystone becomes celezite for "
                    + number(EssenceInfusionRecipe.CELEZITE_COST) + " Æ a block",
            "The time is the cost over the flow, so a stronger source works faster: drawing " + TYPICAL_FLOW
                    + " Æ a tick, a circle makes a phial in " + EssenceInfusionRecipe.PHIAL_COST / TYPICAL_FLOW / 20
                    + " seconds",
            "A glass bottle becomes a Quintessence Phial for " + number(EssenceInfusionRecipe.PHIAL_COST)
                    + " Æ, and a Skyroot Bucket a Skyroot Quintessence Bucket for "
                    + number(EssenceInfusionRecipe.BUCKET_COST) + " Æ",
            "A phial remembers its source: one made at a Wellspring is twice as strong",
            "Take things back with an empty hand, finished ones first. Hoppers, funnels and Mechanical Arms can work it too",
            "Infusions are a recipe type of their own, altered_aether:essence_infusion, so datapacks can add more. JEI lists each with its cost"));
    public static final Scene GENERATORS = new Scene("quintessence_generators", "Setting Liquid Quintessence into Stone",
            List.of(
            "A Skyroot Quintessence Bucket pours out a source of Liquid Quintessence",
            "Where flowing quintessence meets water, it sets into stone, as lava does",
            "Over most blocks it sets into Holystone",
            "Mine it and the quintessence flows back and sets again: a Holystone generator",
            "The block under the spot where it sets decides the stone",
            "Over a block of enchanted gravitite it sets into Celezite",
            "Over an ambrosium block, Sylicite",
            "Over ice, Icestone",
            "A source block that meets water sets into Nadirite, whatever lies under it. Nothing flows back, so this can't be repeated",
            "A Skyroot Bucket scoops a source back up",
            "Quintessence falling onto water sets the water itself, so the block under the water decides the stone"));
    public static final List<Scene> ALL = List.of(CIRCLE, CHARGING, INFUSION, GENERATORS);

    private static String number(int value) {
        return String.format(java.util.Locale.ROOT, "%,d", value);
    }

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

    private EssencePonderText() {
    }
}
