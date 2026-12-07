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
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.linc.alteredaether.AlteredAether;
import net.minecraft.data.PackOutput;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Spawn, exclusivity, climate and overworld-archwood biome modifiers. Optional-mod content carries a mod_loaded condition. */
public final class AABiomeModifierProvider extends JsonDataProvider {
    private static final String FOLDER = "neoforge/biome_modifier";
    private static final String IS_AETHER = "#aether:is_aether";

    public AABiomeModifierProvider(PackOutput output) {
        super(output, "biome modifiers");
    }

    @Override
    protected void generate() {
        JsonObject exclusive = new JsonObject();
        exclusive.addProperty("type", "altered_aether:aether_exclusive");
        exclusive.addProperty("aether_biomes", IS_AETHER);
        data(FOLDER, AlteredAether.id("aether_exclusive"), exclusive);

        // The basin fill runs in every Aether chunk, so a lake that strays over a biome border, ours or another
        // mod's, is still filled on both sides. Chunks with no basin nearby cost one cache lookup.
        JsonObject fill = new JsonObject();
        fill.addProperty("type", "neoforge:add_features");
        fill.addProperty("biomes", IS_AETHER);
        fill.addProperty("features", AAFeatureProvider.BASIN_FILL);
        fill.addProperty("step", "lakes");
        data(FOLDER, AlteredAether.id("basin_fill"), fill);
        // The rivers' fill likewise, right after the basins': a river runs through whatever biomes lie in its way, and
        // through the pools on it, whose water is in by then. Chunks with no river cost one cache lookup.
        JsonObject river = new JsonObject();
        river.addProperty("type", "neoforge:add_features");
        river.addProperty("biomes", IS_AETHER);
        river.addProperty("features", AAFeatureProvider.RIVER_FILL);
        river.addProperty("step", "lakes");
        data(FOLDER, AlteredAether.id("river_fill"), river);
        // The Aether's dungeons are placed at the last step, after the fill, and may open under a basin; the seal runs
        // after them at that step and plugs what they cut.
        JsonObject seal = new JsonObject();
        seal.addProperty("type", "neoforge:add_features");
        seal.addProperty("biomes", IS_AETHER);
        seal.addProperty("features", AAFeatureProvider.BASIN_SEAL);
        seal.addProperty("step", "top_layer_modification");
        data(FOLDER, AlteredAether.id("basin_seal"), seal);
        // The cloud sheet, then the cloud skirts round some of the tall Aether's Highlands islets, in every Aether
        // biome and last of all, so what lies under them is already in place. The rift is left out by the skirts'
        // field itself.
        JsonObject skirts = new JsonObject();
        skirts.addProperty("type", "neoforge:add_features");
        skirts.addProperty("biomes", IS_AETHER);
        JsonArray clouds = new JsonArray();
        clouds.add(AAFeatureProvider.CLOUD_SEA);
        clouds.add(AAFeatureProvider.CLOUD_SKIRT);
        skirts.add("features", clouds);
        skirts.addProperty("step", "top_layer_modification");
        data(FOLDER, AlteredAether.id("cloud_skirts"), skirts);
        // The essence sources, in every Aether chunk they fall in, last of all: they hang over what grew there.
        JsonObject orbs = new JsonObject();
        orbs.addProperty("type", "neoforge:add_features");
        orbs.addProperty("biomes", IS_AETHER);
        orbs.addProperty("features", AAFeatureProvider.ESSENCE_ORBS);
        orbs.addProperty("step", "top_layer_modification");
        data(FOLDER, AlteredAether.id("essence_orbs"), orbs);

        // Landmarks, like basins, are built in every Aether chunk they reach, whatever its biome. The builder runs
        // before all other decoration; what dresses them runs with the surface structures.
        JsonObject landmarks = new JsonObject();
        landmarks.addProperty("type", "neoforge:add_features");
        landmarks.addProperty("biomes", IS_AETHER);
        landmarks.addProperty("features", AAFeatureProvider.LANDMARK);
        landmarks.addProperty("step", "raw_generation");
        data(FOLDER, AlteredAether.id("landmarks"), landmarks);
        // The giant trees too: their crowns, bows and roots spill over biome borders.
        JsonObject groves = new JsonObject();
        groves.addProperty("type", "neoforge:add_features");
        groves.addProperty("biomes", IS_AETHER);
        groves.addProperty("features", AAFeatureProvider.GROVE);
        groves.addProperty("step", "raw_generation");
        data(FOLDER, AlteredAether.id("groves"), groves);
        // The roots hanging under the grove islands, once the giants' own roots are in.
        JsonObject hanging = new JsonObject();
        hanging.addProperty("type", "neoforge:add_features");
        hanging.addProperty("biomes", IS_AETHER);
        hanging.addProperty("features", AAFeatureProvider.HANGING_ROOTS);
        hanging.addProperty("step", "underground_decoration");
        data(FOLDER, AlteredAether.id("grove_hanging_roots"), hanging);
        JsonObject dressing = new JsonObject();
        dressing.addProperty("type", "neoforge:add_features");
        dressing.addProperty("biomes", IS_AETHER);
        JsonArray features = new JsonArray();
        for (String feature : AAFeatureProvider.LANDMARK_DECORATION) {
            features.add(feature);
        }
        dressing.add("features", features);
        dressing.addProperty("step", "surface_structures");
        data(FOLDER, AlteredAether.id("landmark_decoration"), dressing);

        // The hand-built camps and farms. They go in at the surface structures step, before the trees, so the young
        // trees grow round them; each group keeps to the biomes it belongs in.
        campModifier("aether_camp", AAFeatureProvider.CAMP, new JsonPrimitive(IS_AETHER));
        campModifier("blue_berry_farm", AAFeatureProvider.BERRY_FARM, strings("aether:skyroot_meadow",
                "aether:skyroot_forest", "altered_aether:aether_plateau"));
        campModifier("gleamberry_farm", AAFeatureProvider.GLEAMBERRY_FARM, strings("altered_aether:skyroot_cathedral",
                "altered_aether:nurselog_hollow"));

        // The atolls' lagoon life (and the rivers' tropical fish), in the biomes an atoll or a river can be in: every
        // Aether biome but our peaks, dunes, tundra and giant-tree biomes, where neither floats nor runs (an
        // atoll stands wherever the Highlands may float, BiomeGroups.HIGHLANDS; rivers keep clear of the groves). Their
        // spawn rules (see SpawnPlacementEvents) keep them to the lagoons and rivers, so all other water stays as it
        // was; leaving them out elsewhere spares those biomes' other water mobs a roll that always fails. Values
        // follow vanilla's warm ocean; each mob's category is its own.
        JsonObject notDry = new JsonObject();
        notDry.addProperty("type", "neoforge:not");
        notDry.add("value", strings("altered_aether:frozen_crags", "altered_aether:tempest_peaks",
                "altered_aether:shattered_rift", "altered_aether:windswept_dunes", "altered_aether:sky_tundra",
                "altered_aether:skyroot_cathedral", "altered_aether:nurselog_hollow", "altered_aether:shrouded_forest"));
        // (the archwood groves aren't named: they exist only with Ars Nouveau, and a missing one fails the whole list)
        JsonObject lagoonBiomes = new JsonObject();
        lagoonBiomes.addProperty("type", "neoforge:and");
        JsonArray lagoonParts = new JsonArray();
        lagoonParts.add(IS_AETHER);
        lagoonParts.add(notDry);
        lagoonBiomes.add("values", lagoonParts);
        JsonObject lagoon = new JsonObject();
        lagoon.addProperty("type", "neoforge:add_spawns");
        lagoon.add("biomes", lagoonBiomes);
        JsonArray spawners = new JsonArray();
        spawners.add(spawner("minecraft:tropical_fish", 25, 8, 8));
        spawners.add(spawner("minecraft:glow_squid", 10, 2, 4));
        lagoon.add("spawners", spawners);
        data(FOLDER, AlteredAether.id("spawns/lagoon_life"), lagoon);

        // Breezes only spawn standing on cold aerclouds (see SpawnPlacementEvents); the spawn cost keeps them rare.
        // Most Aether biomes have nothing else in the monster category, so weight barely matters there. The Shattered
        // Rift has its own entry: bigger groups and three times the crowding tolerance.
        JsonObject notRift = new JsonObject();
        notRift.addProperty("type", "neoforge:not");
        notRift.addProperty("value", "altered_aether:shattered_rift");
        JsonObject breezeBiomes = new JsonObject();
        breezeBiomes.addProperty("type", "neoforge:and");
        JsonArray breezeParts = new JsonArray();
        breezeParts.add(IS_AETHER);
        breezeParts.add(notRift);
        breezeBiomes.add("values", breezeParts);
        spawns("breeze", "breeze", breezeBiomes, "monster", 2, 2, 3, 1.0);
        spawns("breeze_rift", "breeze", new JsonPrimitive("altered_aether:shattered_rift"), "monster", 2, 3, 4, 3.0);
        spawns("naga_yagroot", "naga", List.of("deep_aether:yagroot_swamp"), "monster", 10, 1, 1, "mowziesmobs",
                "deep_aether");
        // With Deep Aether, cockatrices thin out across the Aether and gather in the yagroot swamps. They hold the
        // darkness category alone, so their spawn cost budget (a third of stock, two and a half times in the swamp) is
        // what sets the density.
        JsonObject notSwamp = new JsonObject();
        notSwamp.addProperty("type", "neoforge:not");
        notSwamp.addProperty("value", "deep_aether:yagroot_swamp");
        JsonObject elsewhere = new JsonObject();
        elsewhere.addProperty("type", "neoforge:and");
        JsonArray elsewhereParts = new JsonArray();
        elsewhereParts.add(IS_AETHER);
        elsewhereParts.add(notSwamp);
        elsewhere.add("values", elsewhereParts);
        scaleCost("cockatrice_rare", elsewhere, "aether:cockatrice", 0.35);
        scaleCost("cockatrice_yagroot", new JsonPrimitive("deep_aether:yagroot_swamp"), "aether:cockatrice", 2.5);

        // Lanterns are ambient mobs; the category is otherwise empty there, so their spawn cost sets the density.
        spawns("lantern", "lantern", List.of("#altered_aether:has_lanterns"), null, 5, 2, 4, "mowziesmobs");

        spawns("wilden_hunter_plateau", "wilden_hunter", List.of("altered_aether:aether_plateau"), "monster", 5, 1, 2,
                "ars_nouveau");
        spawns("wilden_hunter_flourishing", "wilden_hunter", List.of("altered_aether:flourishing_archwood_grove"),
                "monster", 2, 1, 1, "ars_nouveau");
        spawns("wilden_guardian_crags", "wilden_guardian", List.of("altered_aether:frozen_crags"), "monster", 8, 1, 2,
                "ars_nouveau");
        spawns("wilden_guardian_cascading", "wilden_guardian", List.of("altered_aether:cascading_archwood_grove"),
                "monster", 2, 1, 1, "ars_nouveau");
        spawns("wilden_stalker_vexing", "wilden_stalker", List.of("altered_aether:vexing_archwood_grove"), "monster",
                2, 1, 1, "ars_nouveau");
        spawns("wilden_stalker_yagroot", "wilden_stalker", List.of("deep_aether:yagroot_swamp"), "monster", 2, 1, 1,
                "ars_nouveau", "deep_aether");
        spawns("wilden_stalker_tempest", "wilden_stalker", List.of("altered_aether:tempest_peaks"), "monster", 3, 1, 1,
                "ars_nouveau");
        spawns("snuffle_crags", "snuffle", List.of("altered_aether:frozen_crags"), "creature", 14, 2, 4, "snuffles");
        // A rare herd among the aerglows; aether grass is in snuffles:snuffles_spawnable_on for them.
        spawns("snuffle_aerglow", "snuffle", List.of("deep_aether:aerglow_forest", "deep_aether:mystic_aerglow_forest"),
                "creature", 3, 2, 3, "snuffles", "deep_aether");

        familiars();

        data(FOLDER, AlteredAether.id("climate"), climate());

        // Pale sea-glass water for every Aether biome still on vanilla's default blue; themed waters are kept.
        JsonObject water = new JsonObject();
        water.addProperty("type", "altered_aether:water_color");
        water.addProperty("biomes", IS_AETHER);
        water.addProperty("from", 0x3F76E4);
        water.addProperty("water_color", 0x9AD4BE);
        water.addProperty("water_fog_color", 0x2B5A4E);
        data(FOLDER, AlteredAether.id("water_color"), water);

        // Ars Nouveau's archwood mix and Ars Elemental's flashing archwood, both added to #minecraft:is_overworld.
        // Our own Aether archwood placements live under our namespace and are untouched.
        JsonObject archwood = new JsonObject();
        archwood.addProperty("type", "altered_aether:overworld_archwood");
        archwood.addProperty("biomes", "#minecraft:is_overworld");
        JsonArray archwoods = new JsonArray();
        archwoods.add("ars_nouveau:placed_mixed_archwoods");
        archwoods.add("ars_elemental:flashing_archwood");
        archwoods.add("ars_elemental:common_flashing_archwood");
        archwood.add("features", archwoods);
        data(FOLDER, AlteredAether.id("overworld_archwood"), archwood, "ars_nouveau");
    }

    /**
     * Ars familiars spawn in their groves like passive animals, through the Aether spawn rules in
     * SpawnPlacementEvents, on top of the population placed at generation. Categories come from the entities.
     */
    private void familiars() {
        List<String> anGroves = List.of("blazing", "cascading", "flourishing", "vexing");
        spawns("familiars/starbuncle", "starbuncle",
                anGroves.stream().map(g -> "altered_aether:" + g + "_archwood_grove").toList(), null, 6, 2, 3,
                "ars_nouveau");
        spawns("familiars/starbuncle_flashing", "starbuncle", List.of("altered_aether:flashing_archwood_grove"), null,
                6, 2, 3, "ars_nouveau", "ars_elemental");
        spawns("familiars/drygmy_flourishing", "drygmy", List.of("altered_aether:flourishing_archwood_grove"), null,
                4, 1, 2, "ars_nouveau");
        spawns("familiars/drygmy_plateau", "drygmy", List.of("altered_aether:aether_plateau"), null, 2, 1, 2,
                "ars_nouveau");
        spawns("familiars/whirlisprig", "whirlisprig", List.of("altered_aether:flourishing_archwood_grove"), null,
                4, 1, 2, "ars_nouveau");
        spawns("familiars/alakarkinos", "alakarkinos", List.of("altered_aether:cascading_archwood_grove"), null,
                3, 1, 1, "ars_nouveau");
        for (String grove : anGroves) {
            spawns("familiars/" + grove + "_weald_walker", grove + "_weald_walker",
                    List.of("altered_aether:" + grove + "_archwood_grove"), null, 2, 1, 1, "ars_nouveau");
        }
        spawns("familiars/flashing_weald_walker", "flashing_weald_walker",
                List.of("altered_aether:flashing_archwood_grove"), null, 2, 1, 1, "ars_nouveau", "ars_elemental");
        spawns("familiars/flashjack", "flashjack", List.of("altered_aether:flashing_archwood_grove"), null, 5, 2, 3,
                "ars_nouveau", "ars_elemental");
        spawns("familiars/siren", "siren", List.of("altered_aether:cascading_archwood_grove"), null, 4, 1, 1,
                "ars_nouveau", "ars_elemental");
    }

    /** Scales a mob's spawn cost budget in the given biomes; Deep Aether only. */
    private void scaleCost(String file, JsonElement biomes, String mob, double multiplier) {
        JsonObject json = new JsonObject();
        json.addProperty("type", "altered_aether:scale_spawn_cost");
        json.add("biomes", biomes);
        json.addProperty("mob", mob);
        json.addProperty("budget_multiplier", multiplier);
        data(FOLDER, AlteredAether.id("spawns/" + file), json, "deep_aether");
    }

    private void campModifier(String name, String feature, JsonElement biomes) {
        JsonObject json = new JsonObject();
        json.addProperty("type", "neoforge:add_features");
        json.add("biomes", biomes);
        json.addProperty("features", feature);
        json.addProperty("step", "surface_structures");
        data(FOLDER, AlteredAether.id("camps/" + name), json);
    }

    private static JsonArray strings(String... values) {
        JsonArray array = new JsonArray();
        for (String value : values) {
            array.add(value);
        }
        return array;
    }

    private static JsonObject spawner(String type, int weight, int min, int max) {
        JsonObject json = new JsonObject();
        json.addProperty("type", type);
        json.addProperty("weight", weight);
        json.addProperty("minCount", min);
        json.addProperty("maxCount", max);
        return json;
    }

    /** {@code category} may be null to use the entity's own. */
    private void spawns(String file, String mob, List<String> biomes, String category, int weight, int min, int max,
                        String... requiredMods) {
        JsonElement set;
        if (biomes.size() == 1) {
            set = new JsonPrimitive(biomes.getFirst());
        } else {
            JsonArray list = new JsonArray();
            biomes.forEach(list::add);
            set = list;
        }
        spawns(file, mob, set, category, weight, min, max, 1.0, requiredMods);
    }

    /** As above, with any biome holder set and a multiplier on the configured energy budget. */
    private void spawns(String file, String mob, JsonElement biomes, String category, int weight, int min, int max,
                        double budgetScale, String... requiredMods) {
        JsonObject json = new JsonObject();
        json.addProperty("type", "altered_aether:configured_spawns");
        json.add("biomes", biomes);
        json.addProperty("mob", mob);
        if (category != null) {
            json.addProperty("category", category);
        }
        json.addProperty("weight", weight);
        json.addProperty("min_count", min);
        json.addProperty("max_count", max);
        if (budgetScale != 1.0) {
            json.addProperty("budget_scale", budgetScale);
        }
        data(FOLDER, AlteredAether.id("spawns/" + file), json, requiredMods);
    }

    /**
     * Temperatures and downfall matched to comparable overworld biomes, replacing the 0.8 / 0.0 placeholder every
     * stock Aether and Deep Aether biome shares. Keyed by id, so Deep Aether's entries are inert without it.
     * Below 0.15, less 0.00125 per block above Y 80, exposed water freezes even in a biome with no rain or snow, and
     * islands reach well past Y 200: nothing here should be under about 0.45.
     */
    private static JsonObject climate() {
        Map<String, float[]> values = new LinkedHashMap<>();
        values.put("aether:skyroot_forest", new float[]{0.65f, 0.8f});
        values.put("aether:skyroot_grove", new float[]{0.5f, 0.8f});
        values.put("aether:skyroot_meadow", new float[]{0.45f, 0.8f});
        values.put("aether:skyroot_woodland", new float[]{0.65f, 0.8f});
        values.put("deep_aether:aerglow_forest", new float[]{0.5f, 0.8f});
        values.put("deep_aether:aerlavender_fields", new float[]{0.45f, 0.8f});
        values.put("deep_aether:blue_aerglow_forest", new float[]{0.5f, 0.8f});
        values.put("deep_aether:cloud", new float[]{0.45f, 0.5f});
        values.put("deep_aether:golden_grove", new float[]{0.5f, 0.65f});
        values.put("deep_aether:golden_heights", new float[]{0.95f, 0.3f});
        values.put("deep_aether:luminescent_forest", new float[]{0.9f, 0.9f});
        values.put("deep_aether:mystic_aerglow_forest", new float[]{0.5f, 0.8f});
        values.put("deep_aether:overgrown_cloud", new float[]{0.95f, 0.3f});
        values.put("deep_aether:yagroot_swamp", new float[]{0.75f, 0.9f});

        JsonObject climates = new JsonObject();
        values.forEach((biome, v) -> {
            JsonObject c = new JsonObject();
            c.addProperty("temperature", v[0]);
            c.addProperty("downfall", v[1]);
            climates.add(biome, c);
        });
        JsonObject json = new JsonObject();
        json.addProperty("type", "altered_aether:climate");
        json.add("climates", climates);
        return json;
    }
}
