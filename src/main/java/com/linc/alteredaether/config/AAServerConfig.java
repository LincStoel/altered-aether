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

import com.linc.alteredaether.AlteredAether;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * Gameplay settings a client needs to agree with the server on. NeoForge keeps this file per world
 * ({@code serverconfig/altered_aether-server.toml}) and sends it to every player who joins, so the server's values are
 * the ones in force; the common config isn't sent, so a value the client reads there would be the player's own.
 *
 * <p>Read these through {@link #get}: a client sitting in the menus has no server config loaded yet.
 */
@EventBusSubscriber(modid = AlteredAether.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class AAServerConfig {
    public static final ModConfigSpec SPEC;

    public static final BooleanValue ANY_CAMPFIRE_SETS_RESPAWN;
    public static final IntValue GOLEM_MAX_NETWORK;
    public static final IntValue DOWSING_RANGE;
    public static final IntValue SOLAR_LENSES_PER_HEAT;
    public static final IntValue SOLAR_HEAT_PER_BLOCK;
    public static final IntValue SOLAR_MAX_HEAT;
    public static final IntValue SOLAR_STEAM_PER_HEAT;
    public static final IntValue SOLAR_MAX_RADIUS;
    public static final DoubleValue SOLAR_RADIUS_PER_HEIGHT;
    public static final DoubleValue SOLAR_FULL_SUN_ANGLE;
    public static final DoubleValue SOLAR_RAIN_FACTOR;
    public static final DoubleValue SOLAR_THUNDER_FACTOR;
    public static final IntValue SOLAR_RAYCASTS_PER_TICK;
    public static final DoubleValue SAIL_THRUST;
    public static final BooleanValue SAIL_SLOW_NEAR_UNLOADED;
    public static final IntValue SAIL_MIN_SHEET;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Campfires.").push("campfires");
        ANY_CAMPFIRE_SETS_RESPAWN = b.comment("Whether every lit campfire (any block in #minecraft:campfires) sets your respawn",
                        "point in the Aether, rather than only the ambrosium campfire. The Aether still puts out",
                        "ordinary campfires placed there.")
                .define("any_campfire_sets_respawn", false);
        b.pop();

        b.comment("Gravitite golems.").push("gravitite_golem");
        GOLEM_MAX_NETWORK = b.comment("Most golems one network can hold. A golem that would take a network past this",
                        "rests until there is room.")
                .defineInRange("max_network_golems", 6, 1, 16);
        b.pop();

        b.comment("Essence sources.").push("essence");
        DOWSING_RANGE = b.comment("Blocks a Dowsing Rod reaches for an Essence Channel or Wellspring.")
                .defineInRange("dowsing_range", 256, 16, 4_096);
        b.pop();

        b.comment("The solar thermal plant (with Create): zanite lenses aim sunlight at a solar receiver, which boils",
                        "water into steam; a Create boiler piped the steam takes it as heat and water. t is a game tick.")
                .push("solar");
        SOLAR_LENSES_PER_HEAT = b.comment("Zanite lenses a solar receiver needs for one heat level (a full boiler is 18).")
                .defineInRange("lenses_per_heat", 16, 1, 10_000);
        SOLAR_HEAT_PER_BLOCK = b.comment("Most heat each block of a solar receiver can carry.")
                .defineInRange("heat_per_block", 6, 1, 1_000);
        SOLAR_MAX_HEAT = b.comment("Most heat one solar receiver can make, however many lenses and blocks it has",
                        "(18 is a full Create boiler).")
                .defineInRange("max_heat", 18, 1, 10_000);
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

        b.comment("Aether sails (with Create and Sable): big enough sheets push a ship on the currents of essence.")
                .push("aether_sail");
        SAIL_THRUST = b.comment("Push of one sail at the currents' base strength (low down, away from essence channels),",
                        "in Sable's force units. Up to 2.5x higher up and 2x near a channel.")
                .defineInRange("thrust_per_sail", 3.0, 0.0, 10_000.0);
        SAIL_SLOW_NEAR_UNLOADED = b.comment("Whether sails ease off, and then hold the ship back, as it nears the edge of",
                        "the loaded world, so it can't outrun chunk loading. Turned off, sails push on regardless.")
                .define("slow_near_unloaded", true);
        SAIL_MIN_SHEET = b.comment("Sails per step of thrust, as with Create's windmills: a sheet (sails touching and facing the",
                        "same way) needs at least this many to catch the currents, and its thrust only climbs with each",
                        "whole step more (by default 8 to 15 sails push as 8, 16 to 23 as 16).")
                .defineInRange("min_sheet", 8, 1, 1024);
        b.pop();
        SPEC = b.build();
    }

    /** The value in force, or its default while no world's config is loaded (a client in the menus). */
    public static int get(IntValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    /** The value in force, or its default while no world's config is loaded (a client in the menus). */
    public static double get(DoubleValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    /** The value in force, or its default while no world's config is loaded (a client in the menus). */
    public static boolean get(BooleanValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }

    /**
     * These settings used to live in the common config. When a world's server config is first made, a value set there
     * (anything but its default) carries over, so an upgrade keeps it.
     */
    @SubscribeEvent
    public static void onLoad(ModConfigEvent.Loading event) {
        // only the server carries values over: a client loading the copy a server sent must keep the server's values
        if (event.getConfig().getSpec() != SPEC || !AACommonConfig.SPEC.isLoaded()
                || ServerLifecycleHooks.getCurrentServer() == null) {
            return;
        }
        boolean moved = carry(AACommonConfig.LEGACY_GOLEM_MAX_NETWORK, GOLEM_MAX_NETWORK)
                | carry(AACommonConfig.LEGACY_DOWSING_RANGE, DOWSING_RANGE);
        if (moved) {
            SPEC.save();
            AlteredAether.LOGGER.info("Carried settings from altered_aether-common.toml into this world's server config");
        }
    }

    private static <T> boolean carry(ModConfigSpec.ConfigValue<T> legacy, ModConfigSpec.ConfigValue<T> now) {
        T old = legacy.get();
        if (old.equals(legacy.getDefault()) || !now.get().equals(now.getDefault())) {
            return false;
        }
        now.set(old);
        return true;
    }

    private AAServerConfig() {
    }
}
