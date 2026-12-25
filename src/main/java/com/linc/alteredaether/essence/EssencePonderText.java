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
            "Essence Channels float over Highlands islets. They give endless Æ, but can't be moved",
            "To use one, build a circle of Essence Capstones level with it",
            "Place eight in all, 2 to 6 blocks out on the sides, and 2 to 4 on the diagonals",
            "Each one needs a clear view of the orb. You can put anything under them"));
    public static final Scene GEMS = new Scene("essence_gems", "Pairing Capstone Gems", List.of(
            "Each capstone needs a gem. Use zanite, skyjade, enchanted gravitite, or ambrosium",
            "One gem on its own stays dim. Capstones work in opposite pairs",
            "Match the gem and the distance, and the pair lights a ring and catches a quarter of the flow",
            "If the gems or distances don't match, the pair catches nothing",
            "Pairs don't have to match each other. This one is 5 blocks out, and the first is 4",
            "Use an empty hand to take a gem back. Breaking a capstone drops its gem too"));
    public static final Scene FLOW = new Scene("essence_flow", "Full Circles and Wellsprings", List.of(
            "A full circle catches the whole flow. It also heals you, and slowly repairs what you're holding",
            "Every landmark except the Great Fracture has an Essence Wellspring, with golden rings",
            "Channels give 24 to 80 Æ per tick, and Wellsprings 80 to 128. The flow slowly rises and falls",
            "Wellsprings also heal twice as fast, and make Quintessence Phials twice as strong"));
    public static final Scene CHARGING = new Scene("essence_charging", "Charging Jars at an Essence Source", List.of(
            "Aether Jars are the only way to carry Æ away from an essence source",
            "Place an Essence Plinth straight below the orb, up to six blocks down, with nothing solid in between",
            "Put jars on it, like you would on a Create depot. It fills them one at a time",
            "Placed jars charge too, if they have a lightning rod on top and are within six blocks of the orb",
            "Jars farther out get nothing",
            "The plinth and each rod get an equal share of the flow, even rods on the same large jar",
            "Hoppers, funnels, and Mechanical Arms can load and unload the plinth"));
    /** The flow the infusion scene times a phial by: a typical Channel's. */
    private static final int TYPICAL_FLOW = 40;
    public static final Scene INFUSION = new Scene("essence_infusion", "Infusing Items on an Essence Plinth", List.of(
            "Place an Essence Plinth up to six blocks below the orb, with nothing solid in between",
            "Plinths can infuse items. Put one on, and it soaks up Æ until it turns into something else",
            "Each recipe costs a set amount of Æ. Items without a recipe can't be placed",
            "Stacks are infused one item at a time. Holystone becomes celezite for "
                    + number(EssenceInfusionRecipe.CELEZITE_COST) + " Æ each",
            "Use an empty hand to take items back. Hoppers, funnels, and Mechanical Arms work too"));
    public static final Scene PHIALS = new Scene("essence_phials", "Making Quintessence Phials", List.of(
            "Infuse a glass bottle to make a Quintessence Phial. It costs "
                    + number(EssenceInfusionRecipe.PHIAL_COST) + " Æ",
            "Stronger flow means faster infusing. At " + TYPICAL_FLOW
                    + " Æ per tick, a phial takes " + EssenceInfusionRecipe.PHIAL_COST / TYPICAL_FLOW / 20
                    + " seconds",
            "Phials made at a Wellspring are twice as strong",
            "Skyroot Buckets work too. Filling one with Liquid Quintessence costs "
                    + number(EssenceInfusionRecipe.BUCKET_COST) + " Æ",
            "Look in JEI to see every infusion and what it costs"));
    public static final Scene GENERATORS = new Scene("quintessence_generators", "Setting Liquid Quintessence into Stone",
            List.of(
            "Use a Skyroot Quintessence Bucket to place Liquid Quintessence",
            "When it flows into water, it turns to stone, just like lava",
            "Over most blocks, you get Holystone",
            "Mine it, and more takes its place. You've got a Holystone generator!",
            "If a source block touches water, it turns to Nadirite. That uses up the source",
            "Use a Skyroot Bucket to pick a source back up"));
    public static final Scene STONES = new Scene("quintessence_stones", "Choosing Which Stone You Get", List.of(
            "The block underneath decides which stone you get",
            "Over a block of enchanted gravitite, you get Celezite",
            "Over an ambrosium block, Sylicite",
            "Over ice, Icestone",
            "When it falls onto water, the water turns to stone. The block under the water decides which one"));
    public static final List<Scene> ALL = List.of(CIRCLE, GEMS, FLOW, CHARGING, INFUSION, PHIALS, GENERATORS,
            STONES);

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
