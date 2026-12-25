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

import java.util.Map;

/**
 * The Aether sail's files (see compat/AetherSail), all but its art, which tools/textures/aether_sail.py draws. Its data
 * loads only with Create and Sable.
 */
public final class AASailProvider extends JsonDataProvider {
    private static final String M = AlteredAether.MOD_ID + ":";
    private static final String SAIL = "aether_sail";
    private static final String[] MODS = {"create", "sable"};
    /** Blocks mined faster with an axe, for the mineable tag (see AATagProvider); only with Create and Sable. */
    static final String[] AXE = {"?" + M + SAIL};
    /** Nearly weightless on a Sable ship: a twentieth of an ordinary block. */
    private static final double MASS = 0.05;

    public AASailProvider(PackOutput output) {
        super(output, "sail");
    }

    @Override
    protected void generate() {
        models();
        blockstate();
        JsonObject item = new JsonObject();
        item.addProperty("parent", "minecraft:item/generated");
        JsonObject layers = new JsonObject();
        layers.addProperty("layer0", M + "item/" + SAIL);
        item.add("textures", layers);
        asset("models/item", AlteredAether.id(SAIL), item);
        data("loot_table/blocks", AlteredAether.id(SAIL), loot(), MODS);
        recipe();
        sable();
        mote();
    }

    static void language(Map<String, String> lang) {
        lang.put("block." + AlteredAether.MOD_ID + "." + SAIL, "Aether Sail");
        lang.put("tooltip." + AlteredAether.MOD_ID + "." + SAIL, "Pushes a ship the way its cloudy side faces\n"
                + "Needs at least %s joined sails\nRedstone stops it");
        lang.put("subtitles." + AlteredAether.MOD_ID + ".block.aether_sail.shimmer", "Aether sail shimmers");
        com.linc.alteredaether.compat.sail.SailPonderText.language(lang);
    }

    /**
     * A 2 px panel through the block's middle, built facing up: the cloudy front on top, the mirrored back beneath, the
     * skyroot frame's edge round the sides (culled against the rest of the sheet, see AetherSailBlock). The film goes
     * clear while the sail is unlit, rendering cutout.
     */
    private void models() {
        for (boolean lit : new boolean[]{true, false}) {
            String suffix = lit ? "" : "_off";
            JsonObject faces = new JsonObject();
            faces.add("up", face("#front", null));
            faces.add("down", face("#back", null));
            for (String side : new String[]{"north", "south", "east", "west"}) {
                JsonObject edge = new JsonObject();
                edge.addProperty("texture", "#edge");
                JsonArray uv = new JsonArray();
                uv.add(0);
                uv.add(7);
                uv.add(16);
                uv.add(9);
                edge.add("uv", uv);
                edge.addProperty("cullface", side);
                faces.add(side, edge);
            }
            JsonObject element = new JsonObject();
            element.add("from", vector(0, 7, 0));
            element.add("to", vector(16, 9, 16));
            element.add("faces", faces);
            JsonArray elements = new JsonArray();
            elements.add(element);
            JsonObject textures = new JsonObject();
            textures.addProperty("front", M + "block/" + SAIL + "_front" + suffix);
            textures.addProperty("back", M + "block/" + SAIL + "_back" + suffix);
            textures.addProperty("edge", M + "block/" + SAIL + "_edge");
            textures.addProperty("particle", M + "block/" + SAIL + "_front");
            JsonObject model = new JsonObject();
            model.addProperty("parent", "minecraft:block/block");
            // unlit, only the frame shows: cutout, as a faint translucent film still wrote depth and hid sails behind it
            model.addProperty("render_type", lit ? "minecraft:translucent" : "minecraft:cutout");
            model.add("textures", textures);
            model.add("elements", elements);
            asset("models/block", AlteredAether.id(SAIL + suffix), model);
        }
    }

    /** Facing as Create's sails turn: the model faces up, and x then y turn it. */
    private void blockstate() {
        Map<String, int[]> turns = Map.of("up", new int[]{0, 0}, "down", new int[]{180, 0},
                "north", new int[]{90, 0}, "south", new int[]{90, 180}, "west", new int[]{90, 270},
                "east", new int[]{90, 90});
        JsonObject variants = new JsonObject();
        for (String facing : new String[]{"down", "up", "north", "south", "west", "east"}) {
            for (boolean lit : new boolean[]{false, true}) {
                JsonObject ref = new JsonObject();
                ref.addProperty("model", M + "block/" + SAIL + (lit ? "" : "_off"));
                int[] turn = turns.get(facing);
                if (turn[0] != 0) {
                    ref.addProperty("x", turn[0]);
                }
                if (turn[1] != 0) {
                    ref.addProperty("y", turn[1]);
                }
                variants.add("facing=" + facing + ",lit=" + lit, ref);
            }
        }
        JsonObject state = new JsonObject();
        state.add("variants", variants);
        asset("blockstates", AlteredAether.id(SAIL), state);
    }

    /** Cold aercloud for the film, zanite for its sheen, skyroot sticks for the frame: four sails. */
    private void recipe() {
        JsonObject key = new JsonObject();
        key.add("C", item("aether:cold_aercloud"));
        key.add("S", item("aether:skyroot_stick"));
        key.add("Z", item("aether:zanite_gemstone"));
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:crafting_shaped");
        json.addProperty("category", "misc");
        json.add("key", key);
        JsonArray rows = new JsonArray();
        rows.add("CS");
        rows.add("SZ");
        json.add("pattern", rows);
        JsonObject result = new JsonObject();
        result.addProperty("id", M + SAIL);
        result.addProperty("count", 4);
        json.add("result", result);
        data("recipe", AlteredAether.id(SAIL), json, MODS);
    }

    private void sable() {
        JsonObject properties = new JsonObject();
        properties.addProperty("sable:mass", MASS);
        JsonObject json = new JsonObject();
        json.addProperty("selector", M + SAIL);
        json.add("properties", properties);
        data("physics_block_properties", AlteredAether.id(SAIL), json, MODS);
    }

    /** The motes twinkle through the essence notes' four sprites, tinted. */
    private void mote() {
        JsonArray textures = new JsonArray();
        for (int i = 0; i < 4; i++) {
            textures.add(M + "essence_note_" + i);
        }
        JsonObject json = new JsonObject();
        json.add("textures", textures);
        asset("particles", AlteredAether.id("sail_mote"), json);
    }

    private static JsonObject loot() {
        JsonObject entry = new JsonObject();
        entry.addProperty("type", "minecraft:item");
        entry.addProperty("name", M + SAIL);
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
        json.addProperty("random_sequence", M + "blocks/" + SAIL);
        return json;
    }

    private static JsonObject face(String texture, String cullface) {
        JsonObject face = new JsonObject();
        face.addProperty("texture", texture);
        if (cullface != null) {
            face.addProperty("cullface", cullface);
        }
        return face;
    }

    private static JsonArray vector(double x, double y, double z) {
        JsonArray json = new JsonArray();
        json.add(x);
        json.add(y);
        json.add(z);
        return json;
    }

    private static JsonObject item(String id) {
        JsonObject json = new JsonObject();
        json.addProperty("item", id);
        return json;
    }
}
