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
package com.linc.alteredaether.config;

import com.linc.alteredaether.compat.AddedMob;
import com.linc.alteredaether.entity.AerwhaleMode;
import com.linc.alteredaether.worldgen.AABiomes;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Common config. It is read before biome modifiers apply and before worlds generate, so everything worldgen-facing
 * lives here. Values that shape terrain only affect chunks generated after a change.
 */
public final class AACommonConfig {
    public static final ModConfigSpec SPEC;

    /** The comment on a setting that moved to {@link AAServerConfig}. */
    private static final String[] MOVED_TO_SERVER = {
            "Moved to each world's serverconfig/altered_aether-server.toml, which the server sends to its players.",
            "Kept here only so a value set before the move carries over into a new world's server config."};

    // [region]
    public static final IntValue REGION_WEIGHT;
    public static final Map<String, BooleanValue> BIOME_ENABLED = new LinkedHashMap<>();

    // [terrain]
    public static final DoubleValue REGION_FALLOFF;
    public static final DoubleValue CRAG_STRENGTH;
    public static final DoubleValue TEMPEST_STRENGTH;
    public static final IntValue PLATEAU_TERRACE_HEIGHT;
    public static final DoubleValue RIFT_FRACTURE_SIZE;
    public static final DoubleValue RIFT_DRIFT;
    public static final DoubleValue DUNE_HEIGHT;
    public static final DoubleValue DUNE_WIND_DIRECTION;
    public static final DoubleValue ATOLL_SIZE;
    public static final DoubleValue ATOLL_CHEST_CHANCE;
    public static final DoubleValue LANDMARK_RARITY;
    public static final BooleanValue CLOUD_SKIRTS;
    public static final DoubleValue CLOUD_SKIRT_BREEZE_CHANCE;
    public static final BooleanValue CLOUD_SEA;
    public static final DoubleValue CLOUD_SEA_BREEZE_CHANCE;
    public static final DoubleValue GIANT_SPACING;
    public static final DoubleValue GOLDEN_HEART_CHANCE;
    public static final DoubleValue DEEP_AETHER_WOOD_CHANCE;
    public static final DoubleValue CAMP_CHANCE;
    public static final DoubleValue CAMP_SITE_CHANCE;
    public static final DoubleValue TREE_BURROW_CHANCE;
    public static final DoubleValue SECRET_CHANCE;
    public static final DoubleValue TENDED_FRACTION;
    public static final DoubleValue UNDER_ROOT_CHANCE;
    public static final DoubleValue HANGING_ROOTS;
    public static final DoubleValue GLEAM_VINES;
    public static final DoubleValue MIRE_CHANCE;
    public static final DoubleValue UNDERSTORY;
    public static final DoubleValue MIRE_SIZE;
    public static final DoubleValue SPRING_STUMP_CHANCE;
    public static final DoubleValue RUIN_CHANCE;
    public static final DoubleValue STONE_HEAD_CHANCE;
    public static final DoubleValue VILLAGE_NITWIT_CHANCE;
    public static final DoubleValue VILLAGE_MIRE_CHANCE;
    public static final DoubleValue FLOODED_CRATER_CHANCE;
    public static final DoubleValue GROVE_BREAK_CHANCE;
    public static final DoubleValue GROVE_CHASM_SHARE;

    // [basins]
    public static final Map<String, BooleanValue> BASIN_ENABLED = new LinkedHashMap<>();
    public static final Map<String, DoubleValue> BASIN_RARITY = new LinkedHashMap<>();
    public static final DoubleValue WATERFALL_FREQUENCY;
    public static final DoubleValue CORAL_DENSITY;

    // [features]
    public static final Map<String, DoubleValue> FEATURE_DENSITY = new LinkedHashMap<>();
    public static final DoubleValue FAMILIAR_DENSITY;

    // [spawns]
    public static final Map<String, MobSettings> MOBS = new LinkedHashMap<>();

    // [climate]
    public static final BooleanValue CLIMATE_FIX;

    // [storms]
    public static final BooleanValue STORMS_ENABLED;
    public static final IntValue STORM_CHECK_INTERVAL;
    public static final DoubleValue STORM_STRIKE_CHANCE;
    public static final DoubleValue STORM_FIELD_SCALE;
    public static final DoubleValue STORM_DRIFT_SPEED;
    public static final IntValue STORM_MIN_RADIUS;
    public static final IntValue STORM_MAX_RADIUS;
    public static final DoubleValue STORM_DIRECT_HIT_CHANCE;
    public static final IntValue STORM_MAX_STRIKES_PER_TICK;
    public static final IntValue STORM_WARNING_TICKS;
    public static final DoubleValue STORM_EXPLOSION_POWER;
    public static final BooleanValue STORM_EXPLOSION_FIRE;
    public static final BooleanValue STORM_RESPECT_MOB_GRIEFING;
    public static final BooleanValue STORM_SCORCH;
    public static final BooleanValue STORM_LIGHTNING_RODS;
    public static final DoubleValue STORM_METAL_STRIKE_CHANCE;
    public static final BooleanValue STORM_COPPER_STRIKES;
    public static final DoubleValue BOULDER_INTERVAL_MINUTES;
    public static final IntValue BOULDER_MAX_ACTIVE;
    public static final DoubleValue BOULDER_DAMAGE;
    public static final DoubleValue PHASED_AERCLOUD_SECONDS;
    public static final IntValue STORM_PLAYER_WARNING_TICKS;
    public static final IntValue STORM_PLAYER_COOLDOWN_MIN;
    public static final IntValue STORM_PLAYER_COOLDOWN_MAX;

    // [aerwhales]
    public static final BooleanValue AERWHALE_USE_DEEP_AETHER;
    public static final BooleanValue AERWHALE_TAMING;
    public static final IntValue AERWHALE_TEMPER_PER_SWET;
    public static final IntValue AERWHALE_TEMPER_PER_ENCHANTED_BERRY;
    public static final IntValue AERWHALE_TEMPER_PER_BUCK;
    public static final IntValue AERWHALE_BREEDING_COOLDOWN;
    public static final IntValue AERWHALE_GROWTH_TIME;

    // [gravitite_golem]
    public static final IntValue GOLEM_RANGE;
    public static final IntValue LEGACY_GOLEM_MAX_NETWORK;
    public static final IntValue GOLEM_MAX_LINKS;
    public static final IntValue GOLEM_MAX_SLOTS;
    public static final IntValue GOLEM_MOVE_TICKS;
    public static final IntValue GOLEM_MAX_IN_FLIGHT;
    public static final IntValue GOLEM_SCAN_INTERVAL;
    public static final DoubleValue GOLEM_REPEL_RADIUS;
    public static final DoubleValue GOLEM_REPEL_MOBS;
    public static final DoubleValue GOLEM_REPEL_PLAYERS;
    public static final IntValue GOLEM_REPEL_COOLDOWN;
    public static final IntValue GOLEM_SORT_DELAY;
    public static final IntValue GOLEM_MAJORITY_TOLERANCE;
    public static final DoubleValue GOLEM_MIN_GROUP_FILL;
    public static final IntValue GOLEM_BULK_MIN_STACKS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> GOLEM_AETHER_NAMESPACES;
    public static final IntValue GOLEM_MAX_MOVE;

    // [tall_mode]
    public static final ModConfigSpec.ConfigValue<List<? extends String>> TALL_MODE_EXCLUSIONS;

    // [gravitite]
    public static final BooleanValue GRAVITITE_REWORK;

    // [electricity]
    public static final IntValue JAR_CAPACITY;
    public static final IntValue JAR_STRIKE_CHARGE;
    public static final IntValue JAR_OUTPUT;
    public static final IntValue JAR_INPUT;
    public static final IntValue JAR_MAX_WIDTH;
    public static final IntValue JAR_MAX_LENGTH;
    public static final IntValue COPPER_MAX_BLOCKS;
    public static final DoubleValue COPPER_DRAIN;
    public static final DoubleValue ZAP_DAMAGE;
    public static final DoubleValue LIVE_ROD_DAMAGE;
    public static final DoubleValue GENERATOR_CHARGE_EFFICIENCY;
    public static final IntValue GENERATOR_FE_COST;
    public static final IntValue GENERATOR_ZAP_INTERVAL;
    public static final IntValue WHEEL_FE_AT_MAX_RPM;
    public static final IntValue WHEEL_MIN_CONSUMPTION;
    public static final IntValue WHEEL_STRESS_PER_RPM;
    public static final DoubleValue LEGACY_STATIC_BOOTS_FALL;
    public static final DoubleValue LEGACY_STATIC_BOOTS_JUMP;
    public static final DoubleValue LEGACY_STATIC_BOOTS_KNOCKBACK;

    // [solar]
    public static final IntValue SOLAR_MIRRORS_PER_BOILER;
    public static final IntValue SOLAR_HEAT_PER_BLOCK;
    public static final IntValue SOLAR_STEAM_PER_HEAT;
    public static final IntValue SOLAR_MAX_RADIUS;
    public static final DoubleValue SOLAR_RADIUS_PER_HEIGHT;
    public static final DoubleValue SOLAR_FULL_SUN_ANGLE;
    public static final DoubleValue SOLAR_RAIN_FACTOR;
    public static final DoubleValue SOLAR_THUNDER_FACTOR;
    public static final IntValue SOLAR_RAYCASTS_PER_TICK;

    // [essence]
    public static final IntValue CHANNEL_MIN_FLOW;
    public static final IntValue CHANNEL_MAX_FLOW;
    public static final IntValue WELLSPRING_MIN_FLOW;
    public static final IntValue WELLSPRING_MAX_FLOW;
    public static final DoubleValue ESSENCE_BREATH;
    public static final IntValue ESSENCE_BREATH_TICKS;
    public static final DoubleValue CHANNEL_CHANCE;
    public static final IntValue MAX_ROD_JARS;
    public static final IntValue CHANNEL_REGEN_TICKS;
    public static final IntValue WELLSPRING_REGEN_TICKS;
    public static final IntValue ESSENCE_REPAIR_TICKS;
    public static final IntValue PHIAL_TICKS;
    public static final IntValue LEGACY_DOWSING_RANGE;

    // [compat]
    public static final Map<String, BooleanValue> COMPAT_ENABLED = new LinkedHashMap<>();
    public static final BooleanValue DISABLE_BEYOND_PARITY_CAMPFIRE;
    public static final BooleanValue DEEP_AETHER_FALLBACKS;
    public static final BooleanValue DISABLE_COCKATRICE_REBALANCE;
    public static final BooleanValue DISABLE_OVERWORLD_ARCHWOOD;
    public static final BooleanValue DEFER_STUCK_UNLOADS;

    public static final List<String> BASIN_TYPES =
            List.of("pool", "deep_lake", "cascading_lake", "frozen_pool", "poison_pool", "atoll_lagoon", "lake",
                    "poison_lake", "frozen_lake", "river", "creek");
    public static final List<String> FEATURE_FAMILIES =
            List.of("boulders", "copper_spikes", "aerclouds", "rift_debris", "totems", "ruins", "craters",
                    "dried_ghast_fields", "snow_drifts", "hanging_chains", "vegetation", "ancient_boulders");
    public static final List<String> COMPAT_MODS =
            List.of("ars_nouveau", "ars_elemental", "deep_aether", "aether_overworld_ores", "create", "oreganized",
                    "dried_ghast", "snuffles", "mowziesmobs", "integrated_villages", "immersiveengineering",
                    "aether_beyond_parity", "oritech", "sable", "simulated", "ftbchunks");

    /** Per-mob spawn settings. */
    public record MobSettings(BooleanValue enabled, BooleanValue aetherExclusive, DoubleValue weightMultiplier,
                              IntValue minGroup, IntValue maxGroup, DoubleValue charge, DoubleValue energyBudget) {
    }

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("Altered Aether's own TerraBlender region in the Aether.").push("region");
        REGION_WEIGHT = b.comment("Region weight. Deep Aether's main region defaults to 15, Aeroblender's default region to 10.")
                .defineInRange("weight", 12, 0, 1000);
        b.comment("Turn individual biomes off. A disabled biome's climate window falls back to the stock skyroot",
                        "biome it was cut from. Archwood groves also need Ars Nouveau (and the flashing grove Ars Elemental).")
                .push("biomes");
        for (AABiomes.Entry biome : AABiomes.ALL) {
            BIOME_ENABLED.put(biome.name(), b.define(biome.name(), true));
        }
        b.pop();
        b.pop();

        b.comment("Landform shaping. Only affects newly generated chunks.").push("terrain");
        REGION_FALLOFF = b.comment("Blocks over which our landforms fade out toward the edge of our region.")
                .defineInRange("region_falloff", 48.0, 8.0, 256.0);
        CRAG_STRENGTH = b.comment("Frozen Crags ridge sharpness.").defineInRange("crag_strength", 1.0, 0.0, 3.0);
        TEMPEST_STRENGTH = b.comment("Tempest Peaks spire sharpness and height.")
                .defineInRange("tempest_strength", 1.0, 0.0, 3.0);
        PLATEAU_TERRACE_HEIGHT = b.comment("Height of each terrace step on Aether Plateau mesas, in blocks. 0 disables",
                        "terracing.")
                .defineInRange("plateau_terrace_height", 8, 0, 32);
        RIFT_FRACTURE_SIZE = b.comment("Shattered Rift slab size multiplier.")
                .defineInRange("rift_fracture_size", 1.0, 0.25, 4.0);
        RIFT_DRIFT = b.comment("How far Shattered Rift slabs are displaced and tilted, as a multiplier.")
                .defineInRange("rift_drift", 1.0, 0.0, 3.0);
        DUNE_HEIGHT = b.comment("Windswept Dunes ridge height multiplier.").defineInRange("dune_height", 1.0, 0.0, 3.0);
        DUNE_WIND_DIRECTION = b.comment("Prevailing wind over the dunes, in degrees clockwise from north.")
                .defineInRange("dune_wind_direction", 60.0, 0.0, 360.0);
        ATOLL_SIZE = b.comment("Atoll size multiplier.").defineInRange("atoll_size", 1.0, 0.5, 2.0);
        ATOLL_CHEST_CHANCE = b.comment("Chance an atoll hides a chest of bronze dungeon loot on its lagoon's bed. A double atoll",
                        "always hides one, of silver dungeon loot and often a heart of the sea.")
                .defineInRange("atoll_chest_chance", 0.35, 0.0, 1.0);
        LANDMARK_RARITY = b.comment("Multiplier on how rare landmarks are. Higher is rarer, 0 disables them.")
                .defineInRange("landmark_rarity", 1.0, 0.0, 10.0);
        CLOUD_SKIRTS = b.comment("Collars of cold aercloud round about one in five of the Highlands' islets, in the tall",
                        "Aether only. Not in the Shattered Rift.")
                .define("cloud_skirts", true);
        CLOUD_SKIRT_BREEZE_CHANCE = b.comment("Share of the breezes that would spawn on a cloud skirt that do. The skirts",
                        "are wide, so all of them would bring swarms.")
                .defineInRange("cloud_skirt_breeze_chance", 0.25, 0.0, 1.0);
        CLOUD_SEA = b.comment("The sheet of cold aercloud at about y -35..-8 under the tall Aether's plain islands. Off leaves",
                        "open sky below the islands.")
                .define("cloud_sea", true);
        CLOUD_SEA_BREEZE_CHANCE = b.comment("Share of the breezes that would spawn on the cloud sheet that do.")
                .defineInRange("cloud_sea_breeze_chance", 0.25, 0.0, 1.0);
        b.pop();

        b.comment("The giant trees of the Skyroot Cathedral and Nurselog Hollow. Only affects newly generated chunks.")
                .push("groves");
        GIANT_SPACING = b.comment("Spacing between giant trees, as a multiplier. Lower packs them closer.")
                .defineInRange("giant_spacing", 1.0, 0.6, 3.0);
        GOLDEN_HEART_CHANCE = b.comment("Chance a fallen colossus or colossal stump hides golden oak heartwood.")
                .defineInRange("golden_heart_chance", 0.08, 0.0, 1.0);
        DEEP_AETHER_WOOD_CHANCE = b.comment("With Deep Aether, the share of grove colonies grown from its woods",
                        "(roseroot, blue roseroot, cruderoot, conberry and sunroot, in both biomes) instead of skyroot.")
                .defineInRange("deep_aether_wood_chance", 0.35, 0.0, 1.0);
        CAMP_CHANCE = b.comment("Chance a hollow, alcove or clearing holds a pilgrims' camp round an ambrosium campfire.")
                .defineInRange("camp_chance", 0.15, 0.0, 1.0);
        CAMP_SITE_CHANCE = b.comment("Share of the sites chosen for the hand-built camps and farms (wayfarers' camps, blue berry",
                        "farms, the gleamberry farm) that are used. They are few and far between already; 0 turns them off.")
                .defineInRange("camp_site_chance", 1.0, 0.0, 1.0);
        TREE_BURROW_CHANCE = b.comment("Chance a giant whose trunk is thick enough has a burrow set into its side: a",
                        "furnished room, entered from the ground. 0 turns them off.")
                .defineInRange("tree_burrow_chance", 0.1, 0.0, 1.0);
        SECRET_CHANCE = b.comment("Chance a giant hides a chest in a secret spot: a sealed log section, a burl, a stump,",
                        "a nest at the top of a trunk.")
                .defineInRange("secret_chance", 0.10, 0.0, 1.0);
        TENDED_FRACTION = b.comment("Share of trails and camps still tended: lamps lit and campfires burning. The rest",
                        "are forgotten, their posts bare and their trails grown over.")
                .defineInRange("tended_fraction", 0.55, 0.0, 1.0);
        UNDER_ROOT_CHANCE = b.comment("Chance a giant sends a great root out through the underside of its island.")
                .defineInRange("under_root_chance", 0.5, 0.0, 1.0);
        HANGING_ROOTS = b.comment("Density of the roots hanging under the grove islands, as a multiplier. 0 disables them.")
                .defineInRange("hanging_roots", 1.0, 0.0, 4.0);
        GLEAM_VINES = b.comment("Density of the gleam vines hanging from the Skyroot Cathedral's canopy, as a multiplier.",
                        "0 disables them.")
                .defineInRange("gleam_vines", 1.0, 0.0, 4.0);
        MIRE_CHANCE = b.comment("Chance a living Skyroot Cathedral giant stands in a shallow swamp lake, on an islet of",
                        "its own. Neighbouring lakes may join. 0 disables them.")
                .defineInRange("mire_chance", 0.17, 0.0, 1.0);
        MIRE_SIZE = b.comment("Size of the swamp lakes round the giants, as a multiplier. The grid spacing caps it.")
                .defineInRange("mire_size", 1.0, 0.5, 1.5);
        SPRING_STUMP_CHANCE = b.comment("Chance a colossal stump in the Nurselog Hollow holds a spring: a brimming pool in",
                        "its hollow heart, streams down its flanks and a mire choked with roots round its foot.")
                .defineInRange("spring_stump_chance", 0.3, 0.0, 1.0);
        RUIN_CHANCE = b.comment("Chance each candidate spot in the groves holds a ruin: a cottage shell, a broken keep",
                        "or a ring of standing stones. Sites too steep or under a giant are skipped anyway.")
                .defineInRange("ruin_chance", 0.75, 0.0, 1.0);
        STONE_HEAD_CHANCE = b.comment("Chance each (very sparse) candidate spot on the Aether Plateau holds a group of one",
                        "to three great stone heads, about one spot in every sixteen-chunk cell.")
                .defineInRange("stone_head_chance", 0.5, 0.0, 1.0);
        VILLAGE_NITWIT_CHANCE = b.comment("Chance one nitwit still lives in a deserted village tree, the only one who",
                        "never left.")
                .defineInRange("village_nitwit_chance", 0.3, 0.0, 1.0);
        VILLAGE_MIRE_CHANCE = b.comment("Chance a deserted village tree stands in a broad swamp lake, the ruins round it on",
                        "islets of their own. Only where the ground will hold one.")
                .defineInRange("village_mire_chance", 0.5, 0.0, 1.0);
        FLOODED_CRATER_CHANCE = b.comment("Chance the crater a fallen colossus tore out with its roots has filled with water",
                        "and mud.")
                .defineInRange("flooded_crater_chance", 0.4, 0.0, 1.0);
        GROVE_BREAK_CHANCE = b.comment("Chance each 320-block cell tries for a break in a Nurselog Hollow island, where a",
                        "piece has cracked away and drifted, a fallen giant across the gap. Only suitable spots are used.")
                .defineInRange("grove_break_chance", 0.6, 0.0, 1.0);
        GROVE_CHASM_SHARE = b.comment("Share of those breaks that are a crack right across an island rather than a bite",
                        "out of its edge. Few spots suit one.")
                .defineInRange("grove_chasm_share", 0.15, 0.0, 1.0);
        UNDERSTORY = b.comment("Density of the young skyroots and ground cover between the giants, as a multiplier.",
                        "0 leaves the ground between them bare.")
                .defineInRange("understory", 1.0, 0.0, 2.0);
        b.pop();

        b.comment("Lakes, pools, lagoons and waterfalls.").push("basins");
        for (String type : BASIN_TYPES) {
            b.push(type);
            BASIN_ENABLED.put(type, b.define("enabled", true));
            BASIN_RARITY.put(type, b.comment("Rarity multiplier. Higher is rarer.")
                    .defineInRange("rarity", 1.0, 0.1, 10.0));
            b.pop();
        }
        WATERFALL_FREQUENCY = b.comment("Waterfall frequency multiplier. 0 disables waterfalls.")
                .defineInRange("waterfall_frequency", 1.0, 0.0, 10.0);
        CORAL_DENSITY = b.comment("Atoll lagoon reef density multiplier.").defineInRange("coral_density", 1.0, 0.0, 4.0);
        b.pop();

        b.comment("Density multipliers for decoration families. 0 disables a family, 2 doubles it.").push("features");
        for (String family : FEATURE_FAMILIES) {
            FEATURE_DENSITY.put(family, b.defineInRange(family, 1.0, 0.0, 10.0));
        }
        FAMILIAR_DENSITY = b.comment("Population multiplier for mobs placed at world generation (familiars, fire minions, sentries).")
                .defineInRange("familiar_density", 1.0, 0.0, 10.0);
        b.pop();

        b.comment("Mobs from other mods (and vanilla) brought into the Aether. Entries for mods that aren't loaded are ignored.",
                        "aether_exclusive removes that mob's natural spawns from every biome outside #aether:is_aether.",
                        "It does not touch spawners, summons or rituals. Ars familiars also get a population placed at world",
                        "generation; features.familiar_density scales that, the settings here scale their natural spawns.")
                .push("spawns");
        for (AddedMob mob : AddedMob.ALL) {
            b.comment(mob.entityId()).push(mob.key());
            MOBS.put(mob.key(), new MobSettings(
                    b.define("enabled", true),
                    b.define("aether_exclusive", mob.exclusiveDefault()),
                    b.comment("Multiplier on this mob's spawn weight in each biome it is added to.")
                            .defineInRange("weight_multiplier", 1.0, 0.0, 100.0),
                    b.comment("Group size override, -1 keeps the per-biome default.").defineInRange("min_group", -1, -1, 16),
                    b.comment("Group size override, -1 keeps the per-biome default.").defineInRange("max_group", -1, -1, 16),
                    b.comment("Spawn cost charge (crowding this mob creates). 0 removes its spawn cost.")
                            .defineInRange("charge", mob.charge(), 0.0, 10.0),
                    b.comment("Spawn cost energy budget (crowding it tolerates). Lower is rarer.")
                            .defineInRange("energy_budget", mob.energyBudget(), 0.0, 10.0)));
            b.pop();
        }
        b.pop();

        b.push("climate");
        CLIMATE_FIX = b.comment("Give the stock Aether and Deep Aether biomes real temperature and downfall values instead",
                        "of the shared 0.8/0.0 placeholder. Matters to Cold Sweat, crop-growth mods and anything else that",
                        "reads biome climate.")
                .define("climate_fix", true);
        b.pop();

        b.comment("Tempest Peaks lightning storms.").push("storms");
        STORMS_ENABLED = b.define("enabled", true);
        STORM_CHECK_INTERVAL = b.comment("Ticks between strike rolls for each player in a storm biome.")
                .defineInRange("check_interval", 20, 1, 1200);
        STORM_STRIKE_CHANCE = b.comment("Strike chance per roll at full storm intensity.")
                .defineInRange("strike_chance", 0.3, 0.0, 1.0);
        STORM_FIELD_SCALE = b.comment("Size of storm cells in blocks. Intensity varies across this scale.")
                .defineInRange("field_scale", 160.0, 16.0, 4096.0);
        STORM_DRIFT_SPEED = b.comment("How fast storm cells drift, in blocks per second.")
                .defineInRange("drift_speed", 0.6, 0.0, 20.0);
        STORM_MIN_RADIUS = b.defineInRange("min_radius", 6, 0, 64);
        STORM_MAX_RADIUS = b.defineInRange("max_radius", 18, 1, 64);
        STORM_DIRECT_HIT_CHANCE = b.comment("Fraction of strikes aimed straight at the player.")
                .defineInRange("direct_hit_chance", 1.0 / 30.0, 0.0, 1.0);
        STORM_MAX_STRIKES_PER_TICK = b.defineInRange("max_strikes_per_tick", 3, 1, 32);
        STORM_WARNING_TICKS = b.comment("Ticks of sparks and rumbling before a strike lands. 0 strikes without warning.")
                .defineInRange("warning_ticks", 50, 0, 200);
        STORM_EXPLOSION_POWER = b.comment("Explosion power at each strike (TNT is 4.0). 0 disables explosions.")
                .defineInRange("explosion_power", 3.5, 0.0, 10.0);
        STORM_EXPLOSION_FIRE = b.define("explosion_fire", false);
        STORM_RESPECT_MOB_GRIEFING = b.comment("When the mobGriefing gamerule is off, explosions don't break blocks.")
                .define("respect_mob_griefing", true);
        STORM_SCORCH = b.comment("Leave gravel and blackstone scorch marks where lightning lands.").define("scorch", true);
        STORM_LIGHTNING_RODS = b.comment("Lightning rods near a strike attract it, as they do in vanilla.")
                .define("lightning_rods", true);
        STORM_METAL_STRIKE_CHANCE = b.comment("Chance per roll that a player wearing overworld-metal armour or carrying an",
                        "overworld-metal tool in the hotbar (#altered_aether:attracts_lightning) is struck, storm or calm.",
                        "Aether gear never draws lightning. 0 disables.")
                .defineInRange("metal_strike_chance", 0.15, 0.0, 1.0);
        STORM_COPPER_STRIKES = b.comment("Standing on copper (#altered_aether:charged_copper) in a storm biome without leather or",
                        "gem boots (#altered_aether:insulating_boots) calls down a strike.")
                .define("copper_strikes", true);
        STORM_PLAYER_WARNING_TICKS = b.comment("Ticks between the warning crackle and a strike aimed at a player for their metal",
                        "or for standing on copper.")
                .defineInRange("player_warning_ticks", 35, 0, 200);
        STORM_PLAYER_COOLDOWN_MIN = b.comment("After a strike aimed at a player for their metal or for standing on copper, that player",
                        "is spared such strikes for a random number of ticks between player_cooldown_min and",
                        "player_cooldown_max. Storm strikes are unaffected.")
                .defineInRange("player_cooldown_min", 100, 0, 24000);
        STORM_PLAYER_COOLDOWN_MAX = b.defineInRange("player_cooldown_max", 400, 0, 24000);
        b.pop();

        b.comment("Tamed aerwhales: calm a wild one with blue berries, then climb on with an empty hand and ride it out",
                        "until it accepts you, as with a horse. Saddle it and fly it. Sneak and use your own aerwhale to tell",
                        "it to stay, wander or follow; open its saddle and saddlebag with the inventory key while riding it.",
                        "Temper runs from 0 to 100: each time a wild aerwhale decides whether to keep its rider, it does",
                        "with a chance of its temper in 100.")
                .push("aerwhales");
        AERWHALE_USE_DEEP_AETHER = b.comment("With Deep Aether loaded, use its aerwhales (saddle, chest, two seats) instead of",
                        "ours: taming is off and tamed aerwhales turn back into wild ones, keeping any saddle. When false,",
                        "Deep Aether's aerwhale changes are switched off entirely and any saddles and chest contents its",
                        "aerwhales carried drop where they are. Takes effect after a restart; a server and its clients must",
                        "use the same setting, or clients can't join.")
                .gameRestart()
                .define(AerwhaleMode.CONFIG_KEY, false);
        AERWHALE_TAMING = b.comment("Whether wild aerwhales can be tamed at all.")
                .define("taming", true);
        AERWHALE_TEMPER_PER_SWET = b.comment("Temper a blue gummy swet adds to a wild aerwhale. A wild calf, which can't be",
                        "ridden, then rolls for taming at once.")
                .defineInRange("temper_per_swet", 10, 0, 100);
        AERWHALE_TEMPER_PER_ENCHANTED_BERRY = b.comment("Temper an enchanted berry adds to a wild aerwhale.")
                .defineInRange("temper_per_enchanted_berry", 20, 0, 100);
        AERWHALE_TEMPER_PER_BUCK = b.comment("Temper a wild aerwhale gains each time it throws its rider off.")
                .defineInRange("temper_per_buck", 15, 0, 100);
        AERWHALE_BREEDING_COOLDOWN = b.comment("Ticks before a parent can breed again.")
                .defineInRange("breeding_cooldown", 6000, 0, 240000);
        AERWHALE_GROWTH_TIME = b.comment("Ticks a calf takes to grow up. Each enchanted berry fed to it takes a tenth off.")
                .defineInRange("growth_time", 24000, 1, 480000);
        b.pop();

        b.comment("Gravitite golems: put a carved pumpkin (or a Deep Aether carved squash) on enchanted gravitite on",
                        "holystone. A golem sorts the storage linked to it with its pebble, moving one stack at a time;",
                        "an item never leaves its chest until it lands in the next one.")
                .push("gravitite_golem");
        GOLEM_RANGE = b.comment("How far a golem reaches from where it sits: this many blocks out, and half as many up",
                        "and down. Golems of one colour that sit within reach of each other work as one network.")
                .defineInRange("range", 16, 8, 32);
        LEGACY_GOLEM_MAX_NETWORK = b.comment(MOVED_TO_SERVER)
                .defineInRange("max_network_golems", 6, 1, 16);
        GOLEM_MAX_LINKS = b.comment("Most storage blocks each golem in a network adds to what it can link.")
                .defineInRange("max_links", 32, 1, 256);
        GOLEM_MAX_SLOTS = b.comment("Most inventory slots a network reads when it plans. Storage past this waits.")
                .defineInRange("max_slots_scanned", 16384, 64, 65536);
        GOLEM_MOVE_TICKS = b.comment("Ticks an item takes to fly from one chest to the next.")
                .defineInRange("move_ticks", 30, 5, 200);
        GOLEM_MAX_IN_FLIGHT = b.comment("Most items one golem keeps in the air at once.")
                .defineInRange("max_in_flight", 3, 1, 8);
        GOLEM_SCAN_INTERVAL = b.comment("Ticks between looks into the next linked inventory for changes made by",
                        "hoppers and other automation. Players closing a linked chest are noticed at once.")
                .defineInRange("scan_interval", 10, 1, 200);
        GOLEM_REPEL_RADIUS = b.comment("How far a struck golem pushes everything away.")
                .defineInRange("repel_radius", 3.0, 0.0, 8.0);
        GOLEM_REPEL_MOBS = b.comment("How hard it pushes mobs.").defineInRange("repel_strength_mobs", 2.0, 0.0, 4.0);
        GOLEM_REPEL_PLAYERS = b.comment("How hard it pushes players; gentle by default, so no one is thrown off an island.")
                .defineInRange("repel_strength_players", 0.4, 0.0, 4.0);
        GOLEM_REPEL_COOLDOWN = b.comment("Ticks before a golem can push again.")
                .defineInRange("repel_cooldown", 20, 0, 1200);
        GOLEM_SORT_DELAY = b.comment("Ticks a golem waits after storage changes before sorting it, so a chest being",
                        "filled is sorted once, when the filling stops (but never more than five times this after the first",
                        "change).")
                .defineInRange("sort_delay", 60, 0, 1200);
        GOLEM_MAJORITY_TOLERANCE = b.comment("Slots another family must fill beyond a chest's own before tidy mode gives",
                        "the chest to it, so chests don't change hands over a stack or two.")
                .defineInRange("majority_tolerance", 3, 0, 27);
        GOLEM_MIN_GROUP_FILL = b.comment("Share of a chest a family of items must fill before tidy mode gives it a chest",
                        "of its own; smaller families share their parent family's chest (spruce in with the other wood,",
                        "wood with the other blocks), and what fits nowhere finer goes with the odds and ends.")
                .defineInRange("min_group_fill", 0.25, 0.0, 1.0);
        GOLEM_BULK_MIN_STACKS = b.comment("Fewest stacks of an item worth giving an empty drawer slot of its own.")
                .defineInRange("bulk_min_stacks", 2, 1, 1024);
        GOLEM_AETHER_NAMESPACES = b.comment("Mods whose items tidy mode files under the Aether, not the overworld. Item tags",
                        "altered_aether:golem_origin/aether (and /nether, /end, /overworld) decide single items.")
                .defineListAllowEmpty("aether_namespaces", List.of("aether", "deep_aether", "aether_redux",
                        "lost_aether_content", "aether_genesis", "altered_aether", "aether_beyond_parity"),
                        () -> "", o -> o instanceof String);
        GOLEM_MAX_MOVE = b.comment("Furthest a golem can be sent with a pebble, in blocks.")
                .defineInRange("max_move_distance", 48, 4, 256);
        b.pop();

        b.comment("The taller Aether (-64..319) comes from the built-in 'altered_aether:tall_aether' datapack, chosen when",
                        "creating a world. These settings only apply when it is enabled.")
                .push("tall_mode");
        TALL_MODE_EXCLUSIONS = b.comment("Placed feature and structure ids whose heights must not be rescaled.")
                .defineListAllowEmpty("exclusions", List.of("deep_aether:brass_dungeon"), () -> "", o -> o instanceof String);
        b.pop();

        b.comment("Gravitite as a modern ore.").push("gravitite");
        GRAVITITE_REWORK = b.comment("Gravitite ore drops raw gravitite, which enchanting (never smelting) turns into enchanted",
                        "gravitite ingots; the enchanted gravitite block becomes their storage block, and gravitite gear,",
                        "repairs, trims and beacons take ingots. Adds Create, Oritech, Ars Nouveau and Sable support. Comes",
                        "from the built-in 'altered_aether:gravitite_rework' datapack; false leaves gravitite as the Aether",
                        "has it. Takes effect when a world is loaded.")
                .worldRestart()
                .define("rework", true);
        b.pop();

        b.comment("Boulders that fall out of the sky (needs Sable). How many long-fallen ones lie in the terrain is",
                        "\"ancient_boulders\" under [features].")
                .push("boulders");
        BOULDER_INTERVAL_MINUTES = b.comment("Average minutes between boulders falling near each player in the Aether, with a",
                        "random spread. 0 turns falling boulders off.")
                .defineInRange("interval_minutes", 5.0, 0.0, 1440.0);
        BOULDER_MAX_ACTIVE = b.comment("Most boulders falling or rolling in one dimension at once.")
                .defineInRange("max_active", 6, 1, 32);
        BOULDER_DAMAGE = b.comment("Multiplier on the damage a moving boulder does to what it hits. 0 for none.")
                .defineInRange("damage", 1.0, 0.0, 10.0);
        b.pop();

        b.comment("Aerclouds a Sable body (an airship, a falling boulder) passes through: they turn see-through, let it",
                        "through, then fade back in. Needs Sable.")
                .push("phased_aerclouds");
        PHASED_AERCLOUD_SECONDS = b.comment("Seconds a cloud takes to fade back in and become solid again after a body last",
                        "touched it.")
                .defineInRange("fade_seconds", 15.0, 1.0, 600.0);
        b.pop();

        b.comment("Tempest Peaks electricity: the Aether Jar, the Squall Generator, the Aerogel Wheel and the Static Boots.",
                        "Energy is in FE (shown in game as Æ, Aether Essence); t is a game tick.")
                .push("electricity");
        JAR_CAPACITY = b.comment("FE an Aether Jar holds.")
                .defineInRange("jar_capacity", 720_000, 1_000, Integer.MAX_VALUE);
        JAR_STRIKE_CHARGE = b.comment("FE one lightning strike puts into a jar, on it or on a lightning rod on top of it.")
                .defineInRange("jar_strike_charge", 180_000, 0, Integer.MAX_VALUE);
        JAR_OUTPUT = b.comment("Most FE per tick a jar gives out through its top face.")
                .defineInRange("jar_output", 30, 0, 1_000_000);
        JAR_INPUT = b.comment("Most FE per tick a jar takes in through its bottom face.")
                .defineInRange("jar_input", 1_000, 0, 1_000_000);
        JAR_MAX_WIDTH = b.comment("Widest square of jars, facing the same way, that merges into one large jar (as Create's",
                        "fluid tanks do). Its charge and its in and out limits are one jar's times the jars in it.")
                .defineInRange("jar_max_width", 3, 1, 5);
        JAR_MAX_LENGTH = b.comment("Most jars, one on another along the way they face, in one large jar.")
                .defineInRange("jar_max_length", 32, 1, 64);
        COPPER_MAX_BLOCKS = b.comment("Most connected copper blocks a charged jar standing on copper electrifies.")
                .defineInRange("copper_max_blocks", 64, 1, 1024);
        COPPER_DRAIN = b.comment("FE per tick each electrified copper block drains from the jar.")
                .defineInRange("copper_drain", 0.5, 0.0, 1000.0);
        ZAP_DAMAGE = b.comment("Damage a shock from live copper or a Squall Generator does. Leather and gem boots",
                        "(#altered_aether:insulating_boots) protect from every shock.")
                .defineInRange("zap_damage", 2.0, 0.0, 100.0);
        LIVE_ROD_DAMAGE = b.comment("Damage a live lightning rod on a charged Aether Jar's top does to what touches it.")
                .defineInRange("live_rod_damage", 1.0, 0.0, 100.0);
        GENERATOR_CHARGE_EFFICIENCY = b.comment("Share of the FE a Squall Generator burns (aerclouds counted at",
                        "generator_fe_cost a tick) that its shocks put into an Aether Jar through a lightning rod on the",
                        "jar's top.")
                .defineInRange("generator_charge_efficiency", 0.75, 0.0, 1.0);
        GENERATOR_FE_COST = b.comment("FE per tick a Squall Generator runs on when it has no aercloud burning.")
                .defineInRange("generator_fe_cost", 60, 0, 1_000_000);
        GENERATOR_ZAP_INTERVAL = b.comment("Ticks between a running Squall Generator's shocks.")
                .defineInRange("generator_zap_interval", 20, 1, 1200);
        WHEEL_FE_AT_MAX_RPM = b.comment("FE per tick the Aerogel Wheel draws at 256 RPM, falling in step with its speed.",
                        "The defaults match Create Crafts & Additions' electric motor.")
                .defineInRange("wheel_fe_at_max_rpm", 480, 0, 1_000_000);
        WHEEL_MIN_CONSUMPTION = b.comment("Least FE per tick a turning Aerogel Wheel draws.")
                .defineInRange("wheel_min_consumption", 8, 0, 1_000_000);
        WHEEL_STRESS_PER_RPM = b.comment("Stress units the Aerogel Wheel provides per RPM. Takes effect after a restart.")
                .gameRestart()
                .defineInRange("wheel_stress_per_rpm", 64, 1, 100_000);
        LEGACY_STATIC_BOOTS_FALL = b.comment(MOVED_TO_SERVER)
                .defineInRange("static_boots_fall", 1.25, 1.0, 10.0);
        LEGACY_STATIC_BOOTS_JUMP = b.comment(MOVED_TO_SERVER)
                .defineInRange("static_boots_jump", 0.5, 0.0, 1.0);
        LEGACY_STATIC_BOOTS_KNOCKBACK = b.comment(MOVED_TO_SERVER)
                .defineInRange("static_boots_knockback", 0.5, 0.0, 1.0);
        b.pop();

        b.comment("The solar thermal plant (with Create): zanite lenses aim sunlight at a solar receiver, which boils",
                        "water into steam; a Create boiler piped the steam takes it as heat and water. t is a game tick.")
                .push("solar");
        SOLAR_MIRRORS_PER_BOILER = b.comment("Zanite lenses that heat one full boiler (heat level 18).")
                .defineInRange("mirrors_per_boiler", 64, 1, 100_000);
        SOLAR_HEAT_PER_BLOCK = b.comment("Most heat each block of a solar receiver can carry.")
                .defineInRange("heat_per_block", 6, 1, 1_000);
        SOLAR_STEAM_PER_HEAT = b.comment("Steam (mB per tick) one heat level makes at the receiver and takes in a boiler;",
                        "the receiver boils the same amount of water, and the boiler counts the steam as water.")
                .defineInRange("steam_per_heat", 10, 1, 1_000);
        SOLAR_MAX_RADIUS = b.comment("Farthest a counting lens may stand from the receiver, in blocks across.")
                .defineInRange("max_radius", 48, 1, 256);
        SOLAR_RADIUS_PER_HEIGHT = b.comment("A lens may stand this many times the receiver's height above the lens",
                        "field away from it (up to max_radius).")
                .defineInRange("radius_per_height", 2.0, 0.1, 100.0);
        SOLAR_FULL_SUN_ANGLE = b.comment("Sun height, in degrees above the horizon, at which the plant reaches full",
                        "output; it rises evenly from nothing at sunrise. The Aether's eternal day is always full sun.")
                .defineInRange("full_sun_angle", 30.0, 0.0, 90.0);
        SOLAR_RAIN_FACTOR = b.comment("Share of output left in rain. Weather never dims the plant in the Aether.")
                .defineInRange("rain_factor", 0.5, 0.0, 1.0);
        SOLAR_THUNDER_FACTOR = b.comment("Share of output left in a thunderstorm, outside the Aether.")
                .defineInRange("thunder_factor", 0.25, 0.0, 1.0);
        SOLAR_RAYCASTS_PER_TICK = b.comment("Lenses each receiver checks for sky and sight line per tick.")
                .defineInRange("raycasts_per_tick", 16, 1, 10_000);
        b.pop();

        b.comment("Essence Channels (on Highlands islets) and Wellsprings (over the landmarks): endless sources of Æ",
                        "(FE), gathered by a circle of gemmed capstones into Aether Jars. t is a game tick.")
                .push("essence");
        CHANNEL_MIN_FLOW = b.comment("Least FE per tick an Essence Channel gives a full circle, before breathing.")
                .defineInRange("channel_min_flow", 24, 0, 1_000_000);
        CHANNEL_MAX_FLOW = b.comment("Most FE per tick an Essence Channel gives a full circle, before breathing; most",
                        "channels sit near the low end.")
                .defineInRange("channel_max_flow", 80, 0, 1_000_000);
        WELLSPRING_MIN_FLOW = b.comment("Least FE per tick an Essence Wellspring gives a full circle, before breathing.")
                .defineInRange("wellspring_min_flow", 80, 0, 1_000_000);
        WELLSPRING_MAX_FLOW = b.comment("Most FE per tick an Essence Wellspring gives a full circle, before breathing.")
                .defineInRange("wellspring_max_flow", 128, 0, 1_000_000);
        ESSENCE_BREATH = b.comment("How far a source's flow swells and ebbs about its own, as a share of it.")
                .defineInRange("breath", 0.25, 0.0, 1.0);
        ESSENCE_BREATH_TICKS = b.comment("Ticks one breath (swell and ebb) takes.")
                .defineInRange("breath_ticks", 24_000, 20, 10_000_000);
        CHANNEL_CHANCE = b.comment("Chance each 512-block cell holds an Essence Channel, where it has a Highlands islet.",
                        "Changes the world's generation.")
                .defineInRange("channel_chance", 0.6, 0.0, 1.0);
        MAX_ROD_JARS = b.comment("Most Aether Jars with a lightning rod on top one source charges at once, nearest",
                        "first; 0 for no limit. The jar on the plinth does not count.")
                .defineInRange("max_rod_jars", 0, 0, 10_000);
        CHANNEL_REGEN_TICKS = b.comment("Ticks between the heart a full Essence Channel circle heals.")
                .defineInRange("channel_regen_ticks", 100, 1, 100_000);
        WELLSPRING_REGEN_TICKS = b.comment("Ticks between the heart a full Essence Wellspring circle heals.")
                .defineInRange("wellspring_regen_ticks", 50, 1, 100_000);
        ESSENCE_REPAIR_TICKS = b.comment("Ticks between each point of durability a full circle mends on held items.")
                .defineInRange("repair_ticks", 100, 1, 100_000);
        PHIAL_TICKS = b.comment("Ticks a Quintessence Phial's blessing lasts.")
                .defineInRange("phial_ticks", 3_600, 1, 1_000_000);
        LEGACY_DOWSING_RANGE = b.comment(MOVED_TO_SERVER)
                .defineInRange("dowsing_range", 256, 16, 4_096);
        b.pop();

        b.comment("Optional mod integrations. Each only takes effect when that mod is loaded.").push("compat");
        for (String mod : COMPAT_MODS) {
            COMPAT_ENABLED.put(mod, b.define(mod, true));
        }
        DISABLE_BEYOND_PARITY_CAMPFIRE = b.comment("Hide Aether: Beyond Parity's ambrosium campfire and make it uncraftable,",
                        "in favor of Altered Aether's own. A recipe converts theirs into ours.")
                .define("disable_beyond_parity_campfire", true);
        DEEP_AETHER_FALLBACKS = b.comment("Without Deep Aether, swap its blocks for the closest Aether or vanilla block. When",
                        "false, decorations that need Deep Aether blocks are left out instead.")
                .define("deep_aether_fallbacks", true);
        DISABLE_OVERWORLD_ARCHWOOD = b.comment("With Ars Nouveau loaded, keep archwood in the Aether: no archwood trees in the",
                        "overworld, and none of Ars Nouveau's or Ars Elemental's archwood forests. Trees take effect on the",
                        "next world load, forests after a restart; only newly generated chunks change.")
                .gameRestart()
                .define("disable_overworld_archwood", true);
        DISABLE_COCKATRICE_REBALANCE = b.comment("With Deep Aether loaded, cockatrices are rarer across the Aether and more common in",
                        "yagroot swamps. Set true to leave their spawn density as the mods have it. Takes effect on the",
                        "next world load.")
                .define("disable_cockatrice_rebalance", false);
        b.pop();

        b.comment("Fixes for problems in Minecraft itself.").push("fixes");
        DEFER_STUCK_UNLOADS = b.comment("Work round a Minecraft 1.21.1 hang where chunks stop loading after a long teleport or a",
                        "change of dimension until you relog: a chunk waiting to unload on unfinished generation is retried",
                        "once a tick instead of in a loop that starves that generation.")
                .define("defer_stuck_unloads", true);
        b.pop();

        SPEC = b.build();
    }

    public static MobSettings mob(String key) {
        return MOBS.get(key);
    }

    public static boolean compat(String modId) {
        BooleanValue value = COMPAT_ENABLED.get(modId);
        return value == null || value.get();
    }

    private AACommonConfig() {
    }
}
