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
package com.linc.alteredaether.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.electric.AetherJarBlock;
import com.linc.alteredaether.electric.WheelPonderText;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Tempest Peaks electricity's files (see electric/ and compat/CreateElectric): models and blockstates, drops,
 * recipes, tags, the electrocution damage type, and its language lines (see {@link #language}). The models are
 * PLACEHOLDERS built from the Aether's aerogel and skyroot and the vanilla lightning rod, with the few new textures from
 * tools/textures/electricity.py. The wheel's files carry a Create condition, since the wheel exists only with Create.
 */
public final class AAElectricProvider extends JsonDataProvider {
    private static final String M = AlteredAether.MOD_ID + ":";
    private static final String AEROGEL = "aether:block/construction/aerogel";
    private static final String PLANKS = "aether:block/construction/skyroot_planks";
    private static final String LOG = "aether:block/natural/skyroot_log";
    private static final String LOG_TOP = "aether:block/natural/skyroot_log_top";
    private static final String ROD = "minecraft:block/lightning_rod";
    /** Blocks mined faster with a pickaxe, for the mineable tag (see AATagProvider); the wheel only with Create. */
    static final String[] PICKAXE = {M + "squall_insulator", M + "squall_generator", "?" + M + "aerogel_wheel"};
    /** The facings a bowl (insulator, generator) can take, and the blockstate rotation that turns its open top there. */
    private static final Map<String, int[]> FACINGS = new LinkedHashMap<>();

    static {
        FACINGS.put("up", new int[]{0, 0});
        FACINGS.put("down", new int[]{180, 0});
        FACINGS.put("north", new int[]{90, 0});
        FACINGS.put("east", new int[]{90, 90});
        FACINGS.put("south", new int[]{90, 180});
        FACINGS.put("west", new int[]{90, 270});
    }

    public AAElectricProvider(PackOutput output) {
        super(output, "electricity");
    }

    @Override
    protected void generate() {
        jar();
        bowls();
        stormAercloud();
        staticBoots();
        wheel();
        flashBlasting();
        tags();
        JsonObject damage = new JsonObject();
        damage.addProperty("exhaustion", 0.1);
        damage.addProperty("message_id", AlteredAether.MOD_ID + "_electrocution");
        damage.addProperty("scaling", "never");
        data("damage_type", AlteredAether.id("electrocution"), damage);
    }

    static void language(Map<String, String> lang) {
        String block = "block." + AlteredAether.MOD_ID + ".";
        String tip = "tooltip." + AlteredAether.MOD_ID + ".";
        String jade = "jade." + AlteredAether.MOD_ID + ".";
        lang.put(block + "aether_jar", "Aether Jar");
        lang.put(block + "creative_aether_jar", "Creative Aether Jar");
        lang.put(tip + "creative_aether_jar", "Endless Æ out of its top");
        lang.put(jade + "creative_energy", "Charge: endless");
        lang.put(block + "squall_insulator", "Squall Insulator");
        lang.put(block + "squall_generator", "Squall Generator");
        lang.put(block + "storm_aercloud", "Storm Aercloud");
        lang.put(block + "aerogel_wheel", "Aerogel Wheel");
        lang.put("item." + AlteredAether.MOD_ID + ".static_boots", "Static Boots");
        lang.put(tip + "energy", "%s / %s Æ");
        lang.put(tip + "squall_insulator", "Catch a squall: let its lightning strike the bowl, or wear it down and use this on it");
        lang.put(tip + "squall_generator", "Burns ambrosium or takes Æ; shocks what it faces, and charges a jar through a lightning rod on its top");
        lang.put(tip + "static_boots", "Grounded: resists knockback, sinks faster, jumps no higher than plain");
        lang.put(tip + "aerogel_wheel", "Spun by two charged Aether Jars through lightning rods on their tops, two blocks either side");
        lang.put("death.attack." + AlteredAether.MOD_ID + "_electrocution", "%1$s was electrocuted");
        lang.put("death.attack." + AlteredAether.MOD_ID + "_electrocution.player",
                "%1$s was electrocuted while fighting %2$s");
        lang.put(jade + "energy", "Charge: %s / %s Æ");
        lang.put(jade + "live_copper", "Electrifying %s copper blocks");
        lang.put(jade + "generator.fuel", "Ambrosium: %s s left");
        lang.put(jade + "generator.superheated", "Superheated: %s s left");
        lang.put(jade + "generator.idle", "Needs ambrosium or Æ");
        lang.put(jade + "wheel.incomplete", "Needs a lightning rod two blocks out on each side, on top of an Aether Jar");
        lang.put(jade + "wheel.drained", "A jar is out of charge");
        lang.put("jei." + AlteredAether.MOD_ID + ".flash_blasting", "Flash Blasting");
        lang.put("message." + AlteredAether.MOD_ID + ".squall_caught", "The squall is caught in the bowl");
        WheelPonderText.language(lang);
    }

    /**
     * The jar: aerogel, a skyroot stopper, the lightning rod's copper down its middle, and copper foil round its lower
     * half, as on a real Leyden jar, glowing brighter (at full brightness) the fuller the jar is. The rod is thin
     * inside; the tip through the stopper is a lightning rod's 2x2, so a rod set on top meets it flush.
     */
    private void jar() {
        String[] singles = new String[5];
        String[] foils = new String[5];
        for (int charge = 0; charge <= 4; charge++) {
            asset("models/block", AlteredAether.id("aether_jar_" + charge),
                    jarModel(M + "block/aether_jar_foil_" + charge, charge > 0));
            singles[charge] = "aether_jar_" + charge;
            foils[charge] = largeFoils(String.valueOf(charge), M + "block/aether_jar_foil_" + charge, charge > 0);
        }
        largeJarParts();
        asset("blockstates", AlteredAether.id("aether_jar"), jarStates(singles, foils));
        itemFromBlock("aether_jar", "aether_jar_0");
        // the creative jar: the same, its band purple and always lit; it is always at charge 4
        asset("models/block", AlteredAether.id("creative_aether_jar"), jarModel(M + "block/creative_aether_jar_foil", true));
        String creativeFoil = largeFoils("creative", M + "block/creative_aether_jar_foil", true);
        String[] creativeSingles = new String[5];
        String[] creativeFoils = new String[5];
        for (int charge = 0; charge <= 4; charge++) {
            creativeSingles[charge] = "creative_aether_jar";
            creativeFoils[charge] = creativeFoil;
        }
        asset("blockstates", AlteredAether.id("creative_aether_jar"), jarStates(creativeSingles, creativeFoils));
        itemFromBlock("creative_aether_jar", "creative_aether_jar");
        // a broken jar keeps its charge
        JsonObject copy = new JsonObject();
        copy.addProperty("function", "minecraft:copy_components");
        copy.addProperty("source", "block_entity");
        copy.add("include", strings(M + "stored_energy"));
        blockLoot("aether_jar", copy);
        JsonObject key = new JsonObject();
        key.add("A", item("aether:aerogel"));
        key.add("S", item("aether:skyroot_slab"));
        key.add("L", item("minecraft:lightning_rod"));
        shaped("aether_jar", "redstone", key, 1, " S ", "ALA", "AAA");
    }

    /** A jar's model, its foil band drawn with {@code foilTexture}, full bright if {@code lit}. */
    // -- the large jar --
    // Jars merged into a large jar (see JarMultiblock) are drawn in pieces, each block choosing its own from its place
    // in the jar: walls on its outer sides, lid tiles on the top layer, base tiles on the bottom, foil round every layer
    // but the top, and under a lightning rod a neck and stopper with the copper running down the column. All pieces are
    // in the upright model's frame (north -z, east +x, south +z, west -x) and turned with the jar like the single model.

    /** The model's sides, in the order of AetherJarBlock.WALLS, and the two sides at each one's ends (low, high). */
    private static final String[] SIDES = {"north", "east", "south", "west"};
    private static final String[][] ENDS = {{"west", "east"}, {"north", "south"}, {"west", "east"}, {"north", "south"}};
    /** Lid and base tiles: the middle, four edges and four corners, with the walls that must be open for each. */
    private static final String[][] TILES = {{}, {"north"}, {"east"}, {"south"}, {"west"},
            {"north", "east"}, {"south", "east"}, {"south", "west"}, {"north", "west"}};
    private static final String LARGE = "aether_jar/large/";

    /** The glass, lid, base and rod pieces every large jar shares. */
    private void largeJarParts() {
        double in = AetherJarBlock.INSET, lid = AetherJarBlock.LID;
        for (int side = 0; side < 4; side++) {
            for (int ends = 0; ends < 4; ends++) {
                for (boolean top : new boolean[]{false, true}) {
                    JsonArray elements = new JsonArray();
                    elements.add(wallPlane(side, (ends & 1) != 0, (ends & 2) != 0, 0, top ? lid : 16, in, "#glass", null, false));
                    asset("models/block", AlteredAether.id(LARGE + "wall_" + SIDES[side] + "_" + ends + (top ? "_top" : "")),
                            largeModel(elements));
                }
            }
        }
        for (int tile = 0; tile < TILES.length; tile++) {
            for (boolean up : new boolean[]{true, false}) {
                double[] box = tileBox(tile, in);
                double y = up ? lid : 0;
                JsonObject element = new JsonObject();
                element.add("from", numbers(box[0], y, box[1]));
                element.add("to", numbers(box[2], y, box[3]));
                JsonObject faces = new JsonObject();
                for (String face : new String[]{"up", "down"}) {
                    JsonObject f = new JsonObject();
                    f.addProperty("texture", "#glass");
                    f.add("uv", numbers(box[0], box[1], box[2], box[3]));
                    faces.add(face, f);
                }
                element.add("faces", faces);
                JsonArray elements = new JsonArray();
                elements.add(element);
                asset("models/block", AlteredAether.id(LARGE + (up ? "lid_" : "base_") + tile), largeModel(elements));
            }
        }
        // the copper down a column under a rod; its foot is a pixel up in the bottom layer, as in the single jar
        for (boolean bottom : new boolean[]{false, true}) {
            JsonArray rod = new JsonArray();
            rod.add(element(new double[]{7.5, bottom ? 1 : 0, 7.5}, new double[]{8.5, 16, 8.5}, "#rod",
                    new double[]{0, 4, 2, 16}));
            asset("models/block", AlteredAether.id(LARGE + "rod" + (bottom ? "_bottom" : "")), largeModel(rod));
            // the top layer under a rod: the copper up through the lid, its tip a lightning rod's 2x2 to meet the rod
            JsonArray top = new JsonArray();
            top.add(element(new double[]{7.5, bottom ? 1 : 0, 7.5}, new double[]{8.5, lid, 8.5}, "#rod",
                    new double[]{0, 4, 2, 16}));
            JsonObject tip = element(new double[]{7, lid, 7}, new double[]{9, 16, 9}, "#rod", new double[]{0, 4, 2, 8});
            for (String end : new String[]{"up", "down"}) {
                tip.getAsJsonObject("faces").getAsJsonObject(end).add("uv", numbers(0, 4, 2, 6));
            }
            top.add(tip);
            asset("models/block", AlteredAether.id(LARGE + "rod_top" + (bottom ? "_bottom" : "")), largeModel(top));
        }
        // a jar one block wide always has the single jar's neck and stopper on its top block (a wider jar's is drawn
        // by AetherJarRenderer, as wide as the jar)
        JsonArray neck = new JsonArray();
        neck.add(element(new double[]{6, lid, 6}, new double[]{10, 13, 10}, "#glass", null));
        neck.add(element(new double[]{5, 13, 5}, new double[]{11, 15, 11}, "#stopper", null));
        asset("models/block", AlteredAether.id(LARGE + "column_top"), largeModel(neck));
    }

    /**
     * The foil pieces for one band texture: full height round every layer but the top, and the single jar's low band
     * round a large jar only one block deep. Returns the models' name prefix.
     */
    private String largeFoils(String name, String texture, boolean lit) {
        double at = AetherJarBlock.INSET - 0.25;
        String prefix = LARGE + "foil_" + name + "_";
        for (int side = 0; side < 4; side++) {
            for (int ends = 0; ends < 4; ends++) {
                for (boolean band : new boolean[]{false, true}) {
                    JsonArray elements = new JsonArray();
                    elements.add(wallPlane(side, (ends & 1) != 0, (ends & 2) != 0, band ? 0.25 : 0, band ? 6 : 16, at,
                            "#foil", band ? new double[]{10, 15.75} : new double[]{1, 15}, lit));
                    JsonObject model = largeModel(elements);
                    model.getAsJsonObject("textures").addProperty("foil", texture);
                    asset("models/block", AlteredAether.id(prefix + SIDES[side] + "_" + ends + (band ? "_band" : "")), model);
                }
            }
        }
        return prefix;
    }

    /**
     * One side's wall: a plane {@code at} pixels in from the block's edge, from y {@code y0} to {@code y1}, drawn both
     * ways so the far walls show through the near ones. An end on the jar's outside stops at the corner; one inside
     * runs on to the block's edge. {@code rows} squeezes the texture into those rows and its middle columns (for the
     * foil, so its shaded edges don't stripe a long wall), else the face's own extent is used.
     */
    private static JsonObject wallPlane(int side, boolean lowOut, boolean highOut, double y0, double y1, double at,
                                        String texture, double[] rows, boolean lit) {
        double lo = lowOut ? at : 0, hi = highOut ? 16 - at : 16;
        double plane = side == 0 || side == 3 ? at : 16 - at;
        boolean alongX = side == 0 || side == 2;
        double[] from = alongX ? new double[]{lo, y0, plane} : new double[]{plane, y0, lo};
        double[] to = alongX ? new double[]{hi, y1, plane} : new double[]{plane, y1, hi};
        double[] uv = rows == null ? new double[]{lo, 16 - y1, hi, 16 - y0}
                : new double[]{2 + lo * 12 / 16, rows[0], 2 + hi * 12 / 16, rows[1]};
        JsonObject element = new JsonObject();
        element.add("from", numbers(from));
        element.add("to", numbers(to));
        JsonObject faces = new JsonObject();
        String[] both = alongX ? new String[]{"north", "south"} : new String[]{"west", "east"};
        for (String face : both) {
            JsonObject f = new JsonObject();
            f.addProperty("texture", texture);
            f.add("uv", numbers(uv));
            faces.add(face, f);
        }
        element.add("faces", faces);
        if (lit) {
            JsonObject bright = new JsonObject();
            bright.addProperty("block_light", 15);
            bright.addProperty("sky_light", 15);
            element.add("neoforge_data", bright);
        }
        return element;
    }

    /** A lid or base tile's x0, z0, x1, z1: the middle, or the strip or corner out to an open side. */
    private static double[] tileBox(int tile, double in) {
        double x0 = in, z0 = in, x1 = 16 - in, z1 = 16 - in;
        for (String side : TILES[tile]) {
            switch (side) {
                case "north" -> {
                    z0 = 0;
                    z1 = in;
                }
                case "south" -> {
                    z0 = 16 - in;
                    z1 = 16;
                }
                case "west" -> {
                    x0 = 0;
                    x1 = in;
                }
                default -> {
                    x0 = 16 - in;
                    x1 = 16;
                }
            }
        }
        return new double[]{x0, z0, x1, z1};
    }

    private static JsonObject largeModel(JsonArray elements) {
        Map<String, String> textures = new LinkedHashMap<>();
        textures.put("glass", AEROGEL);
        textures.put("stopper", PLANKS);
        textures.put("rod", ROD);
        textures.put("particle", AEROGEL);
        JsonObject model = elementModel(elements, textures, true);
        model.addProperty("ambientocclusion", false);
        return model;
    }

    /**
     * A jar's blockstate: the single model when the block is a jar on its own, else a large jar block's model, for
     * each facing turned like the single one. {@code singles} and {@code foils} are by charge.
     *
     * <p>Plain variants, each naming one composite model of the pieces it needs, and not a multipart: 1.21.1 builds
     * every multipart condition afresh for every state when it bakes, and with ~1,300 parts over 3,840 states that ran
     * a client out of memory.
     */
    private JsonObject jarStates(String[] singles, String[] foils) {
        JsonObject variants = new JsonObject();
        for (Map.Entry<String, int[]> facing : FACINGS.entrySet()) {
            int x = facing.getValue()[0], y = facing.getValue()[1];
            for (int charge = 0; charge <= 4; charge++) {
                for (int flags = 0; flags < 128; flags++) {
                    boolean top = (flags & 1) != 0, bottom = (flags & 2) != 0, rod = (flags & 4) != 0;
                    boolean[] walls = new boolean[4];
                    for (int i = 0; i < 4; i++) {
                        walls[i] = (flags & (8 << i)) != 0;
                    }
                    boolean single = top && bottom && walls[0] && walls[1] && walls[2] && walls[3];
                    String model = single ? singles[charge] : largeModelFor(foils[charge], top, bottom, rod, walls);
                    StringBuilder key = new StringBuilder("bottom=" + bottom + ",charge=" + charge + ",facing="
                            + facing.getKey() + ",rod=" + rod + ",top=" + top);
                    for (int i = 0; i < 4; i++) {
                        key.append(",wall_").append(SIDES[i]).append('=').append(walls[i]);
                    }
                    variants.add(key.toString(), modelRef(model, x, y));
                }
            }
        }
        JsonObject json = new JsonObject();
        json.add("variants", variants);
        return json;
    }

    private final java.util.Set<String> largeModels = new java.util.HashSet<>();

    /** The composite model of a large jar block's pieces, written the first time it is asked for; returns its name. */
    private String largeModelFor(String foil, boolean top, boolean bottom, boolean rod, boolean[] walls) {
        List<String> pieces = new java.util.ArrayList<>();
        boolean foiled = !top || bottom;
        for (int side = 0; side < 4; side++) {
            if (!walls[side]) {
                continue;
            }
            int ends = (walls[List.of(SIDES).indexOf(ENDS[side][0])] ? 1 : 0)
                    | (walls[List.of(SIDES).indexOf(ENDS[side][1])] ? 2 : 0);
            String piece = SIDES[side] + "_" + ends;
            pieces.add(LARGE + "wall_" + piece + (top ? "_top" : ""));
            if (foiled) {
                pieces.add(foil + piece + (top ? "_band" : ""));
            }
        }
        for (int tile = 0; tile < TILES.length; tile++) {
            boolean open = true;
            for (String side : TILES[tile]) {
                open &= !walls[List.of(SIDES).indexOf(side)];
            }
            if (open && top) {
                pieces.add(LARGE + "lid_" + tile);
            }
            if (open && bottom) {
                pieces.add(LARGE + "base_" + tile);
            }
        }
        if (rod) {
            pieces.add(LARGE + (top ? "rod_top" : "rod") + (bottom ? "_bottom" : ""));
        }
        if (top && walls[0] && walls[1] && walls[2] && walls[3]) {
            pieces.add(LARGE + "column_top");
        }
        if (pieces.isEmpty()) {
            // a block deep inside a large jar shows nothing, and a composite model with no children fails to load
            String model = LARGE + "block_empty";
            if (largeModels.add(model)) {
                JsonObject json = new JsonObject();
                json.addProperty("parent", "minecraft:block/block");
                JsonObject textures = new JsonObject();
                textures.addProperty("particle", AEROGEL);
                json.add("textures", textures);
                asset("models/block", AlteredAether.id(model), json);
            }
            return model;
        }
        StringBuilder name = new StringBuilder(LARGE + "block_");
        name.append(top ? 't' : '-').append(bottom ? 'b' : '-').append(rod ? 'r' : '-');
        for (boolean wall : walls) {
            name.append(wall ? '1' : '0');
        }
        if (foiled) {
            // the foil models' prefix ends in its charge or "creative" and an underscore
            String tag = foil.substring(LARGE.length() + "foil_".length());
            name.append('_').append(tag, 0, tag.length() - 1);
        }
        String model = name.toString();
        if (largeModels.add(model)) {
            JsonObject children = new JsonObject();
            for (int i = 0; i < pieces.size(); i++) {
                JsonObject child = new JsonObject();
                child.addProperty("parent", M + "block/" + pieces.get(i));
                children.add("part" + i, child);
            }
            JsonObject json = new JsonObject();
            json.addProperty("loader", "neoforge:composite");
            json.addProperty("parent", "minecraft:block/block");
            json.addProperty("render_type", "minecraft:translucent");
            json.addProperty("ambientocclusion", false);
            JsonObject textures = new JsonObject();
            textures.addProperty("particle", AEROGEL);
            json.add("textures", textures);
            json.add("children", children);
            asset("models/block", AlteredAether.id(model), json);
        }
        return model;
    }

    private static JsonObject jarModel(String foilTexture, boolean lit) {
        JsonArray elements = new JsonArray();
        elements.add(element(new double[]{7.5, 1, 7.5}, new double[]{8.5, 13, 8.5}, "#rod", new double[]{0, 4, 2, 16}));
        JsonObject tip = element(new double[]{7, 13, 7}, new double[]{9, 16, 9}, "#rod", new double[]{0, 4, 2, 7});
        for (String end : new String[]{"up", "down"}) {
            tip.getAsJsonObject("faces").getAsJsonObject(end).add("uv", numbers(0, 4, 2, 6));
        }
        elements.add(tip);
        JsonObject foil = element(new double[]{2.75, 0.25, 2.75}, new double[]{13.25, 6, 13.25}, "#foil", null);
        foil.getAsJsonObject("faces").remove("up");
        if (lit) {
            JsonObject bright = new JsonObject();
            bright.addProperty("block_light", 15);
            bright.addProperty("sky_light", 15);
            foil.add("neoforge_data", bright);
        }
        elements.add(foil);
        elements.add(element(new double[]{3, 0, 3}, new double[]{13, 11, 13}, "#glass", null));
        elements.add(element(new double[]{4, 11, 4}, new double[]{12, 12, 12}, "#glass", null));
        elements.add(element(new double[]{6, 12, 6}, new double[]{10, 13, 10}, "#glass", null));
        elements.add(element(new double[]{5, 13, 5}, new double[]{11, 15, 11}, "#stopper", null));
        Map<String, String> textures = new LinkedHashMap<>();
        textures.put("glass", AEROGEL);
        textures.put("stopper", PLANKS);
        textures.put("rod", ROD);
        textures.put("particle", AEROGEL);
        textures.put("foil", foilTexture);
        return elementModel(elements, textures, true);
    }

    /**
     * The Squall Insulator and Generator: a bowl of aerogel on a skyroot base with a skyroot rim, its open top turned
     * the way the block faces. A lit generator crackles on the bowl's floor; the squall itself is drawn by its renderer.
     */
    private void bowls() {
        asset("models/block", AlteredAether.id("squall_insulator"), elementModel(bowl(false), bowlTextures(), true));
        asset("models/block", AlteredAether.id("squall_generator"), elementModel(bowl(false), bowlTextures(), true));
        Map<String, String> lit = bowlTextures();
        lit.put("spark", M + "block/squall_generator_spark");
        asset("models/block", AlteredAether.id("squall_generator_lit"), elementModel(bowl(true), lit, true));

        JsonObject insulator = new JsonObject();
        JsonArray generator = new JsonArray();
        FACINGS.forEach((facing, rotation) -> {
            insulator.add("facing=" + facing, modelRef("squall_insulator", rotation[0], rotation[1]));
            for (boolean on : new boolean[]{false, true}) {
                JsonObject when = new JsonObject();
                when.addProperty("facing", facing);
                when.addProperty("lit", Boolean.toString(on));
                JsonObject part = new JsonObject();
                part.add("when", when);
                part.add("apply", modelRef(on ? "squall_generator_lit" : "squall_generator", rotation[0], rotation[1]));
                generator.add(part);
            }
        });
        blockstate("squall_insulator", insulator);
        JsonObject multipart = new JsonObject();
        multipart.add("multipart", generator);
        asset("blockstates", AlteredAether.id("squall_generator"), multipart);
        itemFromBlock("squall_insulator", "squall_insulator");
        itemFromBlock("squall_generator", "squall_generator_lit");
        blockLoot("squall_insulator", null);
        blockLoot("squall_generator", null);

        JsonObject key = new JsonObject();
        key.add("S", item("aether:skyroot_slab"));
        key.add("A", item("aether:aerogel"));
        key.add("P", item("aether:skyroot_planks"));
        shaped("squall_insulator", "redstone", key, 1, "S S", "A A", "PPP");
    }

    private static Map<String, String> bowlTextures() {
        Map<String, String> textures = new LinkedHashMap<>();
        textures.put("glass", AEROGEL);
        textures.put("wood", PLANKS);
        textures.put("particle", AEROGEL);
        return textures;
    }

    private static JsonArray bowl(boolean lit) {
        JsonArray elements = new JsonArray();
        elements.add(element(new double[]{2, 0, 2}, new double[]{14, 2, 14}, "#wood", null));
        elements.add(element(new double[]{2, 2, 2}, new double[]{14, 9, 3}, "#glass", null));
        elements.add(element(new double[]{2, 2, 13}, new double[]{14, 9, 14}, "#glass", null));
        elements.add(element(new double[]{2, 2, 3}, new double[]{3, 9, 13}, "#glass", null));
        elements.add(element(new double[]{13, 2, 3}, new double[]{14, 9, 13}, "#glass", null));
        elements.add(element(new double[]{1, 9, 1}, new double[]{15, 10, 3}, "#wood", null));
        elements.add(element(new double[]{1, 9, 13}, new double[]{15, 10, 15}, "#wood", null));
        elements.add(element(new double[]{1, 9, 3}, new double[]{3, 10, 13}, "#wood", null));
        elements.add(element(new double[]{13, 9, 3}, new double[]{15, 10, 13}, "#wood", null));
        if (lit) {
            // the crackle runs over the inside of the four walls, just off the glass
            double in = 3.05, out = 12.95;
            elements.add(spark(new double[]{3, 2, in}, new double[]{13, 9, in}, "south"));
            elements.add(spark(new double[]{3, 2, out}, new double[]{13, 9, out}, "north"));
            elements.add(spark(new double[]{in, 2, 3}, new double[]{in, 9, 13}, "east"));
            elements.add(spark(new double[]{out, 2, 3}, new double[]{out, 9, 13}, "west"));
        }
        return elements;
    }

    /** One flat sheet of the generator's crackle, showing toward {@code face}. */
    private static JsonObject spark(double[] from, double[] to, String face) {
        JsonObject spark = new JsonObject();
        spark.add("from", numbers(from[0], from[1], from[2]));
        spark.add("to", numbers(to[0], to[1], to[2]));
        JsonObject faces = new JsonObject();
        JsonObject side = new JsonObject();
        side.addProperty("texture", "#spark");
        side.add("uv", numbers(3, 4, 13, 11));
        faces.add(face, side);
        spark.add("faces", faces);
        spark.addProperty("shade", false);
        return spark;
    }

    /** A cold aercloud's shape, and its drop, in storm grey; a squall drops it (see AALootProvider). */
    private void stormAercloud() {
        JsonObject model = new JsonObject();
        model.addProperty("parent", M + "block/phased_aercloud");
        JsonObject textures = new JsonObject();
        textures.addProperty("cloud", M + "block/storm_aercloud");
        textures.addProperty("particle", M + "block/storm_aercloud");
        model.add("textures", textures);
        asset("models/block", AlteredAether.id("storm_aercloud"), model);
        JsonObject variants = new JsonObject();
        variants.add("", modelRef("storm_aercloud", 0, 0));
        blockstate("storm_aercloud", variants);
        itemFromBlock("storm_aercloud", "storm_aercloud");
        blockLoot("storm_aercloud", null);
    }

    private void staticBoots() {
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:item/generated");
        JsonObject textures = new JsonObject();
        textures.addProperty("layer0", M + "item/static_boots");
        model.add("textures", textures);
        asset("models/item", AlteredAether.id("static_boots"), model);
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:crafting_shapeless");
        json.addProperty("category", "equipment");
        JsonArray ingredients = new JsonArray();
        ingredients.add(item("minecraft:leather_boots"));
        ingredients.add(item(M + "storm_aercloud"));
        json.add("ingredients", ingredients);
        json.add("result", result("static_boots", 1));
        data("recipe", AlteredAether.id("static_boots"), json);
    }

    /**
     * The Aerogel Wheel, Create only: an aerogel disc on a skyroot hub, turning on a vertical axle, as thick as Create's
     * crushing wheel (12 px) with the hub standing a pixel proud of each face. The block draws nothing itself; its
     * renderer spins this model.
     */
    private void wheel() {
        JsonArray elements = new JsonArray();
        elements.add(element(new double[]{6, 0, 6}, new double[]{10, 16, 10}, "#hub", null));
        elements.add(element(new double[]{-4, 2, -4}, new double[]{20, 14, 20}, "#glass", null));
        JsonObject diagonal = element(new double[]{-4, 2.01, -4}, new double[]{20, 13.99, 20}, "#glass", null);
        JsonObject rotation = new JsonObject();
        rotation.addProperty("angle", 45);
        rotation.addProperty("axis", "y");
        rotation.add("origin", numbers(8, 8, 8));
        diagonal.add("rotation", rotation);
        elements.add(diagonal);
        elements.add(element(new double[]{4, 1, 4}, new double[]{12, 15, 12}, "#hub", null));
        Map<String, String> textures = new LinkedHashMap<>();
        textures.put("glass", AEROGEL);
        textures.put("hub", LOG);
        textures.put("particle", LOG_TOP);
        asset("models/block", AlteredAether.id("aerogel_wheel"), elementModel(elements, textures, true));
        JsonObject variants = new JsonObject();
        variants.add("", modelRef("aerogel_wheel", 0, 0));
        blockstate("aerogel_wheel", variants);
        itemFromBlock("aerogel_wheel", "aerogel_wheel");
        JsonObject loot = blockLootJson("aerogel_wheel", null);
        data("loot_table/blocks", AlteredAether.id("aerogel_wheel"), loot, "create");
        JsonObject key = new JsonObject();
        key.add("A", item("aether:aerogel"));
        JsonObject logs = new JsonObject();
        logs.addProperty("tag", "aether:skyroot_logs");
        key.add("L", logs);
        JsonObject json = shapedJson("aerogel_wheel", "redstone", key, 1, "AAA", "ALA", "AAA");
        data("recipe", AlteredAether.id("aerogel_wheel"), json, "create");
    }

    /** The Squall Generator's own flash-blasting recipes; anything vanilla blasts it blasts too. */
    private void flashBlasting() {
        flash("sand_to_glass", "minecraft:sand", "minecraft:glass");
        flash("red_sand_to_glass", "minecraft:red_sand", "minecraft:glass");
        flash("quicksoil_to_quicksoil_glass", "aether:quicksoil", "aether:quicksoil_glass");
    }

    private void flash(String name, String input, String output) {
        JsonObject json = new JsonObject();
        json.addProperty("type", M + "flash_blasting");
        json.add("ingredient", item(input));
        JsonObject result = new JsonObject();
        result.addProperty("id", output);
        result.addProperty("count", 1);
        json.add("result", result);
        data("recipe", AlteredAether.id("flash_blasting/" + name), json);
    }

    private void tags() {
        tag("item", ResourceLocation.fromNamespaceAndPath("accessories", "shoes"), M + "static_boots");
        tag("item", AlteredAether.id("squall_generator_fuel"), "aether:ambrosium_shard", "aether:ambrosium_block");
        tag("item", AlteredAether.id("superheats_squall_generator"), M + "storm_aercloud",
                "deep_aether:sterling_aercloud");
        tag("damage_type", ResourceLocation.withDefaultNamespace("no_knockback"), M + "electrocution");
        tag("damage_type", ResourceLocation.withDefaultNamespace("bypasses_armor"), M + "electrocution");
    }

    private void tag(String registry, ResourceLocation id, String... entries) {
        JsonArray values = new JsonArray();
        for (String entry : entries) {
            String namespace = entry.replace("#", "").split(":")[0];
            if (List.of("minecraft", AlteredAether.MOD_ID, "aether").contains(namespace)) {
                values.add(entry);
            } else {
                JsonObject optional = new JsonObject();
                optional.addProperty("id", entry);
                optional.addProperty("required", false);
                values.add(optional);
            }
        }
        JsonObject json = new JsonObject();
        json.addProperty("replace", false);
        json.add("values", values);
        data("tags/" + registry, id, json);
    }

    // -- JSON helpers --

    private void blockstate(String name, JsonObject variants) {
        JsonObject json = new JsonObject();
        json.add("variants", variants);
        asset("blockstates", AlteredAether.id(name), json);
    }

    private void itemFromBlock(String item, String blockModel) {
        JsonObject model = new JsonObject();
        model.addProperty("parent", M + "block/" + blockModel);
        asset("models/item", AlteredAether.id(item), model);
    }

    private void blockLoot(String block, JsonObject function) {
        data("loot_table/blocks", AlteredAether.id(block), blockLootJson(block, function));
    }

    private static JsonObject blockLootJson(String block, JsonObject function) {
        JsonObject entry = new JsonObject();
        entry.addProperty("type", "minecraft:item");
        entry.addProperty("name", M + block);
        if (function != null) {
            JsonArray functions = new JsonArray();
            functions.add(function);
            entry.add("functions", functions);
        }
        JsonObject condition = new JsonObject();
        condition.addProperty("condition", "minecraft:survives_explosion");
        JsonObject pool = new JsonObject();
        pool.addProperty("rolls", 1);
        JsonArray conditions = new JsonArray();
        conditions.add(condition);
        pool.add("conditions", conditions);
        JsonArray entries = new JsonArray();
        entries.add(entry);
        pool.add("entries", entries);
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:block");
        JsonArray pools = new JsonArray();
        pools.add(pool);
        json.add("pools", pools);
        json.addProperty("random_sequence", M + "blocks/" + block);
        return json;
    }

    private void shaped(String name, String category, JsonObject key, int count, String... pattern) {
        data("recipe", AlteredAether.id(name), shapedJson(name, category, key, count, pattern));
    }

    private static JsonObject shapedJson(String name, String category, JsonObject key, int count, String... pattern) {
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:crafting_shaped");
        json.addProperty("category", category);
        json.add("key", key);
        json.add("pattern", strings(pattern));
        json.add("result", result(name, count));
        return json;
    }

    private static JsonObject result(String name, int count) {
        JsonObject result = new JsonObject();
        result.addProperty("id", M + name);
        result.addProperty("count", count);
        return result;
    }

    private static JsonObject item(String id) {
        JsonObject json = new JsonObject();
        json.addProperty("item", id);
        return json;
    }

    private static JsonObject modelRef(String model, int x, int y) {
        JsonObject json = new JsonObject();
        json.addProperty("model", M + "block/" + model);
        if (x != 0) {
            json.addProperty("x", x);
        }
        if (y != 0) {
            json.addProperty("y", y);
        }
        return json;
    }

    private static JsonObject elementModel(JsonArray elements, Map<String, String> textures, boolean translucent) {
        JsonObject json = new JsonObject();
        json.addProperty("parent", "minecraft:block/block");
        if (translucent) {
            json.addProperty("render_type", "minecraft:translucent");
        }
        JsonObject map = new JsonObject();
        textures.forEach(map::addProperty);
        json.add("textures", map);
        json.add("elements", elements);
        return json;
    }

    /** A box with every face drawn with {@code texture}, each face's uv its own extent (or {@code uv} for all). */
    private static JsonObject element(double[] from, double[] to, String texture, double[] uv) {
        JsonObject json = new JsonObject();
        json.add("from", numbers(from));
        json.add("to", numbers(to));
        JsonObject faces = new JsonObject();
        for (String side : new String[]{"down", "up", "north", "south", "west", "east"}) {
            JsonObject face = new JsonObject();
            face.addProperty("texture", texture);
            face.add("uv", numbers(uv != null ? uv : faceUv(side, from, to)));
            faces.add(side, face);
        }
        json.add("faces", faces);
        return json;
    }

    /** The uv a face would get automatically, clamped into the texture for boxes that spill past the block. */
    private static double[] faceUv(String side, double[] from, double[] to) {
        double[] uv = switch (side) {
            case "down", "up" -> new double[]{from[0], from[2], to[0], to[2]};
            case "north", "south" -> new double[]{from[0], 16 - to[1], to[0], 16 - from[1]};
            default -> new double[]{from[2], 16 - to[1], to[2], 16 - from[1]};
        };
        for (int i = 0; i < 4; i++) {
            uv[i] = Math.max(0, Math.min(16, uv[i]));
        }
        return uv;
    }

    private static JsonArray numbers(double... values) {
        JsonArray array = new JsonArray();
        for (double value : values) {
            array.add(value);
        }
        return array;
    }

    private static JsonArray strings(String... values) {
        JsonArray array = new JsonArray();
        for (String value : values) {
            array.add(value);
        }
        return array;
    }
}
