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
import com.linc.alteredaether.essence.CapstoneGem;
import com.linc.alteredaether.essence.EssenceInfusionRecipe;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

/**
 * Essence Channels' and Wellsprings' files (see essence/): the orbs' bare models (their renderer draws them), the
 * capstone with a model for each gem, the plinth, the phial and the Dowsing Rod with its glow, drops, recipes, the
 * infusion recipes, tags, the motes' particle definitions, and the language lines ({@link #language}). The textures
 * come from tools/textures/essence.py.
 */
public final class AAEssenceProvider extends JsonDataProvider {
    private static final String M = AlteredAether.MOD_ID + ":";
    /** Blocks mined faster with a pickaxe, for the mineable tag (see AATagProvider). */
    static final String[] PICKAXE = {M + "essence_capstone", M + "essence_plinth"};
    /** The Dowsing Rod's glow steps: plain (0) up to its brightest icy blue (3). */
    private static final int GLOWS = 4;

    public AAEssenceProvider(PackOutput output) {
        super(output, "essence");
    }

    @Override
    protected void generate() {
        orbs();
        capstone();
        plinth();
        items();
        infusion();
        quintessence();
        tags();
        particles();
    }

    static void language(Map<String, String> lang) {
        String block = "block." + AlteredAether.MOD_ID + ".";
        String item = "item." + AlteredAether.MOD_ID + ".";
        String tip = "tooltip." + AlteredAether.MOD_ID + ".";
        String jade = "jade." + AlteredAether.MOD_ID + ".";
        com.linc.alteredaether.essence.EssencePonderText.language(lang);
        lang.put(block + "essence_channel", "Essence Channel");
        lang.put(block + "essence_wellspring", "Essence Wellspring");
        lang.put(block + "essence_capstone", "Essence Capstone");
        lang.put(block + "essence_plinth", "Essence Plinth");
        lang.put(item + "quintessence_phial", "Quintessence Phial");
        lang.put(item + "dowsing_rod", "Dowsing Rod");
        lang.put(block + "quintessence", "Liquid Quintessence");
        lang.put(item + "quintessence_bucket", "Quintessence Bucket");
        lang.put(item + "skyroot_quintessence_bucket", "Skyroot Quintessence Bucket");
        lang.put(tip + "quintessence_bucket", "Pours out only in the Aether; anywhere else it boils away");
        lang.put("effect." + AlteredAether.MOD_ID + ".quintessence", "Quintessence");
        lang.put(tip + "phial.channel", "Drawn from an Essence Channel");
        lang.put(tip + "phial.wellspring", "Drawn from an Essence Wellspring");
        lang.put(tip + "essence_channel", "Creative only: hangs an Essence Channel with a random flow in the configured range");
        lang.put(tip + "essence_wellspring", "Creative only: hangs an Essence Wellspring with a random flow in the configured range");
        lang.put(tip + "essence_capstone", "Set level with an essence source, 2 to 6 blocks out; needs a gem, and a partner opposite with the same gem at the same distance");
        lang.put(tip + "essence_plinth", "Set below an essence source: charges Aether Jars and infuses items");
        lang.put(tip + "dowsing_rod", "Glows icy blue when pointed at the nearest essence source");
        lang.put(jade + "essence.flow", "Flow: %s/%s Æ/t");
        lang.put(jade + "essence.capture", "Circle: %s of 8 capstones");
        lang.put(jade + "essence.charging", "Charging %s jars");
        lang.put(jade + "essence.plinth_working", "Plinth at work");
        lang.put(jade + "essence.capstone.matched", "Matched with the capstone opposite");
        lang.put(jade + "essence.capstone.no_gem", "Needs a gem");
        lang.put(jade + "essence.capstone.not_in_circle", "Not in a circle: set it level with an essence source, 2 to 6 out (2 to 4 on a diagonal), in plain sight");
        lang.put(jade + "essence.capstone.no_source", "No essence source in reach");
        lang.put(jade + "essence.capstone.no_partner", "No capstone opposite");
        lang.put(jade + "essence.capstone.partner_empty", "The capstone opposite has no gem");
        lang.put(jade + "essence.capstone.other_gem", "The capstone opposite holds %s");
        lang.put(jade + "essence.capstone.other_distance", "The capstone opposite is %s out; this one is %s");
        lang.put(jade + "essence.plinth", "Infusing: %s%%");
        lang.put(jade + "essence.plinth_jar", "Charging: %s / %s Æ");
        lang.put("jei." + AlteredAether.MOD_ID + ".essence_infusion", "Essence Infusion");
        lang.put("jei." + AlteredAether.MOD_ID + ".essence_infusion.cost", "%s Æ");
        lang.put("jei." + AlteredAether.MOD_ID + ".essence_infusion.source", "Stronger from a Wellspring");
    }

    /** The orbs draw nothing themselves; the model only gives their breaking particles a texture. */
    private void orbs() {
        JsonObject model = new JsonObject();
        JsonObject textures = new JsonObject();
        textures.addProperty("particle", M + "block/essence_orb");
        model.add("textures", textures);
        asset("models/block", AlteredAether.id("essence_orb"), model);
        for (String orb : new String[]{"essence_channel", "essence_wellspring"}) {
            JsonObject variants = new JsonObject();
            variants.add("", modelRef("essence_orb"));
            blockstate(orb, variants);
            asset("models/item", AlteredAether.id(orb), generated(orb));
        }
    }

    /**
     * The capstone: smooth celezite with two rings round a gem socket on each face and a frame top and bottom. An empty
     * capstone is the plain column; a gemmed one lays {@code essence_capstone_overlay} over every face, tinted by the
     * block colour handler from {@link CapstoneGem#tint()}.
     */
    private void capstone() {
        JsonObject plain = new JsonObject();
        plain.addProperty("parent", "minecraft:block/cube_column");
        JsonObject textures = new JsonObject();
        textures.addProperty("side", M + "block/essence_capstone");
        textures.addProperty("end", M + "block/essence_capstone_end");
        plain.add("textures", textures);
        asset("models/block", AlteredAether.id("essence_capstone"), plain);

        JsonObject gemmed = new JsonObject();
        gemmed.addProperty("parent", "minecraft:block/block");
        gemmed.addProperty("render_type", "minecraft:cutout");
        JsonObject gemTextures = new JsonObject();
        gemTextures.addProperty("particle", M + "block/essence_capstone");
        gemTextures.addProperty("side", M + "block/essence_capstone");
        gemTextures.addProperty("end", M + "block/essence_capstone_end");
        gemTextures.addProperty("overlay", M + "block/essence_capstone_overlay");
        gemmed.add("textures", gemTextures);
        JsonArray elements = new JsonArray();
        elements.add(cube("#side", "#end", false));
        elements.add(cube("#overlay", "#overlay", true));
        gemmed.add("elements", elements);
        asset("models/block", AlteredAether.id("essence_capstone_gem"), gemmed);

        // a capstone of a working pair, or one set away from any source: the same, its gem drawn full bright
        JsonObject lit = gemmed.deepCopy();
        JsonObject glow = new JsonObject();
        glow.addProperty("block_light", 15);
        glow.addProperty("sky_light", 15);
        glow.addProperty("ambient_occlusion", false);
        lit.getAsJsonArray("elements").get(1).getAsJsonObject().add("neoforge_data", glow);
        asset("models/block", AlteredAether.id("essence_capstone_gem_lit"), lit);

        JsonObject variants = new JsonObject();
        for (CapstoneGem gem : CapstoneGem.values()) {
            for (boolean matched : new boolean[]{false, true}) {
                for (boolean near : new boolean[]{false, true}) {
                    // only an unmatched gem beside a source goes dim
                    String model = gem == CapstoneGem.NONE ? "essence_capstone"
                            : matched || !near ? "essence_capstone_gem_lit" : "essence_capstone_gem";
                    variants.add("gem=" + gem.getSerializedName() + ",matched=" + matched + ",near=" + near,
                            modelRef(model));
                }
            }
        }
        blockstate("essence_capstone", variants);
        itemFromBlock("essence_capstone", "essence_capstone");
        blockLoot("essence_capstone");
        JsonObject key = new JsonObject();
        key.add("P", item(M + "polished_celezite"));
        key.add("C", item(M + "chiseled_celezite"));
        shaped("essence_capstone", "building", key, 2, "PPP", "PCP", "PPP");
    }

    /**
     * The plinth: a squared-off golem tablet laid flat, a celezite body 12 wide and 13 tall on a polished nadirite
     * frame a pixel wider all round and two tall.
     */
    private void plinth() {
        JsonArray elements = new JsonArray();
        elements.add(box(new double[]{2, 0, 2}, new double[]{14, 13, 14}, "#side", "#top", "#top"));
        // the frame's four bars, standing a pixel proud of the body's foot
        elements.add(box(new double[]{1, 0, 1}, new double[]{15, 2, 2}, "#frame", "#frame", "#frame"));
        elements.add(box(new double[]{1, 0, 14}, new double[]{15, 2, 15}, "#frame", "#frame", "#frame"));
        elements.add(box(new double[]{1, 0, 2}, new double[]{2, 2, 14}, "#frame", "#frame", "#frame"));
        elements.add(box(new double[]{14, 0, 2}, new double[]{15, 2, 14}, "#frame", "#frame", "#frame"));
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        JsonObject textures = new JsonObject();
        textures.addProperty("side", M + "block/essence_plinth_side");
        textures.addProperty("top", M + "block/essence_plinth_top");
        textures.addProperty("frame", M + "block/polished_nadirite");
        textures.addProperty("particle", M + "block/essence_plinth_top");
        model.add("textures", textures);
        model.add("elements", elements);
        asset("models/block", AlteredAether.id("essence_plinth"), model);
        JsonObject variants = new JsonObject();
        variants.add("", modelRef("essence_plinth"));
        blockstate("essence_plinth", variants);
        itemFromBlock("essence_plinth", "essence_plinth");
        blockLoot("essence_plinth");
        JsonObject key = new JsonObject();
        key.add("C", item(M + "polished_celezite"));
        key.add("N", item(M + "polished_nadirite"));
        shaped("essence_plinth", "building", key, 1, "CCC", "CCC", "NNN");
    }

    private void items() {
        asset("models/item", AlteredAether.id("quintessence_phial"), generated("quintessence_phial"));
        JsonObject rod = generated("dowsing_rod");
        rod.addProperty("parent", "minecraft:item/handheld");
        JsonArray overrides = new JsonArray();
        for (int glow = 1; glow < GLOWS; glow++) {
            JsonObject predicate = new JsonObject();
            predicate.addProperty(M + "glow", (glow - 0.5) / (GLOWS - 1));
            JsonObject override = new JsonObject();
            override.add("predicate", predicate);
            override.addProperty("model", M + "item/dowsing_rod_glow_" + glow);
            overrides.add(override);
            asset("models/item", AlteredAether.id("dowsing_rod_glow_" + glow), glowingRod(glow));
        }
        rod.add("overrides", overrides);
        asset("models/item", AlteredAether.id("dowsing_rod"), rod);
        JsonObject key = new JsonObject();
        key.add("S", item("aether:skyroot_stick"));
        key.add("A", item("aether:ambrosium_shard"));
        shaped("dowsing_rod", "tools", key, 1, "S S", " A ", " S ");
    }

    /** The rod with its glow at step {@code glow} drawn over it full bright, so it shows in the dark. */
    private static JsonObject glowingRod(int glow) {
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:item/handheld");
        model.addProperty("loader", "neoforge:item_layers");
        JsonObject textures = new JsonObject();
        textures.addProperty("layer0", M + "item/dowsing_rod");
        textures.addProperty("layer1", M + "item/dowsing_rod_glow_" + glow);
        model.add("textures", textures);
        JsonObject bright = new JsonObject();
        bright.addProperty("block_light", 15);
        bright.addProperty("sky_light", 15);
        JsonObject layers = new JsonObject();
        layers.add("1", bright);
        JsonObject data = new JsonObject();
        data.add("layers", layers);
        model.add("neoforge_data", data);
        JsonObject renderTypes = new JsonObject();
        JsonArray translucent = new JsonArray();
        translucent.add(1);
        renderTypes.add("minecraft:translucent", translucent);
        model.add("render_types", renderTypes);
        return model;
    }

    /** The infusions an essence plinth works out of the box. */
    private void infusion() {
        infusion("holystone_to_celezite", "aether:holystone", M + "celezite", EssenceInfusionRecipe.CELEZITE_COST,
                false);
        infusion("quintessence_phial", "minecraft:glass_bottle", M + "quintessence_phial",
                EssenceInfusionRecipe.PHIAL_COST, true);
        // four phials' worth
        // the first fill wants a pure receptacle: glass, or Skyroot from the Aether itself
        infusion("skyroot_quintessence_bucket", "aether:skyroot_bucket", M + "skyroot_quintessence_bucket",
                EssenceInfusionRecipe.BUCKET_COST, false);
    }

    private void infusion(String name, String input, String output, int cost, boolean keepSource) {
        JsonObject json = new JsonObject();
        json.addProperty("type", M + "essence_infusion");
        json.add("ingredient", item(input));
        JsonObject result = new JsonObject();
        result.addProperty("id", output);
        result.addProperty("count", 1);
        json.add("result", result);
        json.addProperty("cost", cost);
        if (keepSource) {
            json.addProperty("keep_source", true);
        }
        data("recipe", AlteredAether.id("essence_infusion/" + name), json);
    }

    /**
     * Liquid Quintessence: the block's model only gives its particles a texture (the fluid renderer draws it), the
     * bucket is NeoForge's fluid container, and four phials pour into any empty bucket-sized container, giving their
     * bottles back.
     */
    private void quintessence() {
        JsonObject model = new JsonObject();
        JsonObject textures = new JsonObject();
        textures.addProperty("particle", M + "block/quintessence_still");
        model.add("textures", textures);
        asset("models/block", AlteredAether.id("quintessence"), model);
        JsonObject variants = new JsonObject();
        variants.add("", modelRef("quintessence"));
        blockstate("quintessence", variants);

        JsonObject bucket = new JsonObject();
        bucket.addProperty("parent", "neoforge:item/bucket");
        bucket.addProperty("loader", "neoforge:fluid_container");
        bucket.addProperty("fluid", M + "quintessence");
        asset("models/item", AlteredAether.id("quintessence_bucket"), bucket);

        asset("models/item", AlteredAether.id("skyroot_quintessence_bucket"), generated("skyroot_quintessence_bucket"));
        // four phials pour into any empty container that takes a bucket (QuintessenceFillRecipe)
        JsonObject fill = new JsonObject();
        fill.addProperty("type", M + "quintessence_fill");
        fill.addProperty("category", "misc");
        data("recipe", AlteredAether.id("quintessence_fill"), fill);
        // the Skyroot bucket picks the fluid up (and the Aether swaps in our Skyroot bucket of it)
        tag("fluid", ResourceLocation.fromNamespaceAndPath("aether", "allowed_bucket_pickup"), M + "quintessence",
                M + "flowing_quintessence");

        // with Create, a spout fills a bottle with a quarter bucket and an item drain pours a phial back out; buckets
        // fill and drain through the fluid itself (its bucket, and the bucket's fluid handler in EssenceCapabilities)
        JsonObject fluid = new JsonObject();
        fluid.addProperty("type", "neoforge:single");
        fluid.addProperty("amount", 250);
        fluid.addProperty("fluid", M + "quintessence");
        JsonObject filling = new JsonObject();
        filling.addProperty("type", "create:filling");
        JsonArray fillIngredients = new JsonArray();
        fillIngredients.add(item("minecraft:glass_bottle"));
        fillIngredients.add(fluid);
        filling.add("ingredients", fillIngredients);
        JsonArray fillResults = new JsonArray();
        JsonObject phial = new JsonObject();
        phial.addProperty("id", M + "quintessence_phial");
        fillResults.add(phial);
        filling.add("results", fillResults);
        data("recipe", AlteredAether.id("create/filling/quintessence_phial"), filling, "create");

        JsonObject emptying = new JsonObject();
        emptying.addProperty("type", "create:emptying");
        JsonArray emptyIngredients = new JsonArray();
        emptyIngredients.add(item(M + "quintessence_phial"));
        emptying.add("ingredients", emptyIngredients);
        JsonArray emptyResults = new JsonArray();
        JsonObject bottle = new JsonObject();
        bottle.addProperty("id", "minecraft:glass_bottle");
        emptyResults.add(bottle);
        JsonObject poured = new JsonObject();
        poured.addProperty("amount", 250);
        poured.addProperty("id", M + "quintessence");
        emptyResults.add(poured);
        emptying.add("results", emptyResults);
        data("recipe", AlteredAether.id("create/emptying/quintessence_phial"), emptying, "create");
    }

    private void tags() {
        tag("item", AlteredAether.id("capstone_gems"), "aether:zanite_gemstone", "deep_aether:skyjade",
                M + "enchanted_gravitite_ingot", "aether:ambrosium_shard");
        // the orbs never move: NeoForge's tag, which Create and Sable's assembly also honour, and Create's own
        String[] orbs = {M + "essence_channel", M + "essence_wellspring"};
        tag("block", ResourceLocation.fromNamespaceAndPath("c", "relocation_not_supported"), orbs);
        tag("block", ResourceLocation.fromNamespaceAndPath("create", "non_movable"), orbs);
    }

    /** The notes are four sprites that twinkle; the motes two, which the cascade shares. */
    private void particles() {
        asset("particles", AlteredAether.id("essence_note"), particle("essence_note", 4));
        asset("particles", AlteredAether.id("essence_mote"), particle("essence_mote", 2));
        // the cascade's drops are motes
        asset("particles", AlteredAether.id("essence_cascade"), particle("essence_mote", 2));
    }

    private static JsonObject particle(String name, int frames) {
        JsonArray textures = new JsonArray();
        for (int i = 0; i < frames; i++) {
            textures.add(M + name + "_" + i);
        }
        JsonObject json = new JsonObject();
        json.add("textures", textures);
        return json;
    }

    // -- JSON helpers --

    private void tag(String registry, ResourceLocation id, String... entries) {
        JsonArray values = new JsonArray();
        for (String entry : entries) {
            String namespace = entry.replace("#", "").split(":")[0];
            if (List.of("minecraft", AlteredAether.MOD_ID, "aether", "c").contains(namespace)) {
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

    /** A box with {@code side} on its four sides and {@code top}/{@code bottom} on the ends, uvs from its extent. */
    private static JsonObject box(double[] from, double[] to, String side, String top, String bottom) {
        JsonObject json = new JsonObject();
        json.add("from", numbers(from));
        json.add("to", numbers(to));
        JsonObject faces = new JsonObject();
        for (String face : new String[]{"down", "up", "north", "south", "west", "east"}) {
            JsonObject entry = new JsonObject();
            entry.addProperty("texture", face.equals("up") ? top : face.equals("down") ? bottom : side);
            double[] uv = switch (face) {
                case "down", "up" -> new double[]{from[0], from[2], to[0], to[2]};
                case "north", "south" -> new double[]{from[0], 16 - to[1], to[0], 16 - from[1]};
                default -> new double[]{from[2], 16 - to[1], to[2], 16 - from[1]};
            };
            entry.add("uv", numbers(uv));
            if (face.equals("down")) {
                entry.addProperty("cullface", "down");
            }
            faces.add(face, entry);
        }
        json.add("faces", faces);
        return json;
    }

    private static JsonObject generated(String texture) {
        JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:item/generated");
        JsonObject textures = new JsonObject();
        textures.addProperty("layer0", M + "item/" + texture);
        model.add("textures", textures);
        return model;
    }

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

    private void blockLoot(String block) {
        JsonObject entry = new JsonObject();
        entry.addProperty("type", "minecraft:item");
        entry.addProperty("name", M + block);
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
        data("loot_table/blocks", AlteredAether.id(block), json);
    }

    private void shaped(String name, String category, JsonObject key, int count, String... pattern) {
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
        data("recipe", AlteredAether.id(name), json);
    }

    private static JsonObject item(String id) {
        JsonObject json = new JsonObject();
        json.addProperty("item", id);
        return json;
    }

    /** A full cube, {@code side} round and {@code end} top and bottom, culled per face; {@code tinted} takes tint 0. */
    private static JsonObject cube(String side, String end, boolean tinted) {
        JsonObject element = new JsonObject();
        element.add("from", numbers(0, 0, 0));
        element.add("to", numbers(16, 16, 16));
        JsonObject faces = new JsonObject();
        for (String face : new String[] {"down", "up", "north", "south", "west", "east"}) {
            JsonObject f = new JsonObject();
            f.addProperty("texture", face.equals("up") || face.equals("down") ? end : side);
            f.addProperty("cullface", face);
            if (tinted) {
                f.addProperty("tintindex", 0);
            }
            faces.add(face, f);
        }
        element.add("faces", faces);
        return element;
    }

    private static JsonObject modelRef(String model) {
        JsonObject json = new JsonObject();
        json.addProperty("model", M + "block/" + model);
        return json;
    }

    private static JsonArray numbers(double... values) {
        JsonArray array = new JsonArray();
        for (double value : values) {
            array.add(value);
        }
        return array;
    }
}
