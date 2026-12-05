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
import com.linc.alteredaether.block.PhasedAercloudBlock;
import com.linc.alteredaether.worldgen.AABiomes;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The ambrosium campfire's and gleam vines' models, loot and recipe, the whale whistle's model and recipe, and the
 * language file. The campfire's logs are the Aether's skyroot log textures, by reference; the flame is our own strip
 * (tools/textures/ambrosium_campfire_fire.py). The gleam vines are vanilla's cave vines recolored and split into a tintable leaves layer and an untinted stem and
 * berry overlay (tools/textures/gleam_vines.py).
 */
public final class AABlockProvider extends JsonDataProvider {
    private static final String CAMPFIRE = "ambrosium_campfire";
    private static final String LOG = "aether:block/natural/skyroot_log";
    private static final String LIT_LOG = "aether:block/natural/stripped_skyroot_log";
    private static final String FIRE = AlteredAether.MOD_ID + ":block/ambrosium_campfire_fire";
    private static final String TINTED_CROSS = "tinted_cross_overlay";
    private static final String GLEAM_VINES = "gleam_vines";
    private static final String GLEAM_VINES_PLANT = "gleam_vines_plant";
    private static final String GLEAMBERRIES = "gleamberries";
    private static final String WHALE_WHISTLE = "whale_whistle";

    public AABlockProvider(PackOutput output) {
        super(output, "blocks and language");
    }

    @Override
    protected void generate() {
        blockstate();
        // Vanilla sets its campfire's cutout layer in code, which ours doesn't share; without it the flame's clear
        // pixels draw as a dark box.
        asset("models/block", AlteredAether.id(CAMPFIRE + "_off"), cutout(model("minecraft:block/campfire_off",
                Map.of("particle", LOG, "log", LOG))));
        asset("models/block", AlteredAether.id(CAMPFIRE), cutout(model("minecraft:block/template_campfire",
                Map.of("particle", LOG, "log", LOG, "lit_log", LIT_LOG, "fire", FIRE))));
        asset("models/item", AlteredAether.id(CAMPFIRE), model(AlteredAether.MOD_ID + ":block/" + CAMPFIRE, Map.of()));
        loot();
        recipe();
        gleamVines();
        asset("models/item", AlteredAether.id("squall_spawn_egg"), model("minecraft:item/template_spawn_egg", Map.of()));
        whaleWhistle();
        gravitite();
        phasedAercloud();
        language();
    }

    private static final String PHASED_AERCLOUD = "phased_aercloud";
    /** How opaque each of the phased aercloud's steps is, as a share of the cloud's own texture; the faintest first. */
    private static final float[] PHASED_ALPHAS = {0.15F, 0.25F, 0.35F, 0.45F, 0.55F, 0.65F, 0.75F, 0.85F};

    /**
     * The phased aercloud's look (see block/PhasedAercloudBlock): the Aether cloud model's six thin planes, seen from
     * outside and in, with one texture throughout, per cloud and step. The textures are faded copies of the clouds' own,
     * made as the game loads (see client/FadedSpriteSource), so the atlas lists a source per cloud rather than files.
     */
    private void phasedAercloud() {
        String template = AlteredAether.MOD_ID + ":block/" + PHASED_AERCLOUD;
        asset("models/block", AlteredAether.id(PHASED_AERCLOUD), cloudModel());
        JsonObject variants = new JsonObject();
        JsonArray sources = new JsonArray();
        for (PhasedAercloudBlock.Variant variant : PhasedAercloudBlock.Variant.values()) {
            String name = variant.getSerializedName();
            for (int fade = 0; fade <= PhasedAercloudBlock.MAX_FADE; fade++) {
                String model = PHASED_AERCLOUD + "/" + name + "_" + fade;
                asset("models/block", AlteredAether.id(model), model(template,
                        Map.of("cloud", AlteredAether.MOD_ID + ":block/phased/" + name + "_" + fade)));
                JsonObject entry = new JsonObject();
                entry.addProperty("model", AlteredAether.MOD_ID + ":block/" + model);
                variants.add("fade=" + fade + ",variant=" + name, entry);
            }
            JsonObject source = new JsonObject();
            source.addProperty("type", AlteredAether.MOD_ID + ":faded");
            source.addProperty("source", variant.texture().toString());
            source.addProperty("prefix", AlteredAether.MOD_ID + ":block/phased/" + name + "_");
            source.add("alphas", floats(PHASED_ALPHAS));
            sources.add(source);
        }
        JsonObject blockstate = new JsonObject();
        blockstate.add("variants", variants);
        asset("blockstates", AlteredAether.id(PHASED_AERCLOUD), blockstate);
        JsonObject atlas = new JsonObject();
        atlas.add("sources", sources);
        asset("atlases", ResourceLocation.withDefaultNamespace("blocks"), atlas);
    }

    /** The Aether's aercloud model with a single #cloud texture: a thin plane inside each face, drawn on both sides. */
    private static JsonObject cloudModel() {
        JsonArray elements = new JsonArray();
        // each face: its plane's corners, the face seen from inside it, and the uv that face is drawn with
        Object[][] planes = {
                {"up", new double[]{0, 15.998, 0}, new double[]{16, 16, 16}, "down", new double[]{0, 16, 16, 0}},
                {"down", new double[]{0, 0, 0}, new double[]{16, 0.002, 16}, "up", new double[]{0, 16, 16, 0}},
                {"north", new double[]{0, 0, 0}, new double[]{16, 16, 0.002}, "south", new double[]{16, 0, 0, 16}},
                {"south", new double[]{0, 0, 15.998}, new double[]{16, 16, 16}, "north", new double[]{16, 0, 0, 16}},
                {"west", new double[]{0, 0, 0}, new double[]{0.002, 16, 16}, "east", new double[]{16, 0, 0, 16}},
                {"east", new double[]{15.998, 0, 0}, new double[]{16, 16, 16}, "west", new double[]{16, 0, 0, 16}},
        };
        for (Object[] plane : planes) {
            String side = (String) plane[0];
            JsonObject outside = new JsonObject();
            outside.addProperty("cullface", side);
            outside.addProperty("texture", "#cloud");
            JsonObject inside = new JsonObject();
            inside.addProperty("cullface", side);
            inside.addProperty("texture", "#cloud");
            inside.add("uv", numbers((double[]) plane[4]));
            JsonObject faces = new JsonObject();
            faces.add(side, outside);
            faces.add((String) plane[3], inside);
            JsonObject element = new JsonObject();
            element.add("from", numbers((double[]) plane[1]));
            element.add("to", numbers((double[]) plane[2]));
            element.add("faces", faces);
            elements.add(element);
        }
        JsonObject textures = new JsonObject();
        textures.addProperty("particle", "#cloud");
        JsonObject json = new JsonObject();
        json.addProperty("parent", "minecraft:block/block");
        json.add("elements", elements);
        json.addProperty("render_type", "minecraft:translucent");
        json.add("textures", textures);
        return json;
    }

    /** The gravitite rework's items and raw block (see data/AAGravititeProvider); their art is placeholder. */
    private static final List<String> GRAVITITE_ITEMS = List.of("raw_gravitite", "enchanted_gravitite_ingot",
            "enchanted_gravitite_nugget", "crushed_raw_gravitite", "gravitite_dust", "small_gravitite_dust");
    private static final String RAW_GRAVITITE_BLOCK = "raw_gravitite_block";

    private void gravitite() {
        for (String item : GRAVITITE_ITEMS) {
            asset("models/item", AlteredAether.id(item), model("minecraft:item/generated",
                    Map.of("layer0", AlteredAether.MOD_ID + ":item/" + item)));
        }
        String block = AlteredAether.MOD_ID + ":block/" + RAW_GRAVITITE_BLOCK;
        asset("models/block", AlteredAether.id(RAW_GRAVITITE_BLOCK), model("minecraft:block/cube_all", Map.of("all", block)));
        asset("models/item", AlteredAether.id(RAW_GRAVITITE_BLOCK), model(block, Map.of()));
        JsonObject variant = new JsonObject();
        variant.addProperty("model", block);
        JsonObject variants = new JsonObject();
        variants.add("", variant);
        JsonObject blockstate = new JsonObject();
        blockstate.add("variants", variants);
        asset("blockstates", AlteredAether.id(RAW_GRAVITITE_BLOCK), blockstate);

        JsonObject condition = new JsonObject();
        condition.addProperty("condition", "minecraft:survives_explosion");
        JsonObject entry = new JsonObject();
        entry.addProperty("type", "minecraft:item");
        entry.addProperty("name", AlteredAether.MOD_ID + ":" + RAW_GRAVITITE_BLOCK);
        JsonObject pool = new JsonObject();
        pool.addProperty("rolls", 1);
        pool.addProperty("bonus_rolls", 0);
        pool.add("conditions", array(condition));
        pool.add("entries", array(entry));
        JsonObject loot = new JsonObject();
        loot.addProperty("type", "minecraft:block");
        loot.add("pools", array(pool));
        loot.addProperty("random_sequence", AlteredAether.MOD_ID + ":blocks/" + RAW_GRAVITITE_BLOCK);
        data("loot_table/blocks", AlteredAether.id(RAW_GRAVITITE_BLOCK), loot);
    }

    /**
     * Vanilla's cave vines, block for block: a crossed sprite with and without berries, dropping a berry if it has one.
     * The sprite is two crosses in one place: the leaves in greyscale, tinted by client/GleamVineColors to the leaves
     * the vine hangs from, and the untinted stem and berries over them.
     */
    private void gleamVines() {
        asset("models/block", AlteredAether.id(TINTED_CROSS), tintedCross());
        for (String vine : new String[]{GLEAM_VINES, GLEAM_VINES_PLANT}) {
            JsonObject variants = new JsonObject();
            for (boolean berries : new boolean[]{false, true}) {
                String model = vine + (berries ? "_lit" : "");
                // vanilla sets cave vines' cutout layer in code, as it does the campfire's
                asset("models/block", AlteredAether.id(model), cutout(model(AlteredAether.MOD_ID + ":block/" + TINTED_CROSS,
                        Map.of("leaves", AlteredAether.MOD_ID + ":block/" + model + "_leaves",
                                "overlay", AlteredAether.MOD_ID + ":block/" + model + "_overlay"))));
                JsonObject variant = new JsonObject();
                variant.addProperty("model", AlteredAether.MOD_ID + ":block/" + model);
                variants.add("berries=" + berries, variant);
            }
            JsonObject blockstate = new JsonObject();
            blockstate.add("variants", variants);
            asset("blockstates", AlteredAether.id(vine), blockstate);

            JsonObject properties = new JsonObject();
            properties.addProperty("berries", "true");
            JsonObject condition = new JsonObject();
            condition.addProperty("condition", "minecraft:block_state_property");
            condition.addProperty("block", AlteredAether.MOD_ID + ":" + vine);
            condition.add("properties", properties);
            JsonObject entry = new JsonObject();
            entry.addProperty("type", "minecraft:item");
            entry.addProperty("name", AlteredAether.MOD_ID + ":" + GLEAMBERRIES);
            JsonObject pool = new JsonObject();
            pool.addProperty("rolls", 1);
            pool.addProperty("bonus_rolls", 0);
            pool.add("conditions", array(condition));
            pool.add("entries", array(entry));
            JsonObject loot = new JsonObject();
            loot.addProperty("type", "minecraft:block");
            loot.add("pools", array(pool));
            loot.addProperty("random_sequence", AlteredAether.MOD_ID + ":blocks/" + vine);
            data("loot_table/blocks", AlteredAether.id(vine), loot);
        }
        asset("models/item", AlteredAether.id(GLEAMBERRIES), model("minecraft:item/generated",
                Map.of("layer0", AlteredAether.MOD_ID + ":item/" + GLEAMBERRIES)));

        // composts like glow berries
        JsonObject chance = new JsonObject();
        chance.addProperty("chance", 0.3F);
        JsonObject values = new JsonObject();
        values.add(AlteredAether.MOD_ID + ":" + GLEAMBERRIES, chance);
        JsonObject compostables = new JsonObject();
        compostables.addProperty("replace", false);
        compostables.add("values", values);
        data("data_maps/item", ResourceLocation.fromNamespaceAndPath("neoforge", "compostables"), compostables);
    }

    /** Vanilla's own: four facings, lit and unlit, turned about the vertical axis. */
    private void blockstate() {
        JsonObject variants = new JsonObject();
        String[] facings = {"south", "west", "north", "east"};
        for (int i = 0; i < facings.length; i++) {
            for (boolean lit : new boolean[]{false, true}) {
                JsonObject variant = new JsonObject();
                variant.addProperty("model", AlteredAether.MOD_ID + ":block/" + CAMPFIRE + (lit ? "" : "_off"));
                if (i > 0) {
                    variant.addProperty("y", i * 90);
                }
                variants.add("facing=" + facings[i] + ",lit=" + lit, variant);
            }
        }
        JsonObject json = new JsonObject();
        json.add("variants", variants);
        asset("blockstates", AlteredAether.id(CAMPFIRE), json);
    }

    /**
     * Vanilla's cross, twice over: #leaves with tint index 0, then #overlay untinted. The layers share no opaque pixels,
     * so the coplanar quads don't fight. Particles come from #leaves, so they take the tint too.
     */
    private static JsonObject tintedCross() {
        JsonObject json = new JsonObject();
        json.addProperty("ambientocclusion", false);
        JsonObject textures = new JsonObject();
        textures.addProperty("particle", "#leaves");
        json.add("textures", textures);
        JsonArray elements = new JsonArray();
        for (String texture : new String[]{"#leaves", "#overlay"}) {
            for (boolean northSouth : new boolean[]{true, false}) {
                JsonObject element = new JsonObject();
                element.add("from", numbers(northSouth ? 0.8 : 8, 0, northSouth ? 8 : 0.8));
                element.add("to", numbers(northSouth ? 15.2 : 8, 16, northSouth ? 8 : 15.2));
                JsonObject rotation = new JsonObject();
                rotation.add("origin", numbers(8, 8, 8));
                rotation.addProperty("axis", "y");
                rotation.addProperty("angle", 45);
                rotation.addProperty("rescale", true);
                element.add("rotation", rotation);
                element.addProperty("shade", false);
                JsonObject faces = new JsonObject();
                for (String side : northSouth ? new String[]{"north", "south"} : new String[]{"west", "east"}) {
                    JsonObject face = new JsonObject();
                    face.add("uv", numbers(0, 0, 16, 16));
                    face.addProperty("texture", texture);
                    if (texture.equals("#leaves")) {
                        face.addProperty("tintindex", 0);
                    }
                    faces.add(side, face);
                }
                element.add("faces", faces);
                elements.add(element);
            }
        }
        json.add("elements", elements);
        return json;
    }

    private static JsonArray numbers(double... values) {
        JsonArray array = new JsonArray();
        for (double value : values) {
            array.add(value);
        }
        return array;
    }

    private static JsonObject cutout(JsonObject model) {
        model.addProperty("render_type", "minecraft:cutout");
        return model;
    }

    /** A display transform for an item model. */
    private static JsonObject transform(float[] rotation, float[] translation, float scale) {
        JsonObject json = new JsonObject();
        json.add("rotation", floats(rotation));
        json.add("translation", floats(translation));
        json.add("scale", floats(new float[]{scale, scale, scale}));
        return json;
    }

    private static JsonArray floats(float[] values) {
        JsonArray array = new JsonArray();
        for (float value : values) {
            array.add(value);
        }
        return array;
    }

    private static JsonObject model(String parent, Map<String, String> textures) {
        JsonObject json = new JsonObject();
        json.addProperty("parent", parent);
        if (!textures.isEmpty()) {
            JsonObject map = new JsonObject();
            new TreeMap<>(textures).forEach(map::addProperty);
            json.add("textures", map);
        }
        return json;
    }

    private void loot() {
        JsonObject condition = new JsonObject();
        condition.addProperty("condition", "minecraft:survives_explosion");
        JsonObject entry = new JsonObject();
        entry.addProperty("type", "minecraft:item");
        entry.addProperty("name", AlteredAether.MOD_ID + ":" + CAMPFIRE);
        JsonObject pool = new JsonObject();
        pool.addProperty("rolls", 1);
        pool.add("conditions", array(condition));
        pool.add("entries", array(entry));
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:block");
        json.add("pools", array(pool));
        data("loot_table/blocks", AlteredAether.id(CAMPFIRE), json);
    }

    /** A campfire with ambrosium for coal and skyroot for wood. */
    private void recipe() {
        JsonObject key = new JsonObject();
        key.add("L", ingredientTag("aether:skyroot_logs"));
        key.add("S", ingredientTag("aether:skyroot_stick"));
        JsonObject shard = new JsonObject();
        shard.addProperty("item", "aether:ambrosium_shard");
        key.add("A", shard);
        JsonObject result = new JsonObject();
        result.addProperty("id", AlteredAether.MOD_ID + ":" + CAMPFIRE);
        result.addProperty("count", 1);
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:crafting_shaped");
        json.addProperty("category", "misc");
        json.add("key", key);
        json.add("pattern", array(" S ", "SAS", "LLL"));
        json.add("result", result);
        data("recipe", AlteredAether.id(CAMPFIRE), json);

        // Aether: Beyond Parity's campfire, which this one replaces, turns into ours (see BeyondParityCompat)
        JsonObject theirs = new JsonObject();
        theirs.addProperty("item", "aether_beyond_parity:ambrosium_campfire");
        JsonObject swap = new JsonObject();
        swap.addProperty("type", "minecraft:crafting_shapeless");
        swap.addProperty("category", "misc");
        swap.add("ingredients", array(theirs));
        swap.add("result", result);
        data("recipe", AlteredAether.id(CAMPFIRE + "_from_parity"), swap, "aether_beyond_parity");
    }

    /**
     * The whale whistle's models, and its recipe: a crook of holystone round a mouthpiece of enchanted gravitite (by the
     * Aether's tag, so an ingot with the gravitite rework on, the block with it off). While
     * it's blown it's held to the lips as a goat horn is, through the same "tooting" property and the same placing, its
     * texture lying the same way as the horn's, the mouthpiece at the bottom right.
     */
    private void whaleWhistle() {
        String texture = AlteredAether.MOD_ID + ":item/" + WHALE_WHISTLE;
        String tooting = "tooting_" + WHALE_WHISTLE;
        JsonObject held = model("minecraft:item/generated", Map.of("layer0", texture));
        JsonObject predicate = new JsonObject();
        predicate.addProperty("tooting", 1);
        JsonObject override = new JsonObject();
        override.add("predicate", predicate);
        override.addProperty("model", AlteredAether.MOD_ID + ":item/" + tooting);
        held.add("overrides", array(override));
        asset("models/item", AlteredAether.id(WHALE_WHISTLE), held);
        JsonObject blown = model("minecraft:item/generated", Map.of("layer0", texture));
        JsonObject display = new JsonObject();
        display.add("thirdperson_righthand", transform(new float[]{0, -125, 0}, new float[]{-1, 2, 2}, 0.5F));
        display.add("thirdperson_lefthand", transform(new float[]{0, 55, 0}, new float[]{-1, 2, 2}, 0.5F));
        display.add("firstperson_righthand", transform(new float[]{0, -55, -5}, new float[]{-1, -2.5F, -7.5F}, 1));
        display.add("firstperson_lefthand", transform(new float[]{0, 115, 5}, new float[]{0, -2.5F, -7.5F}, 1));
        blown.add("display", display);
        asset("models/item", AlteredAether.id(tooting), blown);
        JsonObject holystone = new JsonObject();
        holystone.addProperty("item", "aether:holystone");
        JsonObject gravitite = ingredientTag("aether:processed/gravitite");
        JsonObject key = new JsonObject();
        key.add("G", gravitite);
        key.add("H", holystone);
        JsonObject result = new JsonObject();
        result.addProperty("id", AlteredAether.MOD_ID + ":" + WHALE_WHISTLE);
        result.addProperty("count", 1);
        JsonObject json = new JsonObject();
        json.addProperty("type", "minecraft:crafting_shaped");
        json.addProperty("category", "equipment");
        json.add("key", key);
        json.add("pattern", array("HG ", " H ", "  H"));
        json.add("result", result);
        data("recipe", AlteredAether.id(WHALE_WHISTLE), json);
    }

    private static JsonObject ingredientTag(String tag) {
        JsonObject json = new JsonObject();
        json.addProperty("tag", tag);
        return json;
    }

    private static JsonArray array(Object... values) {
        JsonArray array = new JsonArray();
        for (Object value : values) {
            if (value instanceof String string) {
                array.add(string);
            } else {
                array.add((JsonObject) value);
            }
        }
        return array;
    }

    private void language() {
        Map<String, String> lang = new TreeMap<>();
        lang.put("itemGroup." + AlteredAether.MOD_ID, "Altered Aether");
        lang.put("block." + AlteredAether.MOD_ID + "." + CAMPFIRE, "Ambrosium Campfire");
        lang.put("block." + AlteredAether.MOD_ID + "." + GLEAM_VINES, "Gleam Vines");
        lang.put("block." + AlteredAether.MOD_ID + "." + GLEAM_VINES_PLANT, "Gleam Vines Plant");
        lang.put("item." + AlteredAether.MOD_ID + "." + GLEAMBERRIES, "Gleamberries");
        lang.put("block." + AlteredAether.MOD_ID + "." + PHASED_AERCLOUD, "Phased Aercloud");
        for (AABiomes.Entry biome : AABiomes.ALL) {
            lang.put("biome." + AlteredAether.MOD_ID + "." + biome.name(), title(biome.name()));
        }
        lang.put("entity." + AlteredAether.MOD_ID + ".tamed_aerwhale", "Aerwhale");
        lang.put("entity." + AlteredAether.MOD_ID + ".squall", "Squall");
        lang.put("item." + AlteredAether.MOD_ID + ".squall_spawn_egg", "Squall Spawn Egg");
        lang.put("message." + AlteredAether.MOD_ID + ".aerwhale.stay", "%s will circle here");
        lang.put("message." + AlteredAether.MOD_ID + ".aerwhale.wander", "%s will roam freely");
        lang.put("message." + AlteredAether.MOD_ID + ".aerwhale.follow", "%s will follow you");
        lang.put("message." + AlteredAether.MOD_ID + ".aerwhale.not_owner", "This aerwhale answers to someone else");
        lang.put("item." + AlteredAether.MOD_ID + "." + WHALE_WHISTLE, "Whale Whistle");
        lang.put("item." + AlteredAether.MOD_ID + "." + WHALE_WHISTLE + ".summons", "Summons %s");
        lang.put("item." + AlteredAether.MOD_ID + "." + WHALE_WHISTLE + ".an_aerwhale", "an aerwhale");
        lang.put("item." + AlteredAether.MOD_ID + "." + WHALE_WHISTLE + ".unlinked", "Use on an aerwhale you have tamed to link it");
        lang.put("message." + AlteredAether.MOD_ID + "." + WHALE_WHISTLE + ".linked", "%s will answer this whistle");
        lang.put("message." + AlteredAether.MOD_ID + "." + WHALE_WHISTLE + ".unlinked", "This whistle isn't linked to an aerwhale");
        lang.put("message." + AlteredAether.MOD_ID + "." + WHALE_WHISTLE + ".cant_hear", "Your whale can't hear you from here");
        lang.put("message." + AlteredAether.MOD_ID + "." + WHALE_WHISTLE + ".no_answer", "Your whale doesn't answer");
        lang.put("message." + AlteredAether.MOD_ID + "." + WHALE_WHISTLE + ".busy", "%s is carrying someone else");
        lang.put("message." + AlteredAether.MOD_ID + "." + WHALE_WHISTLE + ".no_room", "There doesn't seem to be room for your whale here");
        lang.put("subtitles." + AlteredAether.MOD_ID + ".item." + WHALE_WHISTLE + ".blow", "Whale Whistle calls");
        lang.put("key." + AlteredAether.MOD_ID + ".aerwhale_dive", "Dive Aerwhale");
        // Create's JEI page for bulk enchanting (see compat/jei); Create names the page's fan under its own namespace
        lang.put(AlteredAether.MOD_ID + ".recipe.fan_enchanting", "Bulk Enchanting");
        lang.put("create.recipe.fan_enchanting.fan", "Fan behind Ambrosium Campfire");
        lang.put(AlteredAether.MOD_ID + ".recipe.fan_poisoning", "Bulk Poisoning");
        lang.put("create.recipe.fan_poisoning.fan", "Fan behind Poison");
        lang.put("key." + AlteredAether.MOD_ID + ".aerwhale_eject", "Leap off Aerwhale");
        lang.put("key.categories." + AlteredAether.MOD_ID, "Altered Aether");
        lang.put("subtitles." + AlteredAether.MOD_ID + ".storm.incoming_lightning", "Lightning gathers");
        lang.put("item." + AlteredAether.MOD_ID + ".rumour_map.tempest_spires", "Rumour of a Tempest Crown");
        lang.put("item." + AlteredAether.MOD_ID + ".rumour_map.frozen_spire", "Rumour of a Frozen Spire");
        lang.put("item." + AlteredAether.MOD_ID + ".rumour_map.grand_cascade", "Rumour of a Grand Cascade");
        lang.put("item." + AlteredAether.MOD_ID + ".rumour_map.great_fracture", "Rumour of a Great Fracture");
        lang.put("item." + AlteredAether.MOD_ID + ".rumour_map.grandfather", "Rumour of the Grandfather");
        lang.put("item." + AlteredAether.MOD_ID + ".rumour_map.village_tree", "Rumour of a Village Tree");
        lang.put("item." + AlteredAether.MOD_ID + ".rumour_map.double_atoll", "Rumour of a Double Atoll");
        lang.put("item." + AlteredAether.MOD_ID + ".rumour_map.blazing_archwood_grove", "Rumour of a Blazing Archwood Grove");
        lang.put("item." + AlteredAether.MOD_ID + ".rumour_map.cascading_archwood_grove", "Rumour of a Cascading Archwood Grove");
        lang.put("item." + AlteredAether.MOD_ID + ".rumour_map.flashing_archwood_grove", "Rumour of a Flashing Archwood Grove");
        lang.put("item." + AlteredAether.MOD_ID + ".rumour_map.flourishing_archwood_grove", "Rumour of a Flourishing Archwood Grove");
        lang.put("item." + AlteredAether.MOD_ID + ".rumour_map.vexing_archwood_grove", "Rumour of a Vexing Archwood Grove");
        // the gravitite rework (see compat/GravititeRework); the Aether's block is now the ingots' storage block
        lang.put("item." + AlteredAether.MOD_ID + ".raw_gravitite", "Raw Gravitite");
        lang.put("item." + AlteredAether.MOD_ID + ".enchanted_gravitite_ingot", "Enchanted Gravitite Ingot");
        lang.put("item." + AlteredAether.MOD_ID + ".enchanted_gravitite_nugget", "Enchanted Gravitite Nugget");
        lang.put("item." + AlteredAether.MOD_ID + ".crushed_raw_gravitite", "Crushed Raw Gravitite");
        lang.put("item." + AlteredAether.MOD_ID + ".gravitite_dust", "Gravitite Dust");
        lang.put("item." + AlteredAether.MOD_ID + ".small_gravitite_dust", "Small Gravitite Dust");
        lang.put("block." + AlteredAether.MOD_ID + "." + RAW_GRAVITITE_BLOCK, "Block of Raw Gravitite");
        lang.put("block.aether.enchanted_gravitite", "Block of Enchanted Gravitite");
        lang.put("pack." + AlteredAether.MOD_ID + ".gravitite_rework", "Altered Aether: Gravitite Rework");
        lang.put("config.jade.plugin_" + AlteredAether.MOD_ID + ".gravitite_lift", "Enchanted gravitite lift");
        // Jade asserts (dev runs only) that every registered provider has a config name; a missing
        // one throws on the title screen and shows as "Resource reload failed".
        lang.put("config.jade.plugin_" + AlteredAether.MOD_ID + ".aether_jar", "Aether jar");
        lang.put("config.jade.plugin_" + AlteredAether.MOD_ID + ".squall_generator", "Squall generator");
        lang.put("config.jade.plugin_" + AlteredAether.MOD_ID + ".essence_orb", "Æ orb");
        lang.put("config.jade.plugin_" + AlteredAether.MOD_ID + ".essence_plinth", "Essence plinth");
        lang.put("config.jade.plugin_" + AlteredAether.MOD_ID + ".essence_capstone", "Essence capstone");
        lang.put("jade." + AlteredAether.MOD_ID + ".gravitite.lifting", "Unpowered: lifts");
        lang.put("jade." + AlteredAether.MOD_ID + ".gravitite.inert", "Powered: redstone stops its lift");
        AAAdvancementProvider.language(lang);
        AABoulderProvider.language(lang);
        AAStoneProvider.language(lang);
        AAGolemProvider.language(lang);
        AAElectricProvider.language(lang);
        AAEssenceProvider.language(lang);
        AASolarProvider.language(lang);
        AASailProvider.language(lang);
        JsonObject json = new JsonObject();
        lang.forEach(json::addProperty);
        asset("lang", AlteredAether.id("en_us"), json);
    }

    private static String title(String id) {
        StringBuilder out = new StringBuilder();
        for (String word : id.split("_")) {
            out.append(out.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }
}
