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
 * The gravitite golem's files: the pebble's models (tinted its network's colour, and a dull one for a pebble out of
 * reach or whose network is gone), the spawn egg's,
 * the golem's drops, and its language lines (see {@link #language}).
 */
public final class AAGolemProvider extends JsonDataProvider {
    private static final String M = "message." + AlteredAether.MOD_ID + ".golem.";
    private static final String PEBBLE = "item." + AlteredAether.MOD_ID + ".storage_pebble";

    public AAGolemProvider(PackOutput output) {
        super(output, "gravitite golem");
    }

    @Override
    protected void generate() {
        // a grey chip tinted its network's colour (see GolemClient's colour handler), with an untinted glint on top
        JsonObject pebble = generated(AlteredAether.MOD_ID + ":item/storage_pebble");
        pebble.getAsJsonObject("textures").addProperty("layer1", AlteredAether.MOD_ID + ":item/storage_pebble_glint");
        JsonObject predicate = new JsonObject();
        predicate.addProperty(AlteredAether.MOD_ID + ":dull", 1);
        JsonObject override = new JsonObject();
        override.add("predicate", predicate);
        override.addProperty("model", AlteredAether.MOD_ID + ":item/storage_pebble_dull");
        JsonArray overrides = new JsonArray();
        overrides.add(override);
        pebble.add("overrides", overrides);
        asset("models/item", AlteredAether.id("storage_pebble"), pebble);
        asset("models/item", AlteredAether.id("storage_pebble_dull"), generated(AlteredAether.MOD_ID + ":item/storage_pebble_dull"));
        JsonObject egg = new JsonObject();
        egg.addProperty("parent", "minecraft:item/template_spawn_egg");
        asset("models/item", AlteredAether.id("gravitite_golem_spawn_egg"), egg);
        loot();
        tablet();
    }

    // ---------------------------------------------------------------------------------------------------------------
    // The golem tablet

    private static final String TABLET = "golem_tablet";

    /**
     * The golem tablet: E:/blockbench/golem_tablet's model (a slab of polished nadirite on a thin frame, hung against
     * the south side of its block, facing north), turned for each wall, the floor and the ceiling; its 32x32 sheet is
     * drawn by tools/textures/golem_tablet.py, whose pixel boxes these uvs halve. Drops itself; made from polished
     * nadirite round an enchanted gravitite nugget, over glowstone dust.
     */
    private void tablet() {
        String texture = AlteredAether.MOD_ID + ":block/" + TABLET;
        JsonObject textures = new JsonObject();
        textures.addProperty("tablet", texture);
        textures.addProperty("particle", AlteredAether.MOD_ID + ":block/polished_nadirite");
        JsonArray elements = new JsonArray();
        // the slab
        elements.add(element(new float[]{3, 2, 13.5F}, new float[]{13, 14, 16}, Map.of(
                "north", face(4, 4, 14, 16, null), "south", face(14, 4, 24, 16, "south"),
                "east", face(2, 4, 4, 16, null), "west", face(2, 4, 4, 16, null),
                "up", face(4, 2, 14, 4, null), "down", face(4, 2, 14, 4, null))));
        // the frame: bottom, top, left, right
        for (float[] row : new float[][]{{1, 2}, {14, 15}}) {
            elements.add(element(new float[]{2, row[0], 15}, new float[]{14, row[1], 16}, Map.of(
                    "north", face(2, 0, 14, 1, null), "south", face(2, 0, 14, 1, "south"),
                    "up", face(2, 1, 14, 2, null), "down", face(2, 1, 14, 2, null),
                    "east", face(1, 2, 2, 3, null), "west", face(1, 2, 2, 3, null))));
        }
        for (float[] column : new float[][]{{2, 3}, {13, 14}}) {
            elements.add(element(new float[]{column[0], 2, 15}, new float[]{column[1], 14, 16}, Map.of(
                    "north", face(0, 2, 1, 14, null), "south", face(0, 2, 1, 14, "south"),
                    "east", face(1, 2, 2, 14, null), "west", face(1, 2, 2, 14, null))));
        }
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.addProperty("ambientocclusion", false);
        model.add("textures", textures);
        model.add("elements", elements);
        asset("models/block", AlteredAether.id(TABLET), model);
        asset("models/item", AlteredAether.id(TABLET), generated(AlteredAether.MOD_ID + ":item/" + TABLET));

        // on a wall its face looks the way it faces; on the floor it lies face up, the top of its glyphs towards
        // where it faces; on a ceiling face down, likewise
        JsonObject variants = new JsonObject();
        String[] facings = {"north", "east", "south", "west"};
        for (int i = 0; i < facings.length; i++) {
            int toward = i * 90;
            variants.add("face=wall,facing=" + facings[i], variant(0, toward));
            variants.add("face=floor,facing=" + facings[i], variant(270, (toward + 180) % 360));
            variants.add("face=ceiling,facing=" + facings[i], variant(90, toward));
        }
        JsonObject blockstate = new JsonObject();
        blockstate.add("variants", variants);
        asset("blockstates", AlteredAether.id(TABLET), blockstate);

        JsonObject entry = new JsonObject();
        entry.addProperty("type", "minecraft:item");
        entry.addProperty("name", AlteredAether.MOD_ID + ":" + TABLET);
        JsonObject survives = new JsonObject();
        survives.addProperty("condition", "minecraft:survives_explosion");
        JsonObject pool = pool(AlteredAether.MOD_ID + ":" + TABLET, survives);
        JsonArray pools = new JsonArray();
        pools.add(pool);
        JsonObject table = new JsonObject();
        table.addProperty("type", "minecraft:block");
        table.add("pools", pools);
        table.addProperty("random_sequence", AlteredAether.MOD_ID + ":blocks/" + TABLET);
        data("loot_table/blocks", AlteredAether.id(TABLET), table);

        JsonObject key = new JsonObject();
        key.add("P", item(AlteredAether.MOD_ID + ":polished_nadirite"));
        key.add("N", item(AlteredAether.MOD_ID + ":enchanted_gravitite_nugget"));
        key.add("G", item("minecraft:glowstone_dust"));
        JsonArray pattern = new JsonArray();
        pattern.add("PPP");
        pattern.add("PNP");
        pattern.add("PGP");
        JsonObject result = new JsonObject();
        result.addProperty("id", AlteredAether.MOD_ID + ":" + TABLET);
        result.addProperty("count", 1);
        JsonObject recipe = new JsonObject();
        recipe.addProperty("type", "minecraft:crafting_shaped");
        recipe.addProperty("category", "misc");
        recipe.add("key", key);
        recipe.add("pattern", pattern);
        recipe.add("result", result);
        data("recipe", AlteredAether.id(TABLET), recipe);
    }

    private static JsonObject item(String id) {
        JsonObject item = new JsonObject();
        item.addProperty("item", id);
        return item;
    }

    private static JsonObject variant(int x, int y) {
        JsonObject variant = new JsonObject();
        variant.addProperty("model", AlteredAether.MOD_ID + ":block/" + TABLET);
        if (x != 0) {
            variant.addProperty("x", x);
        }
        if (y != 0) {
            variant.addProperty("y", y);
        }
        return variant;
    }

    /** A face showing the sheet's pixel box (x0, y0, x1, y1): a 32x32 sheet, so its uvs are half its pixels. */
    private static JsonObject face(float x0, float y0, float x1, float y1, String cullface) {
        JsonArray uv = new JsonArray();
        uv.add(x0 / 2);
        uv.add(y0 / 2);
        uv.add(x1 / 2);
        uv.add(y1 / 2);
        JsonObject face = new JsonObject();
        face.add("uv", uv);
        face.addProperty("texture", "#tablet");
        if (cullface != null) {
            face.addProperty("cullface", cullface);
        }
        return face;
    }

    private static JsonObject element(float[] from, float[] to, Map<String, JsonObject> faces) {
        JsonObject element = new JsonObject();
        JsonArray f = new JsonArray();
        JsonArray t = new JsonArray();
        for (int i = 0; i < 3; i++) {
            f.add(from[i]);
            t.add(to[i]);
        }
        element.add("from", f);
        element.add("to", t);
        JsonObject out = new JsonObject();
        for (String side : new String[]{"north", "east", "south", "west", "up", "down"}) {
            if (faces.containsKey(side)) {
                out.add(side, faces.get(side));
            }
        }
        element.add("faces", out);
        return element;
    }

    private static JsonObject generated(String texture) {
        JsonObject textures = new JsonObject();
        textures.addProperty("layer0", texture);
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:item/generated");
        model.add("textures", textures);
        return model;
    }

    /**
     * The holystone it stood on, and about half the enchanted gravitite it was: four or five ingots with the gravitite
     * rework (its block is nine), and without it the block half the time.
     */
    private void loot() {
        JsonArray pools = new JsonArray();
        pools.add(pool("aether:holystone", null));
        JsonObject gravitite = pool(AlteredAether.MOD_ID + ":enchanted_gravitite_ingot", null);
        JsonArray entries = gravitite.getAsJsonArray("entries");
        JsonObject ingots = AALootProvider.gravititeRework(entries.get(0).getAsJsonObject(), true);
        JsonObject range = new JsonObject();
        range.addProperty("type", "minecraft:uniform");
        range.addProperty("min", 4);
        range.addProperty("max", 5);
        JsonObject count = new JsonObject();
        count.addProperty("function", "minecraft:set_count");
        count.add("count", range);
        JsonArray functions = new JsonArray();
        functions.add(count);
        ingots.add("functions", functions);
        JsonObject block = new JsonObject();
        block.addProperty("type", "minecraft:item");
        block.addProperty("name", "aether:enchanted_gravitite");
        AALootProvider.gravititeRework(block, false);
        JsonObject chance = new JsonObject();
        chance.addProperty("condition", "minecraft:random_chance");
        chance.addProperty("chance", 0.5);
        block.getAsJsonArray("conditions").add(chance);
        entries.add(block);
        pools.add(gravitite);
        JsonObject table = new JsonObject();
        table.addProperty("type", "minecraft:entity");
        table.add("pools", pools);
        table.addProperty("random_sequence", AlteredAether.MOD_ID + ":entities/gravitite_golem");
        data("loot_table/entities", AlteredAether.id("gravitite_golem"), table);
    }

    private static JsonObject pool(String item, JsonObject condition) {
        JsonObject entry = new JsonObject();
        entry.addProperty("type", "minecraft:item");
        entry.addProperty("name", item);
        JsonArray entries = new JsonArray();
        entries.add(entry);
        JsonObject pool = new JsonObject();
        pool.addProperty("rolls", 1.0);
        pool.addProperty("bonus_rolls", 0.0);
        pool.add("entries", entries);
        if (condition != null) {
            JsonArray conditions = new JsonArray();
            conditions.add(condition);
            pool.add("conditions", conditions);
        }
        return pool;
    }

    static void language(Map<String, String> lang) {
        lang.put("entity." + AlteredAether.MOD_ID + ".gravitite_golem", "Gravitite Golem");
        lang.put("item." + AlteredAether.MOD_ID + ".gravitite_golem_spawn_egg", "Gravitite Golem Spawn Egg");
        lang.put(PEBBLE, "Storage Pebble");
        lang.put(PEBBLE + ".unlinked", "Use a gravitite golem with an empty hand to get one of its own");
        lang.put(PEBBLE + ".dead", "Once belonged to %s");
        lang.put(PEBBLE + ".belongs", "Belongs to %s");
        lang.put(PEBBLE + ".mode", "Mode: %s");
        lang.put(PEBBLE + ".links", "Linked storage: %s / %s");
        lang.put("entity." + AlteredAether.MOD_ID + ".storage_pebble", "Storage Pebble");
        lang.put("block." + AlteredAether.MOD_ID + ".golem_tablet", "Golem Tablet");
        lang.put("container." + AlteredAether.MOD_ID + ".golem_tablet", "Golem Tablet");
        lang.put(M + "tablet_linked", "Golem tablet linked to %s");
        lang.put(M + "tablet_unlinked", "Golem tablet unlinked from %s");
        lang.put(M + "tablet_dark", "Link this tablet with a storage pebble");
        String tablet = "gui." + AlteredAether.MOD_ID + ".golem_tablet.";
        lang.put("gui." + AlteredAether.MOD_ID + ".golem_network.picked_chest", "Picked on a golem tablet; click to drop");
        lang.put(tablet + "search", "Search chests");
        lang.put(tablet + "title", "Golem Tablet · %s");
        lang.put(tablet + "empty", "No storage linked");
        lang.put(tablet + "empty.hint", "Use the network's storage pebble on a chest to link it.");
        lang.put(tablet + "no_match", "No chest matches");
        lang.put(tablet + "not_loaded", "Not loaded");
        lang.put(tablet + "free", "Free");
        lang.put(tablet + "unsorted", "Unsorted");
        lang.put(tablet + "contents_empty", "Empty");
        lang.put(tablet + "contents_more", "and %s more");
        lang.put(tablet + "stuck", "Holds items with nowhere to go");
        lang.put(tablet + "in_use", "In use: the golems leave it alone while it's open");
        lang.put(tablet + "strict", "Pinned to %s");
        lang.put(tablet + "cut_off", "No golem can get at it");
        lang.put(tablet + "fill", "%s%% full");
        lang.put(tablet + "chained", "Chained: they fill one after another");
        lang.put(tablet + "revert", "Revert");
        lang.put(tablet + "revert.tooltip", "Put the list back as it was when you opened it");
        lang.put(tablet + "hint", "Drag to reorder · hover for keys");
        lang.put(tablet + "colours_taken", "All 16 glow colours are in use");
        lang.put(tablet + "help", "Drag a card to change which chests fill first. Click a card to select it and make its chest glow, then move it with the keys below. Ctrl-click to make more chests glow, and again to stop.");
        lang.put(tablet + "help.keys", "%s: to the top, %s: to the bottom, %s / %s: up or down one, %s: undo the last move");
        lang.put("key." + AlteredAether.MOD_ID + ".tablet_top", "Golem Tablet: Card to Top");
        lang.put("key." + AlteredAether.MOD_ID + ".tablet_bottom", "Golem Tablet: Card to Bottom");
        lang.put("key." + AlteredAether.MOD_ID + ".tablet_up", "Golem Tablet: Card Up");
        lang.put("key." + AlteredAether.MOD_ID + ".tablet_down", "Golem Tablet: Card Down");
        lang.put("key." + AlteredAether.MOD_ID + ".tablet_undo", "Golem Tablet: Undo Move");

        lang.put(M + "mode.tidy", "Tidy");
        lang.put(M + "mode.compact", "Compact");
        lang.put(M + "mode.tidy.desc", "similar items kept together");
        lang.put(M + "mode.compact.desc", "everything in as few chests as possible");
        lang.put(M + "mode", "Mode: %s, %s");
        lang.put(M + "pebble", "%s hands you a storage pebble");
        lang.put(M + "already_carry", "You already carry a pebble of %s's network");
        lang.put(M + "pebble_price", "Trade the golem an Aether stone or glowstone dust for a storage pebble");
        lang.put(M + "pebble_unlinked", "This pebble belongs to no golem");
        lang.put(M + "pebble_dead", "This pebble's golems are gone");
        lang.put(M + "cant_hear", "%s can't hear you from here");
        lang.put(M + "other_network", "%s doesn't answer to %s's pebble");
        lang.put(M + "golem_moving", "%s must be sitting down for that");
        lang.put(M + "linked", "Linked to %s (%s / %s)");
        lang.put(M + "linked_source", "Linked to %s, only to be emptied (%s / %s)");
        lang.put(M + "linked_blocked", "Linked to %s, but it's walled in and golems can't reach it (%s / %s)");
        lang.put(M + "linked_bulk", "Linked to %s as bulk storage (%s / %s)");
        lang.put(M + "linked_misc", "Linked to %s for equipment and buckets, or odds and ends (%s / %s)");
        lang.put(M + "linked_sink", "Linked to %s, which will feed it whatever its filter allows (%s / %s)");
        lang.put(M + "linked_sink_unfiltered", "Linked to %s, but it needs a filter before it gets fed (%s / %s)");
        lang.put(M + "unlinked", "Unlinked from %s");
        lang.put(M + "linked_all", "%s linked %s more around it (%s / %s)");
        lang.put(M + "unlinked_all", "%s unlinked %s around it");
        lang.put(M + "out_of_reach", "Out of %s's reach");
        lang.put(M + "full", "%s can't link any more storage (%s)");
        lang.put(M + "taken", "Already linked to %s");
        lang.put(M + "not_storage", "%s can't be linked");
        lang.put(M + "too_far_to_send", "That's too far to send %s (%s blocks at most)");
        lang.put(M + "cant_sit", "%s can't sit there");
        lang.put(M + "on_its_way", "%s is on its way");
        lang.put(M + "cant_reach", "%s can't reach that spot");
        lang.put(M + "dyed", "%s is %s now");
        lang.put(M + "dyed_joined", "%s is %s now, and works with its network of %s");
        lang.put(M + "network_full", "%s rests: its network already has %s golems");
        lang.put(M + "no_space", "%s has no room for %s items");
        lang.put(M + "hint.linked", "Linked to %s");
        lang.put(M + "hint.linked_blocked", "Linked to %s, but walled in");
        lang.put(M + "hint.not_linked", "Not linked");
        lang.put(M + "hint.empty_only", "Not linked (would only be emptied)");
        lang.put(M + "hint.insert_only", "Not linked (would be fed whatever its filter allows)");
        lang.put(M + "hint.cant_link", "Can't be linked");

        String subtitles = "subtitles." + AlteredAether.MOD_ID + ".entity.gravitite_golem.";
        lang.put(subtitles + "hum", "Gravitite golem concentrates");
        lang.put(subtitles + "chime", "Gravitite golem chimes");
        lang.put(subtitles + "link", "Storage linked");
        lang.put(subtitles + "unlink", "Storage unlinked");
        lang.put(subtitles + "shake", "Gravitite golem shakes its head");
        lang.put(subtitles + "repel", "Gravitite golem repels");

        String jade = "config.jade.plugin_" + AlteredAether.MOD_ID + ".";
        lang.put(jade + "gravitite_golem", "Gravitite golem");
        lang.put(jade + "golem_storage", "Gravitite golem storage");
        String status = "jade." + AlteredAether.MOD_ID + ".golem.";
        lang.put(status + "mode", "Mode: %s");
        lang.put(status + "links", "Linked: %s / %s");
        lang.put(status + "linked_golems", "Linked golems: %s");
        lang.put(status + "sorted", "Sorted");
        lang.put(status + "sorting", "Sorting: %s moves left");
        lang.put(status + "paused", "Paused by redstone");
        lang.put(status + "idle", "Resting");
        lang.put(status + "moving", "On the move");
        lang.put(status + "no_space", "No room for %s items");
        lang.put(status + "out_of_reach", "%s storage out of reach");
        lang.put(status + "in_use", "Waiting: %s storage in use");
        lang.put(status + "blocked", "%s storage walled in");
        lang.put(status + "refused", "Resting, its network already has %s golems");
        lang.put(status + "encased", "Walled in, golems can't reach it");
        lang.put(status + "linked_to", "Linked to %s");
        lang.put(status + "source", "Emptied only");
        lang.put(status + "bulk", "Bulk storage");
        lang.put(status + "misc", "For equipment and buckets, or odds and ends");
        lang.put(status + "sink", "Fed whatever its filter allows");
        lang.put(status + "sink_unfiltered", "Needs a filter before it gets fed");
        lang.put(status + "holds", "Kept for: %s");
        lang.put(status + "odds_and_ends", "odds and ends");
        lang.put(status + "pinned_only", "Holds only: %s");
        lang.put(status + "pinned_only_more", "Holds only: %s and %s more");

        String tips = "aether.pro_tips.line." + AlteredAether.MOD_ID + ".";
        lang.put(tips + "golem_build", "Stack holystone, enchanted gravitite, and a carved pumpkin to build a gravitite golem.");
        lang.put(tips + "golem_pebble", "Use a storage pebble on your chests, and a gravitite golem will sort them for you.");
        lang.put(tips + "golem_modes", "Sneak and use an empty hand on a gravitite golem to switch between Tidy and Compact sorting.");
        lang.put(tips + "golem_frames", "Put an item frame on a chest, and gravitite golems will keep only that item in it.");

        lang.put("jei." + AlteredAether.MOD_ID + ".golem_pebble", "Golem's Pebble");
        lang.put("container." + AlteredAether.MOD_ID + ".golem_network", "Golem Chest Network");
        String gui = "gui." + AlteredAether.MOD_ID + ".golem_network.";
        lang.put(gui + "search", "Search...");
        lang.put(gui + "sort.count_down", "High - Low");
        lang.put(gui + "sort.count_up", "Low - High");
        lang.put(gui + "sort.name", "A - Z");
        lang.put(gui + "sort.name_reversed", "Z - A");
        lang.put(gui + "sort.chest", "By Container");
        lang.put(gui + "odds_and_ends", "Odds and ends");
        lang.put(gui + "pinned", "Only %s");
        lang.put(gui + "at", "At %s, %s, %s");
        lang.put(gui + "divider_click", "Click to make it glow");
        lang.put(gui + "empty", "Nothing stored");
        lang.put(gui + "no_match", "Nothing matches");
        lang.put(gui + "in_this_chest", "%s in this chest");
        lang.put(gui + "total", "%s in %s chests");
        lang.put(gui + "total_one", "%s in %s chest");
        lang.put(gui + "clear", "Clear picks");
        lang.put(gui + "none_stored", "None stored now");
        lang.put(gui + "click_pick", "Click to make the chests holding it glow");
        lang.put(gui + "click_drop", "Click to drop this pick");
        lang.put(gui + "colours_taken", "All 16 glow colours are in use");
        lang.put(gui + "empty_pick", "Picks show here");
        lang.put(gui + "empty_pick.hint", "Click an item below to make its chests glow");
        lang.put(gui + "undo_hint", "%s brings back the picks you cleared");
        lang.put(gui + "search.help", "Name, @mod, #tooltip, $tag; -word leaves out");
        lang.put("key." + AlteredAether.MOD_ID + ".network_undo", "Golem Chest Network: Undo Clear");
        lang.put(gui + "jei_sync", "Search follows JEI's (click to stop)");
        lang.put(gui + "jei_sync_off", "Search apart from JEI's (click to follow it)");
        lang.put(gui + "transfer.missing", "Not stored anywhere: these won't be picked");
        lang.put(gui + "transfer.too_many", "Only %s colours: the first %s are picked");
        lang.put(gui + "transfer.none", "None of these are stored");
        // JEI's guides, a titled page at a time (see AAJeiPlugin): what you do or use as a heading, then what happens
        String guide = "jei." + AlteredAether.MOD_ID + ".golem.guide.";
        lang.put(guide + "start.title", "Getting started");
        lang.put(guide + "start.build.title", "Build a golem");
        lang.put(guide + "start.build", "Stack holystone, a block of enchanted gravitite, and a carved pumpkin. The golem hands you a storage pebble.");
        lang.put(guide + "start.build.squash", "A Deep Aether carved squash works too.");
        lang.put(guide + "start.link.title", "Link a chest");
        lang.put(guide + "start.link", "Use the pebble on it. Use it again to unlink.");
        lang.put(guide + "start.link_all.title", "Link everything nearby");
        lang.put(guide + "start.link_all", "Use the pebble on the golem. Sneak to unlink it all.");
        lang.put(guide + "start.sort.title", "Let it work");
        lang.put(guide + "start.sort", "Sorting starts a few seconds after a chest changes. Open chests are left alone.");
        lang.put(guide + "controls.title", "Golem controls");
        lang.put(guide + "controls.hand.title", "Empty hand");
        lang.put(guide + "controls.hand", "See everything in your linked storage.");
        lang.put(guide + "controls.sneak_hand.title", "Sneak + empty hand");
        lang.put(guide + "controls.sneak_hand", "Switch between Tidy and Compact.");
        lang.put(guide + "controls.send.title", "Sneak + pebble on a block");
        lang.put(guide + "controls.send", "Send the golem to sit on top of it.");
        lang.put(guide + "controls.dye.title", "Dye");
        lang.put(guide + "controls.dye", "Change its colour, and which network it works with.");
        lang.put(guide + "controls.heal.title", "Enchanted gravitite ingot or nugget");
        lang.put(guide + "controls.heal", "Heal it. It also heals slowly while sitting at home.");
        lang.put(guide + "controls.trade.title", "Aether stone or glowstone dust");
        lang.put(guide + "controls.trade", "Trade for a new pebble if you aren't carrying one.");
        lang.put(guide + "modes.title", "Sorting modes");
        lang.put(guide + "modes.compact.title", "Compact");
        lang.put(guide + "modes.compact", "Packs everything into as few chests as possible.");
        lang.put(guide + "modes.tidy.title", "Tidy");
        lang.put(guide + "modes.tidy", "Keeps similar items together, based on where they come from, what they are, and what they're made of.");
        lang.put(guide + "modes.chests.title", "More chests, finer sorting");
        lang.put(guide + "modes.chests", "A group gets its own chest once it fills a quarter of one. Smaller groups share with similar items.");
        lang.put(guide + "modes.spare.title", "Spare chests");
        lang.put(guide + "modes.spare", "Go to the smaller groups. One stays empty for whatever comes next.");
        lang.put(guide + "modes.equipment.title", "Equipment");
        lang.put(guide + "modes.equipment", "Armour, tools, and weapons stay together.");
        lang.put(guide + "modes.leftovers.title", "Everything else");
        lang.put(guide + "modes.leftovers", "Goes in with the odds and ends.");
        lang.put(guide + "reserve.title", "Reserve a chest");
        lang.put(guide + "reserve.frame.title", "Item frame");
        lang.put(guide + "reserve.frame", "Put one on a chest with an item in it. The chest holds only that item, and everything else is moved out. Glow item frames work too.");
        lang.put(guide + "reserve.shelf.title", "Item shelf");
        lang.put(guide + "reserve.shelf", "Works the same as an item frame.");
        lang.put(guide + "reserve.placard.title", "Create placard");
        lang.put(guide + "reserve.placard", "Works the same as an item frame.");
        lang.put(guide + "reserve.filter.title", "Create filter");
        lang.put(guide + "reserve.filter", "Put one in the frame to allow everything the filter allows.");
        lang.put(guide + "find.title", "Find your items");
        lang.put(guide + "find.open.title", "Open the list");
        lang.put(guide + "find.open", "Use an empty hand on the golem.");
        lang.put(guide + "find.glow.title", "Click an item");
        lang.put(guide + "find.glow", "Chests holding it glow for 30 seconds, or until you open them. Each item you pick gets its own colour.");
        lang.put(guide + "find.recipe.title", "Press + on a JEI recipe");
        lang.put(guide + "find.recipe", "Picks out every ingredient you have stored.");
        lang.put(guide + "find.jade.title", "Look at a chest");
        lang.put(guide + "find.jade", "Jade shows what the chest is kept for.");
        lang.put(guide + "find.tablet.title", "Golem tablet");
        lang.put(guide + "find.tablet", "Lets you choose which chests fill first.");
        lang.put(guide + "network.title", "Networks and redstone");
        lang.put(guide + "network.team.title", "Work together");
        lang.put(guide + "network.team", "Golems of the same colour within reach of each other share one network, up to %s golems. Any extras rest.");
        lang.put(guide + "network.redstone.title", "Redstone signal");
        lang.put(guide + "network.redstone", "Makes a golem rest. A quick pulse makes it sort everything again.");
        lang.put(guide + "network.comparator.title", "Comparator");
        lang.put(guide + "network.comparator", "Place one against the block under a golem to read how full your storage is.");
        lang.put(guide + "network.hit.title", "Hitting a golem");
        lang.put(guide + "network.hit", "It pushes away everything around it.");
        lang.put(guide + "storage.title", "Special storage");
        lang.put(guide + "storage.hoppers.title", "Hoppers");
        lang.put(guide + "storage.hoppers", "Only ever emptied.");
        lang.put(guide + "storage.depots.title", "Create depots");
        lang.put(guide + "storage.depots", "Only ever emptied.");
        lang.put(guide + "storage.drawers.title", "Drawers");
        lang.put(guide + "storage.drawers", "Used for bulk items. Empty drawers take whatever you have the most of, unless they are locked. Compacting drawers are only ever filled.");
        lang.put(guide + "storage.crates.title", "Quark crates");
        lang.put(guide + "storage.crates", "Each one holds either equipment and filled buckets, or odds and ends.");
        lang.put(guide + "storage.funnels.title", "Brass funnels");
        lang.put(guide + "storage.funnels", "Link one that feeds a machine and set its filter. The golem keeps the machine stocked. Redstone on the funnel stops it.");
        lang.put(guide + "storage.blocked.title", "What golems can't use");
        lang.put(guide + "storage.blocked", "Machines, and storage walled in on every side (it glows red).");
        String tabletGuide = "jei." + AlteredAether.MOD_ID + ".golem_tablet.guide.";
        lang.put(tabletGuide + "start.title", "Golem tablet");
        lang.put(tabletGuide + "start.what.title", "What it does");
        lang.put(tabletGuide + "start.what", "Lets you choose which chests your golems fill first.");
        lang.put(tabletGuide + "start.link.title", "Link it");
        lang.put(tabletGuide + "start.link", "Use your golem network's storage pebble on it. Use it again to unlink.");
        lang.put(tabletGuide + "start.open.title", "Open it");
        lang.put(tabletGuide + "start.open", "Use the tablet to see a card for each chest. The first card fills first.");
        lang.put(tabletGuide + "start.comparator.title", "Comparator");
        lang.put(tabletGuide + "start.comparator", "Reads how full your storage is.");
        lang.put(tabletGuide + "cards.title", "Moving cards");
        lang.put(tabletGuide + "cards.drag.title", "Drag a card");
        lang.put(tabletGuide + "cards.drag", "Changes when its chest fills.");
        lang.put(tabletGuide + "cards.click.title", "Click a card");
        lang.put(tabletGuide + "cards.click", "Selects it and makes its chest glow. Move it with the shortcuts listed in Controls.");
        lang.put(tabletGuide + "cards.ctrl_click.title", "Ctrl-click");
        lang.put(tabletGuide + "cards.ctrl_click", "Makes more chests glow.");
        lang.put(tabletGuide + "cards.hover.title", "Hover over a card");
        lang.put(tabletGuide + "cards.hover", "Shows what the chest holds.");
        lang.put(tabletGuide + "cards.undo.title", "Ctrl+Z");
        lang.put(tabletGuide + "cards.undo", "Undoes your last move.");
        lang.put(tabletGuide + "order.title", "How the order is used");
        lang.put(tabletGuide + "order.tidy.title", "Tidy");
        lang.put(tabletGuide + "order.tidy", "Groups stay together. When a group has several chests, the first one in the list fills first.");
        lang.put(tabletGuide + "order.compact.title", "Compact");
        lang.put(tabletGuide + "order.compact", "Packs everything towards the top of the list.");
        lang.put(tabletGuide + "order.chained.title", "Chained cards");
        lang.put(tabletGuide + "order.chained", "Chests that share a group or a reserved item move as one.");
    }
}
