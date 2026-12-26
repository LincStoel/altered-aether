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
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

/**
 * The solar plant's files: zanite crystal glass and its pane (no Create needed), and with Create the plant itself (see
 * compat/CreateSolar). The glass textures are the user's, hand-made: never generate over them.
 */
public final class AASolarProvider extends JsonDataProvider {
    private static final String M = AlteredAether.MOD_ID + ":";
    private static final String GLASS = "zanite_crystal_glass";
    private static final String PANE = "zanite_crystal_glass_pane";
    /** Blocks mined faster with a pickaxe, for the mineable tag (see AATagProvider); all of them only with Create. */
    static final String[] PICKAXE = {"?" + M + "zanite_lens", "?" + M + "solar_receiver"};

    public AASolarProvider(PackOutput output) {
        super(output, "solar");
    }

    @Override
    protected void generate() {
        glass();
        pane();
        glassTags();
        steam();
        receiver();
        glint();
        lens();
    }

    static void language(Map<String, String> lang) {
        String block = "block." + AlteredAether.MOD_ID + ".";
        lang.put(block + GLASS, "Zanite Crystal Glass");
        lang.put(block + PANE, "Zanite Crystal Glass Pane");
        lang.put(block + "solar_receiver", "Solar Receiver");
        lang.put(block + "zanite_lens", "Zanite Lens");
        com.linc.alteredaether.compat.create.solar.SolarGoggles.language(lang);
        com.linc.alteredaether.compat.create.solar.SolarPonderText.language(lang);
        lang.put("tooltip." + AlteredAether.MOD_ID + ".zanite_lens",
                "Aims sunlight at the nearest Solar Receiver\nNeeds open sky and a clear view of it");
        lang.put("tooltip." + AlteredAether.MOD_ID + ".solar_receiver",
                "Boils water into steam with Zanite Lenses\nMerges like a fluid tank\nPipes connect at the top and bottom");
        lang.put("fluid_type." + AlteredAether.MOD_ID + ".steam", "Steam");
    }

    // -- zanite crystal glass --

    private void glass() {
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/cube_all");
        model.addProperty("render_type", "minecraft:translucent");
        JsonObject textures = new JsonObject();
        textures.addProperty("all", M + "block/" + GLASS);
        model.add("textures", textures);
        asset("models/block", AlteredAether.id(GLASS), model);
        JsonObject variants = new JsonObject();
        variants.add("", modelRef(GLASS, 0));
        JsonObject state = new JsonObject();
        state.add("variants", variants);
        asset("blockstates", AlteredAether.id(GLASS), state);
        JsonObject item = new JsonObject();
        item.addProperty("parent", M + "block/" + GLASS);
        asset("models/item", AlteredAether.id(GLASS), item);
        data("loot_table/blocks", AlteredAether.id(GLASS), silkTouchLoot(GLASS));

        JsonObject key = new JsonObject();
        key.add("Z", item("aether:zanite_gemstone"));
        data("recipe", AlteredAether.id(GLASS), shaped(GLASS, "building", key, 1, "ZZ", "ZZ"));
    }

    /** The pane, built on vanilla's glass-pane templates like the Aether's quicksoil glass pane. */
    private void pane() {
        for (String part : List.of("post", "side", "side_alt", "noside", "noside_alt")) {
            JsonObject model = new JsonObject();
            model.addProperty("parent", "minecraft:block/template_glass_pane_" + part);
            model.addProperty("render_type", "minecraft:translucent");
            JsonObject textures = new JsonObject();
            textures.addProperty("pane", M + "block/" + GLASS);
            textures.addProperty("edge", M + "block/" + PANE + "_top");
            model.add("textures", textures);
            asset("models/block", AlteredAether.id(PANE + "_" + part), model);
        }
        JsonArray multipart = new JsonArray();
        multipart.add(part(null, null, PANE + "_post", 0));
        multipart.add(part("north", "true", PANE + "_side", 0));
        multipart.add(part("east", "true", PANE + "_side", 90));
        multipart.add(part("south", "true", PANE + "_side_alt", 0));
        multipart.add(part("west", "true", PANE + "_side_alt", 90));
        multipart.add(part("north", "false", PANE + "_noside", 0));
        multipart.add(part("east", "false", PANE + "_noside_alt", 0));
        multipart.add(part("south", "false", PANE + "_noside_alt", 90));
        multipart.add(part("west", "false", PANE + "_noside", 270));
        JsonObject state = new JsonObject();
        state.add("multipart", multipart);
        asset("blockstates", AlteredAether.id(PANE), state);

        JsonObject item = new JsonObject();
        item.addProperty("parent", "minecraft:item/generated");
        item.addProperty("render_type", "minecraft:translucent");
        JsonObject textures = new JsonObject();
        textures.addProperty("layer0", M + "block/" + GLASS);
        item.add("textures", textures);
        asset("models/item", AlteredAether.id(PANE), item);
        data("loot_table/blocks", AlteredAether.id(PANE), silkTouchLoot(PANE));

        JsonObject key = new JsonObject();
        key.add("G", item(M + GLASS));
        data("recipe", AlteredAether.id(PANE), shaped(PANE, "misc", key, 16, "GGG", "GGG"));
    }

    private void glassTags() {
        tag("block", ResourceLocation.fromNamespaceAndPath("c", "glass_blocks"), M + GLASS);
        tag("item", ResourceLocation.fromNamespaceAndPath("c", "glass_blocks"), M + GLASS);
        tag("block", ResourceLocation.fromNamespaceAndPath("c", "glass_panes"), M + PANE);
        tag("item", ResourceLocation.fromNamespaceAndPath("c", "glass_panes"), M + PANE);
        tag("block", ResourceLocation.withDefaultNamespace("impermeable"), M + GLASS);
    }

    // -- with Create --

    /**
     * The solar receiver (Linc's model), a model for each place a block can have in a receiver,
     * as Create's tanks have: the 2 px bottom (top) plate in the bottom (top) layer, the core, and on each face that's
     * the receiver's outside, that face's heat-exchanger tubes from Linc's model (a corner post on either of its faces).
     * Tubes and core run the full height where no plate stops them, and the core fills out to every covered side, so a
     * wide wall reads as one even row of tubes over the glowing core. Every face's uv follows its place in the block,
     * so the textures tile across blocks; a tube's face takes the tube texture's 3 px (u 0-3) or 4 px (u 4-8) stripe.
     * Each place has a lit twin for glow 1-3 (lenses focused on it in sunlight): its tubes take the lit texture, drawn
     * full-bright.
     */
    private void receiver() {
        JsonObject variants = new JsonObject();
        for (int mask = 0; mask < 64; mask++) {
            boolean bottom = (mask & 1) != 0, top = (mask & 2) != 0, north = (mask & 4) != 0, south = (mask & 8) != 0,
                    east = (mask & 16) != 0, west = (mask & 32) != 0;
            String name = "solar_receiver/" + (bottom ? "b" : "") + (top ? "t" : "") + "_" + (north ? "n" : "")
                    + (south ? "s" : "") + (east ? "e" : "") + (west ? "w" : "");
            asset("models/block", AlteredAether.id(name), receiverModel(bottom, top, north, south, east, west, false));
            asset("models/block", AlteredAether.id(name + "_lit"),
                    receiverModel(bottom, top, north, south, east, west, true));
            for (int glow = 0; glow <= 3; glow++) {
                JsonObject ref = new JsonObject();
                ref.addProperty("model", M + "block/" + name + (glow > 0 ? "_lit" : ""));
                variants.add("bottom=" + bottom + ",east=" + east + ",glow=" + glow + ",north=" + north + ",south="
                        + south + ",top=" + top + ",west=" + west, ref);
            }
        }
        JsonObject state = new JsonObject();
        state.add("variants", variants);
        asset("blockstates", AlteredAether.id("solar_receiver"), state);
        JsonObject item = new JsonObject();
        item.addProperty("parent", M + "block/solar_receiver/bt_nsew");
        asset("models/item", AlteredAether.id("solar_receiver"), item);
        data("loot_table/blocks", AlteredAether.id("solar_receiver"), blockLoot("solar_receiver"), "create");

        JsonObject key = new JsonObject();
        key.add("H", item("aether:holystone"));
        key.add("P", item(M + PANE));
        key.add("F", item("create:fluid_pipe"));
        data("recipe", AlteredAether.id("solar_receiver"),
                shaped("solar_receiver", "misc", key, 1, "HHH", "PPP", "FHF"), "create");
    }

    /** Linc's tubes, x0, z0, x1, z1, and the sides they stand on (a corner post on two). */
    private static final int[][] TUBES = {
            {1, 1, 4, 4}, {12, 1, 15, 4}, {1, 12, 4, 15}, {12, 12, 15, 15},
            {6, 1, 10, 4}, {6, 12, 10, 15}, {1, 6, 4, 10}, {12, 6, 15, 10}};
    private static final String[][] TUBE_SIDES = {
            {"north", "west"}, {"north", "east"}, {"south", "west"}, {"south", "east"},
            {"north"}, {"south"}, {"west"}, {"east"}};

    private static JsonObject receiverModel(boolean bottom, boolean top, boolean north, boolean south, boolean east,
                                            boolean west, boolean lit) {
        java.util.Map<String, Boolean> out = java.util.Map.of("north", north, "south", south, "east", east, "west", west);
        double y0 = bottom ? 2 : 0;
        double y1 = top ? 14 : 16;
        JsonArray elements = new JsonArray();
        if (bottom) {
            elements.add(plate(0, 2, "down"));
        }
        if (top) {
            elements.add(plate(14, 16, "up"));
        }
        // the core, out to every side another block covers
        double[] from = {west ? 2 : 0, y0, north ? 2 : 0};
        double[] to = {east ? 14 : 16, y1, south ? 14 : 16};
        JsonObject coreFaces = new JsonObject();
        for (String side : List.of("north", "south", "east", "west")) {
            coreFaces.add(side, face("#core", worldUv(side, from, to), out.get(side) ? null : side));
        }
        if (!bottom) {
            coreFaces.add("down", face("#core", worldUv("down", from, to), "down"));
        }
        if (!top) {
            coreFaces.add("up", face("#core", worldUv("up", from, to), "up"));
        }
        elements.add(element(from, to, coreFaces));
        // the tubes on the outside faces
        for (int t = 0; t < TUBES.length; t++) {
            boolean shown = false;
            for (String side : TUBE_SIDES[t]) {
                shown |= out.get(side);
            }
            if (!shown) {
                continue;
            }
            int[] tube = TUBES[t];
            double[] tf = {tube[0], y0, tube[1]};
            double[] tt = {tube[2], y1, tube[3]};
            JsonObject faces = new JsonObject();
            for (String side : List.of("north", "south", "east", "west")) {
                double width = side.equals("north") || side.equals("south") ? tt[0] - tf[0] : tt[2] - tf[2];
                double u0 = width < 4 ? 0 : 4;
                double[] uv = worldUv(side, tf, tt);
                faces.add(side, face("#tube", new double[]{u0, uv[1], u0 + width, uv[3]}, null));
            }
            if (!bottom) {
                faces.add("down", face("#tube", new double[]{0, 0, tt[0] - tf[0], tt[2] - tf[2]}, "down"));
            }
            if (!top) {
                faces.add("up", face("#tube", new double[]{0, 0, tt[0] - tf[0], tt[2] - tf[2]}, "up"));
            }
            JsonObject element = element(tf, tt, faces);
            if (lit) {
                JsonObject bright = new JsonObject();
                bright.addProperty("block_light", 15);
                bright.addProperty("sky_light", 15);
                element.add("neoforge_data", bright);
                element.addProperty("shade", false);
            }
            elements.add(element);
        }
        dropBuried(elements);
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("render_type", "minecraft:cutout");
        JsonObject textures = new JsonObject();
        textures.addProperty("tube", M + "block/solar_receiver_tube" + (lit ? "_lit" : ""));
        textures.addProperty("core", M + "block/solar_receiver_core");
        // the rim only on the receiver's outside edges; a down face's texture has south at its top
        textures.addProperty("plate_up", M + "block/" + plateTexture(north, south, east, west));
        textures.addProperty("plate_down", M + "block/" + plateTexture(south, north, east, west));
        textures.addProperty("plate_side", M + "block/solar_receiver_plate_side");
        textures.addProperty("particle", M + "block/" + plateTexture(true, true, true, true));
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /** The plate face with a rim on the given edges of the texture: top, bottom, right and left. */
    private static String plateTexture(boolean top, boolean bottom, boolean right, boolean left) {
        String sides = (top ? "n" : "") + (bottom ? "s" : "") + (right ? "e" : "") + (left ? "w" : "");
        return "solar_receiver_plate/" + (sides.isEmpty() ? "open" : sides);
    }

    /** A full 16 x 16 plate from {@code y0} to {@code y1}, its outer face toward {@code end}; its sides cull on cover. */
    private static JsonObject plate(double y0, double y1, String end) {
        double[] from = {0, y0, 0};
        double[] to = {16, y1, 16};
        JsonObject faces = new JsonObject();
        for (String side : List.of("north", "south", "east", "west")) {
            faces.add(side, face("#plate_side", worldUv(side, from, to), side));
        }
        faces.add("up", face("#plate_up", worldUv("up", from, to), end.equals("up") ? "up" : null));
        faces.add("down", face("#plate_down", worldUv("down", from, to), end.equals("down") ? "down" : null));
        return element(from, to, faces);
    }

    /** The uv a face takes from its place in the block (as vanilla's default), so a texture tiles from block to block. */
    private static double[] worldUv(String side, double[] from, double[] to) {
        return switch (side) {
            case "north" -> new double[]{16 - to[0], 16 - to[1], 16 - from[0], 16 - from[1]};
            case "south" -> new double[]{from[0], 16 - to[1], to[0], 16 - from[1]};
            case "west" -> new double[]{from[2], 16 - to[1], to[2], 16 - from[1]};
            case "east" -> new double[]{16 - to[2], 16 - to[1], 16 - from[2], 16 - from[1]};
            case "up" -> new double[]{from[0], from[2], to[0], to[2]};
            default -> new double[]{from[0], 16 - to[2], to[0], 16 - from[2]};
        };
    }

    private static JsonObject face(String texture, double[] uv, String cullface) {
        JsonObject face = new JsonObject();
        face.addProperty("texture", texture);
        JsonArray uvs = new JsonArray();
        for (double v : uv) {
            uvs.add(v);
        }
        face.add("uv", uvs);
        if (cullface != null) {
            face.addProperty("cullface", cullface);
        }
        return face;
    }

    private static JsonObject element(double[] from, double[] to, JsonObject faces) {
        JsonObject json = new JsonObject();
        JsonArray f = new JsonArray();
        JsonArray t = new JsonArray();
        for (int i = 0; i < 3; i++) {
            f.add(from[i]);
            t.add(to[i]);
        }
        json.add("from", f);
        json.add("to", t);
        json.add("faces", faces);
        return json;
    }

    /**
     * The zanite lens (PLACEHOLDER look), in three models: the block is only its fixed base (a smoothed holystone plate
     * and a short post), the frame smoothed holystone too;
     * the frame (a flat-bottomed U turning on the post) and the lens (a rectangle of zanite crystal glass tilting on
     * the frame's gravitite pivots, 8 px up) are partials that {@link
     * com.linc.alteredaether.compat.create.solar.ZaniteLensVisual} turns to aim. The item shows all three, lens flat.
     */
    private static JsonObject lensModel(JsonArray elements, String renderType) {
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("render_type", "minecraft:" + renderType);
        JsonObject textures = new JsonObject();
        textures.addProperty("base", M + "block/zanite_lens_base");
        textures.addProperty("frame", M + "block/zanite_lens_frame");
        textures.addProperty("pivot", "aether:block/construction/enchanted_gravitite");
        textures.addProperty("lens", M + "block/zanite_lens_glass");
        textures.addProperty("particle", M + "block/zanite_lens_base");
        model.add("textures", textures);
        model.add("elements", elements);
        return model;
    }

    /** The receiver's glints twinkle through the essence notes' four sprites, tinted. */
    private void glint() {
        JsonArray textures = new JsonArray();
        for (int i = 0; i < 4; i++) {
            textures.add(M + "essence_note_" + i);
        }
        JsonObject json = new JsonObject();
        json.add("textures", textures);
        asset("particles", AlteredAether.id("solar_glint"), json);
    }

    private void lens() {
        JsonArray base = new JsonArray();
        base.add(box(new double[]{2, 0, 2}, new double[]{14, 1, 14}, "#base"));
        base.add(box(new double[]{6, 1, 6}, new double[]{10, 2, 10}, "#base"));
        JsonArray frame = new JsonArray();
        double[] barFace = {0, 0, 14, 4}, barSide = {0, 4, 14, 5}, barEnd = {0, 4, 4, 5};
        frame.add(sheetBox(new double[]{1, 2, 6}, new double[]{15, 3, 10}, "#frame", barFace, barSide, barEnd));
        double[] armTop = {6, 5, 8, 9}, armNarrow = {4, 5, 6, 12}, armBroad = {0, 5, 4, 12};
        frame.add(sheetBox(new double[]{1, 3, 6}, new double[]{3, 10, 10}, "#frame", armTop, armNarrow, armBroad));
        frame.add(sheetBox(new double[]{13, 3, 6}, new double[]{15, 10, 10}, "#frame", armTop, armNarrow, armBroad));
        frame.add(box(new double[]{0, 7, 7}, new double[]{1, 9, 9}, "#pivot"));
        frame.add(box(new double[]{15, 7, 7}, new double[]{16, 9, 9}, "#pivot"));
        JsonArray glass = new JsonArray();
        double[] pane = {3, 3, 13, 13}, paneEdge = {3, 3, 13, 4};
        glass.add(sheetBox(new double[]{3, 7.5, 3}, new double[]{13, 8.5, 13}, "#lens", pane, paneEdge, paneEdge));
        // each on its own, as the frame turns on the base
        dropBuried(base);
        dropBuried(frame);
        JsonArray all = new JsonArray();
        all.addAll(base);
        all.addAll(frame);
        all.addAll(glass);
        asset("models/block", AlteredAether.id("zanite_lens"), lensModel(base, "cutout"));
        asset("models/block", AlteredAether.id("zanite_lens/frame"), lensModel(frame, "cutout"));
        asset("models/block", AlteredAether.id("zanite_lens/glass"), lensModel(glass, "translucent"));
        asset("models/item", AlteredAether.id("zanite_lens"), lensModel(all, "translucent"));
        JsonObject variants = new JsonObject();
        variants.add("", modelRef("zanite_lens", 0));
        JsonObject state = new JsonObject();
        state.add("variants", variants);
        asset("blockstates", AlteredAether.id("zanite_lens"), state);
        data("loot_table/blocks", AlteredAether.id("zanite_lens"), blockLoot("zanite_lens"), "create");

        JsonObject key = new JsonObject();
        key.add("G", item(M + "enchanted_gravitite_nugget"));
        key.add("P", item(M + PANE));
        key.add("S", item("create:shaft"));
        key.add("H", item("aether:holystone"));
        data("recipe", AlteredAether.id("zanite_lens"), shaped("zanite_lens", "misc", key, 2, "GPG", " S ", "HHH"), "create");
    }

    /** A box taking its faces from places on a part sheet: up and down, north and south, west and east. */
    private static JsonObject sheetBox(double[] from, double[] to, String texture, double[] upDown,
                                       double[] northSouth, double[] westEast) {
        JsonObject faces = new JsonObject();
        for (String side : List.of("down", "up", "north", "south", "west", "east")) {
            faces.add(side, face(texture, switch (side) {
                case "down", "up" -> upDown;
                case "north", "south" -> northSouth;
                default -> westEast;
            }, null));
        }
        return element(from, to, faces);
    }

    /** A box with every face drawn with {@code texture}, each face's uv its own extent. */
    private static JsonObject box(double[] from, double[] to, String texture) {
        JsonObject json = new JsonObject();
        JsonArray f = new JsonArray();
        JsonArray t = new JsonArray();
        for (int i = 0; i < 3; i++) {
            f.add(from[i]);
            t.add(to[i]);
        }
        json.add("from", f);
        json.add("to", t);
        JsonObject faces = new JsonObject();
        for (String side : List.of("down", "up", "north", "south", "west", "east")) {
            double[] uv = switch (side) {
                case "down", "up" -> new double[]{from[0], from[2], to[0], to[2]};
                case "north", "south" -> new double[]{from[0], 16 - to[1], to[0], 16 - from[1]};
                default -> new double[]{from[2], 16 - to[1], to[2], 16 - from[1]};
            };
            JsonArray uvs = new JsonArray();
            for (double v : uv) {
                uvs.add(Math.max(0, Math.min(16, v)));
            }
            JsonObject face = new JsonObject();
            face.addProperty("texture", texture);
            face.add("uv", uvs);
            faces.add(side, face);
        }
        json.add("faces", faces);
        return json;
    }

    /** Steam joins the common steam tag, so other mods' steam runs a boiler too and theirs can use ours. */
    private void steam() {
        JsonObject json = new JsonObject();
        json.addProperty("replace", false);
        JsonArray values = new JsonArray();
        for (String fluid : List.of("steam", "flowing_steam")) {
            JsonObject optional = new JsonObject();
            optional.addProperty("id", M + fluid);
            optional.addProperty("required", false);
            values.add(optional);
        }
        json.add("values", values);
        data("tags/fluid", ResourceLocation.fromNamespaceAndPath("c", "steam"), json);
    }

    // -- JSON helpers --

    /** Drops itself, unless blown up. */
    private static JsonObject blockLoot(String block) {
        JsonObject entry = new JsonObject();
        entry.addProperty("type", "minecraft:item");
        entry.addProperty("name", M + block);
        JsonArray entries = new JsonArray();
        entries.add(entry);
        JsonObject condition = new JsonObject();
        condition.addProperty("condition", "minecraft:survives_explosion");
        JsonArray conditions = new JsonArray();
        conditions.add(condition);
        JsonObject pool = new JsonObject();
        pool.addProperty("rolls", 1);
        pool.add("conditions", conditions);
        pool.add("entries", entries);
        JsonArray pools = new JsonArray();
        pools.add(pool);
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:block");
        json.add("pools", pools);
        json.addProperty("random_sequence", M + "blocks/" + block);
        return json;
    }

    private void tag(String registry, ResourceLocation id, String... entries) {
        JsonObject json = new JsonObject();
        json.addProperty("replace", false);
        JsonArray values = new JsonArray();
        for (String entry : entries) {
            values.add(entry);
        }
        json.add("values", values);
        data("tags/" + registry, id, json);
    }

    private static JsonObject part(String side, String value, String model, int y) {
        JsonObject json = new JsonObject();
        json.add("apply", modelRef(model, y));
        if (side != null) {
            JsonObject when = new JsonObject();
            when.addProperty(side, value);
            json.add("when", when);
        }
        return json;
    }

    private static JsonObject modelRef(String model, int y) {
        JsonObject json = new JsonObject();
        json.addProperty("model", M + "block/" + model);
        if (y != 0) {
            json.addProperty("y", y);
        }
        return json;
    }

    /** Drops only to silk touch, like vanilla glass. */
    private static JsonObject silkTouchLoot(String block) {
        JsonObject enchantment = new JsonObject();
        enchantment.addProperty("enchantments", "minecraft:silk_touch");
        JsonObject levels = new JsonObject();
        levels.addProperty("min", 1);
        enchantment.add("levels", levels);
        JsonArray enchantments = new JsonArray();
        enchantments.add(enchantment);
        JsonObject predicates = new JsonObject();
        predicates.add("minecraft:enchantments", enchantments);
        JsonObject predicate = new JsonObject();
        predicate.add("predicates", predicates);
        JsonObject condition = new JsonObject();
        condition.addProperty("condition", "minecraft:match_tool");
        condition.add("predicate", predicate);
        JsonArray conditions = new JsonArray();
        conditions.add(condition);
        JsonObject entry = new JsonObject();
        entry.addProperty("type", "minecraft:item");
        entry.addProperty("name", M + block);
        JsonArray entries = new JsonArray();
        entries.add(entry);
        JsonObject pool = new JsonObject();
        pool.addProperty("rolls", 1);
        pool.addProperty("bonus_rolls", 0);
        pool.add("conditions", conditions);
        pool.add("entries", entries);
        JsonArray pools = new JsonArray();
        pools.add(pool);
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:block");
        json.add("pools", pools);
        json.addProperty("random_sequence", M + "blocks/" + block);
        return json;
    }

    private static JsonObject shaped(String name, String category, JsonObject key, int count, String... pattern) {
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:crafting_shaped");
        json.addProperty("category", category);
        json.add("key", key);
        JsonArray rows = new JsonArray();
        for (String row : pattern) {
            rows.add(row);
        }
        json.add("pattern", rows);
        JsonObject result = new JsonObject();
        result.addProperty("id", M + name);
        result.addProperty("count", count);
        json.add("result", result);
        return json;
    }

    private static JsonObject item(String id) {
        JsonObject json = new JsonObject();
        json.addProperty("item", id);
        return json;
    }
}
