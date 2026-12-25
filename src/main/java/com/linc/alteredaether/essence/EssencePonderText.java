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
            "Essence Channels are endless sources of Æ that float over Highlands islets. They can't be broken or moved",
            "To use one, build a circle of Essence Capstones level with it",
            "Place eight in all. North, south, east, and west go 2 to 6 blocks out, and diagonals go 2 to 4 blocks each way",
            "Each one needs a clear view of the orb. You can put anything under them",
            "Each capstone needs a gem. Use zanite, skyjade, an enchanted gravitite ingot, or an ambrosium shard",
            "One gem on its own stays dim. Capstones work in opposite pairs",
            "Match the gem and the distance, and the pair lights a ring and catches a quarter of the flow",
            "If the gems or distances don't match, the pair catches nothing",
            "Pairs don't have to match each other. This one is 5 blocks out, and the first is 4",
            "A full circle catches the whole flow. It also heals players inside, and slowly repairs what they're holding",
            "Every landmark except the Great Fracture has an Essence Wellspring, with golden rings",
            "Channels give 24 to 80 Æ per tick, and Wellsprings give 80 to 128. The flow rises and falls by a quarter over about 20 minutes",
            "Wellsprings also heal twice as fast, and make Quintessence Phials twice as strong",
            "Use an empty hand to take a gem back. Breaking a capstone drops its gem too"));
    public static final Scene CHARGING = new Scene("essence_charging", "Charging Jars at an Essence Source", List.of(
            "Aether Jars are the only way to carry Æ away from an essence source",
            "Place an Essence Plinth straight below the orb, up to six blocks down, with nothing solid in between",
            "Put jars on it, like you would on a Create depot. It fills them one at a time",
            "Placed jars charge too, if they have a lightning rod on top and are within six blocks of the orb",
            "Jars farther out get nothing",
            "The plinth and each rod get an equal share of the flow, so more rods on a large jar means a bigger share",
            "Hoppers, funnels, and Mechanical Arms can load and unload the plinth"));
    /** The flow the infusion scene times a phial by: a typical Channel's. */
    private static final int TYPICAL_FLOW = 40;
    public static final Scene INFUSION = new Scene("essence_infusion", "Infusing Items on an Essence Plinth", List.of(
            "Start with a full circle. Every pair here has matching gems and distances",
            "Place an Essence Plinth below the orb, up to six blocks down, with nothing solid in between",
            "Plinths can also infuse items. Put one on, and it soaks up Æ until it turns into something else",
            "Each recipe costs a set amount of Æ. Items without a recipe can't be placed",
            "Stacks are infused one item at a time. Holystone becomes celezite for "
                    + number(EssenceInfusionRecipe.CELEZITE_COST) + " Æ each",
            "Stronger flow means faster infusing. At " + TYPICAL_FLOW
                    + " Æ per tick, a phial takes " + EssenceInfusionRecipe.PHIAL_COST / TYPICAL_FLOW / 20
                    + " seconds",
            "A glass bottle becomes a Quintessence Phial for " + number(EssenceInfusionRecipe.PHIAL_COST)
                    + " Æ. A Skyroot Bucket becomes a Skyroot Quintessence Bucket for "
                    + number(EssenceInfusionRecipe.BUCKET_COST) + " Æ",
            "Phials made at a Wellspring are twice as strong",
            "Use an empty hand to take items back, finished ones first. Hoppers, funnels, and Mechanical Arms work too",
            "Look in JEI to see every infusion and what it costs"));
    public static final Scene GENERATORS = new Scene("quintessence_generators", "Setting Liquid Quintessence into Stone",
            List.of(
            "Use a Skyroot Quintessence Bucket to place Liquid Quintessence",
            "When it flows into water, it turns to stone, just like lava",
            "Over most blocks, you get Holystone",
            "Mine it, and more takes its place. You've got a Holystone generator!",
            "The block underneath decides which stone you get",
            "Over a block of enchanted gravitite, you get Celezite",
            "Over an ambrosium block, Sylicite",
            "Over ice, Icestone",
            "If a source block touches water, it turns to Nadirite. That uses up the source, so it only works once",
            "Use a Skyroot Bucket to pick a source back up",
            "When it falls onto water, the water turns to stone. The block under the water decides which one"));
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
