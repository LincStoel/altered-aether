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

    public AASolarProvider(PackOutput output) {
        super(output, "solar");
    }

    @Override
    protected void generate() {
        glass();
        pane();
        glassTags();
    }

    static void language(Map<String, String> lang) {
        String block = "block." + AlteredAether.MOD_ID + ".";
        lang.put(block + GLASS, "Zanite Crystal Glass");
        lang.put(block + PANE, "Zanite Crystal Glass Pane");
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

    // -- JSON helpers --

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
